package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.AiConnectionMode
import com.example.data.model.AppSettings
import com.example.data.model.ExamFocus
import com.example.data.model.ImageModelOption
import com.example.data.model.ReasoningModelOption
import com.example.data.model.ThinkingDepth
import com.example.firebase.GoogleAuthManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsActionUiState(
    val signedInUser: FirebaseUser? = Firebase.auth.currentUser,
    val hasStoredApiKey: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestMessage: String? = null,
    val connectionTestIsError: Boolean = false,
    val isSyncingCloud: Boolean = false,
    val cloudSyncMessage: String? = null
)

class SettingsViewModel(
    private val container: AppContainer
) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _uiState = MutableStateFlow(
        SettingsActionUiState(
            signedInUser = Firebase.auth.currentUser,
            hasStoredApiKey = container.prefs.hasDirectApiKey()
        )
    )
    val uiState: StateFlow<SettingsActionUiState> = _uiState.asStateFlow()

    fun refreshAuthState() {
        _uiState.update {
            it.copy(
                signedInUser = Firebase.auth.currentUser,
                hasStoredApiKey = container.prefs.hasDirectApiKey()
            )
        }
    }

    fun signInWithGoogle(activity: Activity) {
        GoogleAuthManager.signInWithGoogle(
            activity = activity,
            scope = viewModelScope,
            onAuthSuccess = { user ->
                _uiState.update {
                    it.copy(
                        signedInUser = user,
                        cloudSyncMessage = "Signed in as ${user.displayName ?: user.email ?: "Student"}. Syncing Vault..."
                    )
                }
                syncCloudNow()
            },
            onAuthError = { err ->
                _uiState.update { it.copy(cloudSyncMessage = "Sign-In failed: $err") }
            },
            onAuthCancelled = {
                _uiState.update { it.copy(cloudSyncMessage = "Google Sign-In cancelled.") }
            }
        )
    }

    fun signOut(context: Context) {
        GoogleAuthManager.signOut(context, viewModelScope) {
            _uiState.update {
                it.copy(
                    signedInUser = null,
                    cloudSyncMessage = "Signed out. Offline Vault remains safely on device."
                )
            }
        }
    }

    fun syncCloudNow() {
        if (_uiState.value.isSyncingCloud) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCloud = true, cloudSyncMessage = null) }
            val result = container.vaultRepository.syncAllWithCloud()
            result.onSuccess { count ->
                _uiState.update {
                    it.copy(
                        isSyncingCloud = false,
                        cloudSyncMessage = if (count > 0) "Cloud Sync complete ($count records synced)." else "Everything is up to date in Cloud Firestore."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSyncingCloud = false,
                        cloudSyncMessage = "Sync failed: ${err.localizedMessage ?: "Check network & sign-in"}"
                    )
                }
            }
        }
    }

    fun setConnectionMode(mode: AiConnectionMode) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(connectionMode = mode) }
            _uiState.update { it.copy(connectionTestMessage = null) }
        }
    }

    fun saveDirectApiKey(rawKey: String) {
        container.prefs.saveDirectApiKey(rawKey)
        val hasKey = container.prefs.hasDirectApiKey()
        _uiState.update {
            it.copy(
                hasStoredApiKey = hasKey,
                connectionTestMessage = if (hasKey) "API key encrypted in Android Keystore." else "Direct API key cleared.",
                connectionTestIsError = false
            )
        }
    }

    fun testAiConnection() {
        if (_uiState.value.isTestingConnection) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingConnection = true,
                    connectionTestMessage = null,
                    connectionTestIsError = false
                )
            }
            val result = container.aiTutorRepository.testActiveConnection()
            result.onSuccess { msg ->
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestMessage = msg,
                        connectionTestIsError = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestMessage = err.localizedMessage ?: "Connection test failed.",
                        connectionTestIsError = true
                    )
                }
            }
        }
    }

    fun setReasoningModel(model: ReasoningModelOption) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(reasoningModel = model) }
            _uiState.update { it.copy(connectionTestMessage = null) }
        }
    }

    fun setThinkingDepth(depth: ThinkingDepth) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(thinkingDepth = depth) }
        }
    }

    fun setImageModel(model: ImageModelOption) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(imageModel = model) }
        }
    }

    fun setAutoGenerateDiagrams(enabled: Boolean) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(autoGenerateDiagrams = enabled) }
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(cloudSyncEnabled = enabled) }
        }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(darkTheme = dark) }
        }
    }

    fun setBubbleSize(sizeDp: Float) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(bubbleSizeDp = sizeDp) }
        }
    }

    fun setBubbleOpacity(opacity: Float) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(bubbleOpacity = opacity) }
        }
    }

    fun setFloatingWindowOpacity(opacity: Float) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(floatingWindowOpacity = opacity) }
        }
    }

    fun setTtsSpeed(speed: Float) {
        container.audioTutor.setSpeed(speed)
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(ttsSpeed = speed) }
        }
    }

    fun setTtsLanguageTag(tag: String) {
        container.audioTutor.setLanguage(tag)
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(ttsLanguageTag = tag) }
        }
    }

    fun toggleExamFocus(focus: ExamFocus) {
        viewModelScope.launch {
            container.prefs.updateSettings { curr ->
                val updated = if (focus in curr.examFocusSet && curr.examFocusSet.size > 1) {
                    curr.examFocusSet - focus
                } else {
                    curr.examFocusSet + focus
                }
                curr.copy(
                    examFocusSet = updated,
                    activeExamMode = if (curr.activeExamMode in updated) curr.activeExamMode else updated.first()
                )
            }
        }
    }

    fun resetOnboardingToRevisit() {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(onboardingCompleted = false) }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
