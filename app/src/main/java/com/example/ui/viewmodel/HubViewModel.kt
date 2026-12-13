package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.AppSettings
import com.example.data.model.ExamFocus
import com.example.data.model.StudyStats
import com.example.overlay.ActiveSolveState
import com.example.overlay.FloatingTutorService
import com.example.util.PomodoroState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HubViewModel(
    private val container: AppContainer
) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val onboardingCompletedState: StateFlow<Boolean?> = container.prefs.settingsFlow
        .map<AppSettings, Boolean?> { it.onboardingCompleted }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val studyStats: StateFlow<StudyStats> = container.prefs.studyStatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyStats())

    val pomodoroState: StateFlow<PomodoroState> = container.pomodoro.state

    val activeSolveState: StateFlow<ActiveSolveState> = container.activeSession.state

    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline

    val hasScreenCaptureConsent: StateFlow<Boolean> = container.screenCaptureManager.hasConsent

    val recentQuestions: StateFlow<List<SavedQuestionEntity>> = container.vaultRepository.allQuestions
        .map { it.take(8) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSavedCount: StateFlow<Int> = container.vaultRepository.allQuestions
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val dueReviewCount: StateFlow<Int> = container.vaultRepository.dueForReview
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun togglePomodoro() = container.pomodoro.toggleStartPause()

    fun resetPomodoro() = container.pomodoro.reset()

    fun setPomodoroPreset(workMin: Int, breakMin: Int) {
        container.pomodoro.configurePreset(workMin, breakMin)
        viewModelScope.launch {
            container.prefs.updateSettings {
                it.copy(pomodoroWorkMinutes = workMin, pomodoroBreakMinutes = breakMin)
            }
        }
    }

    fun selectActiveExamMode(focus: ExamFocus) {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(activeExamMode = focus) }
        }
    }

    fun toggleExamFocusInSet(focus: ExamFocus) {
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

    fun completeOnboarding() {
        viewModelScope.launch {
            container.prefs.updateSettings { it.copy(onboardingCompleted = true) }
        }
    }

    fun startFloatingTutor(context: Context) {
        FloatingTutorService.startService(context)
    }

    fun stopFloatingTutor(context: Context) {
        FloatingTutorService.stopService(context)
    }

    fun solveFromBitmapOrText(bitmap: Bitmap?, textPrompt: String?) {
        val exam = settings.value.activeExamMode
        container.activeSession.startNewSolve(
            bitmap = bitmap,
            textPrompt = textPrompt,
            examFocus = exam
        )
    }

    fun openSavedQuestion(entity: SavedQuestionEntity) {
        container.activeSession.loadSavedQuestionIntoSession(entity)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HubViewModel(container) as T
    }
}
