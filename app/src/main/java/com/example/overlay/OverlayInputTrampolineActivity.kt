package com.example.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.example.MasterSolveApp
import com.example.util.CameraCaptureHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Transparent zero-animation trampoline activity that lets FloatingTutorService invoke
 * zero-permission Android Camera capture, Photo Picker, and Voice Ask speech recognition
 * seamlessly and return straight to the expanded floating study window.
 */
class OverlayInputTrampolineActivity : ComponentActivity() {

    companion object {
        const val EXTRA_MODE = "overlay_input_mode"
        const val MODE_CAMERA = "camera"
        const val MODE_GALLERY = "gallery"
        const val MODE_VOICE = "voice"

        fun launch(context: Context, mode: String) {
            val intent = Intent(context, OverlayInputTrampolineActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(EXTRA_MODE, mode)
            }
            context.startActivity(intent)
        }
    }

    private var pendingCameraUri: Uri? = null

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) {
            val bitmap = CameraCaptureHelper.decodeSoftwareBitmap(this, uri)
            if (bitmap != null) {
                submitBitmapSolve(bitmap)
            }
        }
        restoreOverlayAndFinish()
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = CameraCaptureHelper.decodeSoftwareBitmap(this, uri)
            if (bitmap != null) {
                submitBitmapSolve(bitmap)
            }
        }
        restoreOverlayAndFinish()
    }

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                submitTextSolve(spoken)
            }
        }
        restoreOverlayAndFinish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_VOICE
        val app = application as MasterSolveApp

        lifecycleScope.launch {
            val settings = app.container.prefs.settingsFlow.first()
            try {
                when (mode) {
                    MODE_CAMERA -> {
                        val uri = CameraCaptureHelper.createTempCameraUri(this@OverlayInputTrampolineActivity)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    }
                    MODE_GALLERY -> {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    else -> {
                        voiceLauncher.launch(
                            CameraCaptureHelper.createVoiceAskIntent(settings.ttsLanguageTag)
                        )
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(
                    this@OverlayInputTrampolineActivity,
                    "Required system app not available on this device.",
                    Toast.LENGTH_SHORT
                ).show()
                restoreOverlayAndFinish()
            }
        }
    }

    private fun submitBitmapSolve(bitmap: android.graphics.Bitmap) {
        val app = application as MasterSolveApp
        lifecycleScope.launch {
            val exam = app.container.prefs.settingsFlow.first().activeExamMode
            app.container.activeSession.startNewSolve(
                bitmap = bitmap,
                textPrompt = null,
                examFocus = exam
            )
        }
    }

    private fun submitTextSolve(prompt: String) {
        val app = application as MasterSolveApp
        lifecycleScope.launch {
            val exam = app.container.prefs.settingsFlow.first().activeExamMode
            app.container.activeSession.startNewSolve(
                bitmap = null,
                textPrompt = prompt,
                examFocus = exam
            )
        }
    }

    private fun restoreOverlayAndFinish() {
        FloatingTutorService.restoreWindow(this)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
