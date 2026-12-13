package com.example.overlay

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.MasterSolveApp

/**
 * Transparent trampoline activity that requests fresh MediaProjection screen capture consent
 * gracefully on Android 14/15 when a single-use token expires while the Floating Tutor Service is active.
 */
class ScreenCapturePermissionActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val app = application as MasterSolveApp
        app.container.screenCaptureManager.storeProjectionConsent(
            resultCode = result.resultCode,
            data = result.data
        )
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MasterSolveApp
        try {
            captureLauncher.launch(app.container.screenCaptureManager.createCaptureConsentIntent())
        } catch (_: Exception) {
            app.container.screenCaptureManager.storeProjectionConsent(Activity.RESULT_CANCELED, null)
            finish()
        }
    }
}
