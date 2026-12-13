package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.MasterSolveApp
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.ExamFocus
import com.example.ui.components.SolutionExplorer
import com.example.ui.theme.AcademicCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.MasterSolveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class OverlayMode {
    BUBBLE,
    WINDOW,
    CROPPER,
    HIDDEN_TEMP
}

/**
 * Foreground service (foregroundServiceType="mediaProjection") powering MasterSolve AI's
 * 3-state floating overlay:
 *  - State A: Minimized Magnetic Bubble (with live Pomodoro countdown badge & long-press menu)
 *  - State B: Expanded Floating Study Card (opacity peek slider, fullscreen toggle, full SolutionExplorer)
 *  - State C: Google Lens-style 3x3 Screen Cropper via MediaProjection
 */
class FloatingTutorService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    companion object {
        private const val TAG = "FloatingTutorService"
        private const val CHANNEL_ID = "mastersolve_floating_tutor_v1"
        private const val NOTIF_ID = 4109

        const val ACTION_START = "com.example.mastersolve.ACTION_START"
        const val ACTION_STOP = "com.example.mastersolve.ACTION_STOP"
        const val ACTION_SOLVE_NOW = "com.example.mastersolve.ACTION_SOLVE_NOW"
        const val ACTION_TOGGLE_HIDE = "com.example.mastersolve.ACTION_TOGGLE_HIDE"
        const val ACTION_RESTORE_WINDOW = "com.example.mastersolve.ACTION_RESTORE_WINDOW"

