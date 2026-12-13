package com.example.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Handles Android 10–15/16 MediaProjection lifecycle safely without SecurityException crashes.
 * On Android 14+ (API 34+), MediaProjection consent tokens are single-use and a callback
 * MUST be registered before createVirtualDisplay(). If a session is revoked or needs fresh
 * consent, the manager cleanly flags permission renewal for ScreenCapturePermissionActivity.
 */
class ScreenCaptureManager(private val context: Context) {

    companion object {
        private const val TAG = "ScreenCaptureManager"
    }

    private val projectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

    private var cachedResultCode: Int = Activity.RESULT_CANCELED
    private var cachedResultData: Intent? = null
    private var activeProjection: MediaProjection? = null

    private var pendingPermissionContinuation: CancellableContinuation<Boolean>? = null

    private val _hasConsent = MutableStateFlow(false)
    val hasConsent: StateFlow<Boolean> = _hasConsent.asStateFlow()

    fun createCaptureConsentIntent(): Intent = projectionManager.createScreenCaptureIntent()

    fun storeProjectionConsent(resultCode: Int, data: Intent?) {
        val granted = (resultCode == Activity.RESULT_OK && data != null)
        if (granted) {
            cachedResultCode = resultCode
            cachedResultData = data
            _hasConsent.value = true
        } else {
            _hasConsent.value = activeProjection != null
        }
        pendingPermissionContinuation?.let { cont ->
            pendingPermissionContinuation = null
            if (cont.isActive) cont.resume(granted)
        }
    }

    fun isProjectionReady(): Boolean = activeProjection != null || (cachedResultCode == Activity.RESULT_OK && cachedResultData != null)

    suspend fun ensureConsentViaTrampoline(): Boolean {
        if (isProjectionReady()) return true
        return suspendCancellableCoroutine { cont ->
            pendingPermissionContinuation?.let { old ->
                if (old.isActive) old.resume(false)
            }
            pendingPermissionContinuation = cont
            val intent = Intent(context, ScreenCapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to launch ScreenCapturePermissionActivity", e)
                pendingPermissionContinuation = null
                if (cont.isActive) cont.resume(false)
            }
            cont.invokeOnCancellation {
                if (pendingPermissionContinuation == cont) {
                    pendingPermissionContinuation = null
                }
            }
        }
    }

    /**
     * Captures a single crisp full-screen bitmap. Must be called ONLY while FloatingTutorService
     * is running in the foreground with foregroundServiceType="mediaProjection".
     */
    suspend fun captureSingleFrame(): Result<Bitmap> = withContext(Dispatchers.Main) {
        try {
            val projection = obtainOrReuseProjection()
                ?: return@withContext Result.failure(
                    SecurityException("Screen capture permission expired or not granted.")
                )

            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels.coerceAtLeast(320)
            val height = metrics.heightPixels.coerceAtLeast(320)
            val density = metrics.densityDpi

            val bitmap = withTimeoutOrNull(4500L) {
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    val mainHandler = Handler(Looper.getMainLooper())
                    val imageReader = ImageReader.newInstance(
                        width,
                        height,
                        PixelFormat.RGBA_8888,
                        2
                    )
                    var virtualDisplay: VirtualDisplay? = null
                    var captured = false

                    fun cleanup() {
                        try {
                            virtualDisplay?.release()
                            imageReader.close()
                        } catch (_: Exception) {
                        }
                    }

                    imageReader.setOnImageAvailableListener({ reader ->
                        if (captured) return@setOnImageAvailableListener
                        val image = try {
                            reader.acquireLatestImage()
                        } catch (_: Exception) {
                            null
                        } ?: return@setOnImageAvailableListener

                        captured = true
                        try {
                            val planes = image.planes
                            val buffer = planes[0].buffer
                            val pixelStride = planes[0].pixelStride
                            val rowStride = planes[0].rowStride
                            val rowPadding = rowStride - pixelStride * width
                            val paddedWidth = width + rowPadding / pixelStride
                            val rawBitmap = Bitmap.createBitmap(
                                paddedWidth,
                                height,
                                Bitmap.Config.ARGB_8888
                            )
                            rawBitmap.copyPixelsFromBuffer(buffer)
                            val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
                            if (cropped != rawBitmap) rawBitmap.recycle()
                            image.close()
                            cleanup()
                            if (cont.isActive) cont.resume(cropped)
                        } catch (e: Exception) {
                            Log.e(TAG, "Frame decode failed", e)
                            image.close()
                            cleanup()
                            if (cont.isActive) cont.resume(null)
                        }
                    }, mainHandler)

                    try {
                        virtualDisplay = projection.createVirtualDisplay(
                            "MasterSolveCapture",
                            width,
                            height,
                            density,
                            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                            imageReader.surface,
                            null,
                            mainHandler
                        )
                    } catch (se: SecurityException) {
                        Log.e(TAG, "MediaProjection token rejected on Android 14+", se)
                        invalidateProjection()
                        cleanup()
                        if (cont.isActive) cont.resume(null)
                    }

                    cont.invokeOnCancellation { cleanup() }
                }
            }

            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                invalidateProjection()
                Result.failure(IllegalStateException("Could not capture screen frame. Tap Solve Question again to renew permission."))
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "MediaProjection SecurityException", se)
            invalidateProjection()
            Result.failure(se)
        } catch (e: Exception) {
            Log.e(TAG, "Screen capture failed", e)
            Result.failure(e)
        }
    }

    private fun obtainOrReuseProjection(): MediaProjection? {
        activeProjection?.let { return it }
        val data = cachedResultData ?: return null
        if (cachedResultCode != Activity.RESULT_OK) return null
        return try {
            val mp = projectionManager.getMediaProjection(cachedResultCode, data)
            // Consume cached single-use intent on Android 14+ so we never illegally reuse it
            cachedResultData = null
            cachedResultCode = Activity.RESULT_CANCELED
            if (mp != null) {
                mp.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() {
                        Log.d(TAG, "MediaProjection stopped by system")
                        activeProjection = null
                        _hasConsent.value = false
                    }
                }, Handler(Looper.getMainLooper()))
                activeProjection = mp
                _hasConsent.value = true
            }
            mp
        } catch (se: SecurityException) {
            Log.e(TAG, "Failed to create MediaProjection from consent intent", se)
            cachedResultData = null
            cachedResultCode = Activity.RESULT_CANCELED
            _hasConsent.value = false
            null
        }
    }

    fun invalidateProjection() {
        try {
            activeProjection?.stop()
        } catch (_: Exception) {
        }
        activeProjection = null
        cachedResultData = null
        cachedResultCode = Activity.RESULT_CANCELED
        _hasConsent.value = false
    }
}
