package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.model.AppSettings
import com.example.firebase.GoogleAuthManager
import com.example.firebase.configureAppCheck
import com.example.ui.MasterSolveRoot
import com.example.ui.theme.MasterSolveTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val openTabRequest = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check immediately after super.onCreate and BEFORE UI / ViewModels
        // so launch Intent extras (FIREBASE_APPCHECK_DEBUG_TOKEN) are persisted synchronously.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        openTabRequest.value = intent?.getStringExtra("open_tab")

        val app = application as MasterSolveApp
        val container = app.container

        // Silent auto sign-in if the user previously authorized Google Sign-In
        GoogleAuthManager.attemptAutoSignIn(
            context = this,
            onAuthSuccess = {
                lifecycleScope.launch {
                    container.vaultRepository.syncAllWithCloud()
                }
            },
            onUnauthenticated = {},
            scope = lifecycleScope
        )

        setContent {
            val settings by container.prefs.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val tabOverride by openTabRequest

            LaunchedEffect(settings.ttsSpeed, settings.ttsLanguageTag) {
                container.audioTutor.setSpeed(settings.ttsSpeed)
                container.audioTutor.setLanguage(settings.ttsLanguageTag)
            }

            LaunchedEffect(settings.darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (settings.darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (settings.darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            MasterSolveTheme(darkTheme = settings.darkTheme) {
                MasterSolveRoot(
                    container = container,
                    initialTabOverride = tabOverride,
                    onMoveAppToBackground = { moveTaskToBack(true) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!intent.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN").isNullOrBlank()) {
            configureAppCheck(this, intent)
        }
        openTabRequest.value = intent.getStringExtra("open_tab")
    }
}