        fun startService(context: Context) {
            val intent = Intent(context, FloatingTutorService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, FloatingTutorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun restoreWindow(context: Context) {
            val intent = Intent(context, FloatingTutorService::class.java).apply {
                action = ACTION_RESTORE_WINDOW
            }
            runCatching { context.startService(intent) }
        }
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var app: MasterSolveApp
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val overlayMode = MutableStateFlow(OverlayMode.BUBBLE)
    private val isFullscreen = MutableStateFlow(false)
    private val capturedScreenshot = MutableStateFlow<Bitmap?>(null)
    private val cropperExam = MutableStateFlow(ExamFocus.JEE_MAIN)

    private var bubbleX = 24
    private var bubbleY = 260
    private var windowX = -1
    private var windowY = -1
    private var windowWidthPx = -1
    private var windowHeightPx = -1

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        app = application as MasterSolveApp
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundSafely()

        app.container.activeSession.setFloatingServiceRunning(true)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        if (Settings.canDrawOverlays(this)) {
            attachOverlayComposeView()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SOLVE_NOW -> {
                triggerScreenCaptureAndCrop()
            }
            ACTION_TOGGLE_HIDE -> {
                val next = if (overlayMode.value == OverlayMode.HIDDEN_TEMP) OverlayMode.BUBBLE else OverlayMode.HIDDEN_TEMP
                switchMode(next)
            }
            ACTION_RESTORE_WINDOW -> {
                if (overlayView != null) {
                    switchMode(OverlayMode.WINDOW)
                }
            }
            else -> {
                if (overlayView == null && Settings.canDrawOverlays(this)) {
                    attachOverlayComposeView()
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        app.container.activeSession.setFloatingServiceRunning(false)
        app.container.screenCaptureManager.invalidateProjection()
        removeOverlayView()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "Android 14+ requires active MediaProjection consent before starting mediaProjection FGS", se)
            // Fallback: stop cleanly if launched without projection consent
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val solveIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FloatingTutorService::class.java).setAction(ACTION_SOLVE_NOW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hideIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, FloatingTutorService::class.java).setAction(ACTION_TOGGLE_HIDE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            13,
            Intent(this, FloatingTutorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_body))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.notif_action_solve), solveIntent)
            .addAction(0, getString(R.string.notif_action_hide), hideIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .build()
    }

    private fun attachOverlayComposeView() {
        if (overlayView != null) return
        val params = createParamsForMode(OverlayMode.BUBBLE, fullscreen = false)
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingTutorService)
            setViewTreeViewModelStoreOwner(this@FloatingTutorService)
            setViewTreeSavedStateRegistryOwner(this@FloatingTutorService)
            setContent {
                val settings by app.container.prefs.settingsFlow.collectAsState(initial = AppSettings())
                val mode by overlayMode.collectAsState()
                val fullscreen by isFullscreen.collectAsState()
                val screenshot by capturedScreenshot.collectAsState()
                val exam by cropperExam.collectAsState()
                val sessionState by app.container.activeSession.state.collectAsState()
                val ttsState by app.container.audioTutor.state.collectAsState()
                val pomodoroState by app.container.pomodoro.state.collectAsState()

                MasterSolveTheme(darkTheme = settings.darkTheme) {
                    when (mode) {
                        OverlayMode.HIDDEN_TEMP -> Unit
                        OverlayMode.BUBBLE -> {
                            MagneticBubbleUi(
                                sizeDp = settings.bubbleSizeDp,
                                opacity = settings.bubbleOpacity,
                                pomodoroBadge = if (pomodoroState.isRunning) pomodoroState.compactBubbleBadge else null,
                                onDragDelta = { dx, dy -> moveBubbleBy(dx, dy) },
                                onDragEndSnap = { snapBubbleToNearestEdge() },
                                onTapExpand = { switchMode(OverlayMode.WINDOW) },
                                onInstantCrop = { triggerScreenCaptureAndCrop() },
                                onHide10Min = { hideTemporarily(10 * 60_000L) },
                                onStopTutor = { stopSelf() }
                            )
                        }
                        OverlayMode.WINDOW -> {
                            FloatingStudyWindowUi(
                                settings = settings,
                                fullscreen = fullscreen,
                                sessionState = sessionState,
                                ttsState = ttsState,
                                onDragWindow = { dx, dy -> moveWindowBy(dx, dy) },
                                onResizeWindow = { dw, dh -> resizeWindowBy(dw, dh) },
                                onToggleFullscreen = {
                                    isFullscreen.value = !fullscreen
                                    updateWindowLayout(OverlayMode.WINDOW, !fullscreen)
                                },
                                onMinimize = { switchMode(OverlayMode.BUBBLE) },
                                onClose = { stopSelf() },
                                onStartScreenCrop = { triggerScreenCaptureAndCrop() },
                                onLaunchCamera = {
                                    switchMode(OverlayMode.HIDDEN_TEMP)
                                    OverlayInputTrampolineActivity.launch(
                                        this@FloatingTutorService,
                                        OverlayInputTrampolineActivity.MODE_CAMERA
                                    )
                                },
                                onLaunchGallery = {
                                    switchMode(OverlayMode.HIDDEN_TEMP)
                                    OverlayInputTrampolineActivity.launch(
                                        this@FloatingTutorService,
                                        OverlayInputTrampolineActivity.MODE_GALLERY
                                    )
                                },
                                onLaunchVoiceAsk = {
                                    switchMode(OverlayMode.HIDDEN_TEMP)
                                    OverlayInputTrampolineActivity.launch(
                                        this@FloatingTutorService,
                                        OverlayInputTrampolineActivity.MODE_VOICE
                                    )
                                },
                                onAskTypedQuestion = { text ->
                                    app.container.activeSession.startNewSolve(
                                        bitmap = null,
                                        textPrompt = text,
                                        examFocus = settings.activeExamMode
                                    )
                                },
                                onOpenMainVault = {
                                    switchMode(OverlayMode.BUBBLE)
                                    val i = Intent(this@FloatingTutorService, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        putExtra("open_tab", "vault")
                                    }
                                    startActivity(i)
                                }
                            )
                        }
                        OverlayMode.CROPPER -> {
                            val bmp = screenshot
                            if (bmp != null) {
                                LensCropperOverlay(
                                    screenshot = bmp,
                                    selectedExam = exam,
                                    onExamChanged = { cropperExam.value = it },
                                    onRetake = { triggerScreenCaptureAndCrop() },
                                    onCancel = {
                                        capturedScreenshot.value = null
                                        switchMode(OverlayMode.BUBBLE)
                                    },
                                    onConfirmCrop = { cropped, chosenExam ->
                                        capturedScreenshot.value = null
                                        switchMode(OverlayMode.WINDOW)
                                        app.container.activeSession.startNewSolve(
                                            bitmap = cropped,
                                            textPrompt = null,
                                            examFocus = chosenExam
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        overlayView = view
        try {
            windowManager.addView(view, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach overlay view", e)
            overlayView = null
        }
    }

    private fun removeOverlayView() {
        overlayView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        overlayView = null
    }

    private fun switchMode(target: OverlayMode) {
        overlayMode.value = target
        updateWindowLayout(target, isFullscreen.value)
    }

    private fun createParamsForMode(mode: OverlayMode, fullscreen: Boolean): WindowManager.LayoutParams {
        val displayMetrics = resources.displayMetrics
        val screenW = displayMetrics.widthPixels
        val screenH = displayMetrics.heightPixels

        val (w, h, flags, gravity, x, y) = when (mode) {
            OverlayMode.BUBBLE -> LayoutSpec(
                w = WindowManager.LayoutParams.WRAP_CONTENT,
                h = WindowManager.LayoutParams.WRAP_CONTENT,
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                gravity = Gravity.TOP or Gravity.START,
                x = bubbleX,
                y = bubbleY
            )
            OverlayMode.WINDOW -> {
                ensureWindowBoundsInitialized(screenW, screenH)
                if (fullscreen) {
                    LayoutSpec(
                        w = WindowManager.LayoutParams.MATCH_PARENT,
                        h = WindowManager.LayoutParams.MATCH_PARENT,
                        flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                        gravity = Gravity.TOP or Gravity.START,
                        x = 0,
                        y = 0
                    )
                } else {
                    LayoutSpec(
                        w = windowWidthPx,
                        h = windowHeightPx,
                        flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                        gravity = Gravity.TOP or Gravity.START,
                        x = windowX,
                        y = windowY
                    )
                }
            }
            OverlayMode.CROPPER -> LayoutSpec(
                w = WindowManager.LayoutParams.MATCH_PARENT,
                h = WindowManager.LayoutParams.MATCH_PARENT,
                flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                gravity = Gravity.TOP or Gravity.START,
                x = 0,
                y = 0
            )
            OverlayMode.HIDDEN_TEMP -> LayoutSpec(
                w = 1,
                h = 1,
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                gravity = Gravity.TOP or Gravity.START,
                x = 0,
                y = 0
            )
        }

        return WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            this.x = x
            this.y = y
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
    }

    private data class LayoutSpec(
        val w: Int,
        val h: Int,
        val flags: Int,
        val gravity: Int,
        val x: Int,
        val y: Int
    )

    private fun updateWindowLayout(mode: OverlayMode, fullscreen: Boolean) {
        val view = overlayView ?: return
        val newParams = createParamsForMode(mode, fullscreen)
        layoutParams = newParams
        try {
            windowManager.updateViewLayout(view, newParams)
        } catch (e: Exception) {
            Log.w(TAG, "updateViewLayout failed", e)
        }
    }

    private fun moveBubbleBy(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (overlayMode.value != OverlayMode.BUBBLE) return
        val dm = resources.displayMetrics
        bubbleX = (bubbleX + dx.roundToInt()).coerceIn(0, (dm.widthPixels - 120).coerceAtLeast(0))
        bubbleY = (bubbleY + dy.roundToInt()).coerceIn(48, (dm.heightPixels - 180).coerceAtLeast(48))
        params.x = bubbleX
        params.y = bubbleY
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun ensureWindowBoundsInitialized(screenW: Int, screenH: Int) {
        if (windowWidthPx <= 0 || windowHeightPx <= 0) {
            windowWidthPx = (screenW * 0.90f).roundToInt()
            windowHeightPx = (screenH * 0.76f).roundToInt()
            windowX = ((screenW - windowWidthPx) / 2).coerceAtLeast(0)
            windowY = ((screenH - windowHeightPx) / 2).coerceAtLeast(36)
        }
    }

    private fun moveWindowBy(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (overlayMode.value != OverlayMode.WINDOW || isFullscreen.value) return
        val dm = resources.displayMetrics
        ensureWindowBoundsInitialized(dm.widthPixels, dm.heightPixels)
        val maxX = (dm.widthPixels - windowWidthPx).coerceAtLeast(0)
        val maxY = (dm.heightPixels - windowHeightPx).coerceAtLeast(36)
        windowX = (windowX + dx.roundToInt()).coerceIn(0, maxX)
        windowY = (windowY + dy.roundToInt()).coerceIn(24, maxY)
        params.x = windowX
        params.y = windowY
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun resizeWindowBy(dw: Float, dh: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (overlayMode.value != OverlayMode.WINDOW || isFullscreen.value) return
        val dm = resources.displayMetrics
        ensureWindowBoundsInitialized(dm.widthPixels, dm.heightPixels)
        val minW = (280 * dm.density).roundToInt().coerceAtMost(dm.widthPixels)
        val minH = (340 * dm.density).roundToInt().coerceAtMost(dm.heightPixels)
        val maxW = (dm.widthPixels - windowX).coerceAtLeast(minW)
        val maxH = (dm.heightPixels - windowY).coerceAtLeast(minH)
        windowWidthPx = (windowWidthPx + dw.roundToInt()).coerceIn(minW, maxW)
        windowHeightPx = (windowHeightPx + dh.roundToInt()).coerceIn(minH, maxH)
        params.width = windowWidthPx
        params.height = windowHeightPx
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun snapBubbleToNearestEdge() {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (overlayMode.value != OverlayMode.BUBBLE) return
        val dm = resources.displayMetrics
        val margin = (12 * dm.density).roundToInt()
        bubbleX = if (bubbleX + 60 < dm.widthPixels / 2) margin else (dm.widthPixels - (72 * dm.density).roundToInt()).coerceAtLeast(margin)
        params.x = bubbleX
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun hideTemporarily(durationMs: Long) {
        switchMode(OverlayMode.HIDDEN_TEMP)
        serviceScope.launch {
            delay(durationMs)
            if (overlayMode.value == OverlayMode.HIDDEN_TEMP) {
                switchMode(OverlayMode.BUBBLE)
            }
        }
    }

    private fun triggerScreenCaptureAndCrop() {
        serviceScope.launch {
            val settings = app.container.prefs.settingsFlow.first()
            cropperExam.value = settings.activeExamMode

            // Hide overlay so it never appears inside the captured screenshot
            switchMode(OverlayMode.HIDDEN_TEMP)
            delay(160L)

            val captureMgr = app.container.screenCaptureManager
            if (!captureMgr.isProjectionReady()) {
                val granted = captureMgr.ensureConsentViaTrampoline()
                if (!granted) {
                    switchMode(OverlayMode.BUBBLE)
                    return@launch
                }
                delay(180L)
            }

            val captureRes = captureMgr.captureSingleFrame()
            captureRes.onSuccess { bmp ->
                capturedScreenshot.value = bmp
                switchMode(OverlayMode.CROPPER)
            }.onFailure {
                // Retry once via trampoline renewal on Android 14/15 single-use token expiry
                val renewed = captureMgr.ensureConsentViaTrampoline()
                if (renewed) {
                    delay(180L)
                    captureMgr.captureSingleFrame()
                        .onSuccess { bmp ->
                            capturedScreenshot.value = bmp
                            switchMode(OverlayMode.CROPPER)
                        }
                        .onFailure {
                            switchMode(OverlayMode.WINDOW)
                        }
                } else {
                    switchMode(OverlayMode.BUBBLE)
                }
            }
        }
    }

    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    @Composable
    private fun MagneticBubbleUi(
        sizeDp: Float,
        opacity: Float,
        pomodoroBadge: String?,
        onDragDelta: (Float, Float) -> Unit,
        onDragEndSnap: () -> Unit,
        onTapExpand: () -> Unit,
        onInstantCrop: () -> Unit,
        onHide10Min: () -> Unit,
        onStopTutor: () -> Unit
    ) {
        var menuOpen by remember { mutableStateOf(false) }

        Box(modifier = Modifier.padding(4.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(sizeDp.coerceIn(48f, 76f).dp)
                    .alpha(opacity.coerceIn(0.45f, 1f))
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ElectricIndigo, AcademicCyan))
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { onDragEndSnap() },
                            onDragCancel = { onDragEndSnap() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.x, dragAmount.y)
                            }
                        )
                    }
                    .combinedClickable(
                        onClick = onTapExpand,
                        onLongClick = { menuOpen = true }
                    )
                    .testTag("floating_tutor_bubble")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Expand MasterSolve AI Tutor",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            if (!pomodoroBadge.isNullOrBlank()) {
                Surface(
                    color = Color(0xFF0E131D),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .border(1.dp, AcademicCyan, RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = pomodoroBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = AcademicCyan,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Instant Crop & Solve") },
                    onClick = {
                        menuOpen = false
                        onInstantCrop()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hide for 10 mins") },
                    onClick = {
                        menuOpen = false
                        onHide10Min()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Stop Tutor") },
                    onClick = {
                        menuOpen = false
                        onStopTutor()
                    }
                )
            }
        }
    }

    @Composable
    private fun FloatingStudyWindowUi(
        settings: AppSettings,
        fullscreen: Boolean,
        sessionState: ActiveSolveState,
        ttsState: com.example.util.TtsUiState,
        onDragWindow: (Float, Float) -> Unit,
        onResizeWindow: (Float, Float) -> Unit,
        onToggleFullscreen: () -> Unit,
        onMinimize: () -> Unit,
        onClose: () -> Unit,
        onStartScreenCrop: () -> Unit,
        onLaunchCamera: () -> Unit,
        onLaunchGallery: () -> Unit,
        onLaunchVoiceAsk: () -> Unit,
        onAskTypedQuestion: (String) -> Unit,
        onOpenMainVault: () -> Unit
    ) {
        var windowAlpha by remember(settings.floatingWindowOpacity) {
            mutableFloatStateOf(settings.floatingWindowOpacity)
        }
        var showTypePrompt by remember { mutableStateOf(false) }
        var typedQuestion by remember { mutableStateOf("") }

        Surface(
            shape = RoundedCornerShape(if (fullscreen) 0.dp else 22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = windowAlpha.coerceIn(0.45f, 1f)),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (fullscreen) 0.dp else 1.5.dp,
                    color = ElectricIndigo.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(if (fullscreen) 0.dp else 22.dp)
                )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    // Draggable Header Bar with Drag Pill, Model Pill, Minimize, Fullscreen, Close
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(fullscreen) {
                                if (!fullscreen) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        onDragWindow(dragAmount.x, dragAmount.y)
                                    }
                                }
                            }
                            .testTag("overlay_window_drag_header")
                    ) {
                        if (!fullscreen) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(bottom = 4.dp)
                                    .size(width = 38.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!fullscreen) {
                                    Icon(
                                        imageVector = Icons.Filled.DragIndicator,
                                        contentDescription = "Drag window",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(ElectricIndigo, AcademicCyan)))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "MasterSolve AI",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${settings.reasoningModel.shortBadge} • ${settings.thinkingDepth.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            Row {
                                IconButton(onClick = onMinimize) {
                                    Icon(Icons.Filled.Minimize, contentDescription = "Minimize to bubble")
                                }
                                IconButton(onClick = onToggleFullscreen) {
                                    Icon(
                                        imageVector = if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                        contentDescription = "Toggle fullscreen"
                                    )
                                }
                                IconButton(onClick = onClose) {
                                    Icon(Icons.Filled.Close, contentDescription = "Stop floating tutor")
                                }
                            }
                        }
                    }

                    // Opacity Peek Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Peek",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = windowAlpha,
                            onValueChange = { windowAlpha = it },
                            valueRange = 0.45f..1f,
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .padding(horizontal = 8.dp)
                        )
                    }

                    // Quick Actions Row (Screen Crop, Camera, Gallery, Voice Ask, Type, Vault)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onStartScreenCrop,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("overlay_solve_crop_button")
                        ) {
                            Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Crop Screen", fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = onLaunchCamera,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .testTag("overlay_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Camera capture", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onLaunchGallery,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .testTag("overlay_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick from gallery", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onLaunchVoiceAsk,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .testTag("overlay_voice_ask_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = "Voice Ask", tint = AcademicCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { showTypePrompt = !showTypePrompt },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Type question", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onOpenMainVault,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Icon(Icons.Filled.FolderSpecial, contentDescription = "Open Saved Vault", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (showTypePrompt) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = typedQuestion,
                                onValueChange = { typedQuestion = it },
                                placeholder = { Text("Type equation or doubt...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (typedQuestion.isNotBlank()) {
                                        onAskTypedQuestion(typedQuestion)
                                        typedQuestion = ""
                                        showTypePrompt = false
                                    }
                                }
                            ) {
                                Text("Solve")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Embedded Full Solution Explorer
                    SolutionExplorer(
                        state = sessionState,
                        ttsState = ttsState,
                        onRetryWithModel = { app.container.activeSession.retryWithLighterModel(it) },
                        onGenerateDiagram = { app.container.activeSession.generateConceptualDiagram() },
                        onGenerateSolutionSheet = { app.container.activeSession.generateSolutionSheetImage() },
                        onDownloadBitmap = { bmp, prefix -> app.container.activeSession.downloadImageToGallery(bmp, prefix) },
                        onLoadPyqsAndPractice = { app.container.activeSession.loadPyqsAndPractice() },
                        onTogglePracticeMastered = { app.container.activeSession.togglePracticeMastered(it) },
                        onSaveToVault = { tag, note -> app.container.activeSession.saveCurrentToVault(tag, note) },
                        onSendFollowUp = { app.container.activeSession.sendFollowUpDoubt(it) },
                        onTtsTogglePlayPause = { sol, tab -> app.container.audioTutor.togglePlayPause(sol, tab) },
                        onTtsStop = { app.container.audioTutor.stop() },
                        onTtsSkip = { app.container.audioTutor.skipSection() },
                        onTtsCycleSpeed = { app.container.audioTutor.cycleSpeed() },
                        onTtsChangeScope = { app.container.audioTutor.setScope(it) },
                        onTtsChangeLanguage = { app.container.audioTutor.setLanguage(it) },
                        onClearBanner = { app.container.activeSession.clearBanner() },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Bottom-Right Corner Resize Handle (when not fullscreen)
                if (!fullscreen) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, bottomEnd = 22.dp))
                            .background(ElectricIndigo.copy(alpha = 0.22f))
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onResizeWindow(dragAmount.x, dragAmount.y)
                                }
                            }
                            .testTag("overlay_window_resize_handle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = "Resize floating window",
                            tint = AcademicCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
