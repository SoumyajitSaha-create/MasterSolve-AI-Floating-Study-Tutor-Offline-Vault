package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.FlashcardItem
import com.example.data.model.MasteryStatus
import com.example.data.model.WeakTopicItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SubjectMasterySummary(
    val subject: String,
    val total: Int,
    val mastered: Int
) {
    val progress: Float get() = if (total == 0) 0f else mastered.toFloat() / total.toFloat()
}

class MasteryViewModel(
    private val container: AppContainer
) : ViewModel() {

    val allQuestions: StateFlow<List<SavedQuestionEntity>> = container.vaultRepository.allQuestions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weakTopics: StateFlow<List<WeakTopicItem>> = container.vaultRepository.weakTopics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueForReview: StateFlow<List<SavedQuestionEntity>> = container.vaultRepository.dueForReview
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val flashcards: StateFlow<List<FlashcardItem>> = container.vaultRepository.flashcards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subjectBreakdown: StateFlow<List<SubjectMasterySummary>> = allQuestions
        .map { list ->
            list.groupBy { it.subject.ifBlank { "General" } }
                .map { (subject, items) ->
                    SubjectMasterySummary(
                        subject = subject,
                        total = items.size,
                        mastered = items.count { it.masteryStatus == MasteryStatus.MASTERED.name }
                    )
                }
                .sortedByDescending { it.total }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overallMasteryPercent: StateFlow<Float> = allQuestions
        .map { list ->
            if (list.isEmpty()) 0f
            else list.count { it.masteryStatus == MasteryStatus.MASTERED.name }.toFloat() / list.size.toFloat()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    fun markReviewedMastered(questionId: String) {
        viewModelScope.launch {
            container.vaultRepository.updateMasteryAndAdvanceSchedule(
                questionId = questionId,
                newStatus = MasteryStatus.MASTERED,
                advanceSpacedRepetition = true
            )
        }
    }

    fun markNeedsMoreRevision(questionId: String) {
        viewModelScope.launch {
            container.vaultRepository.updateMasteryAndAdvanceSchedule(
                questionId = questionId,
                newStatus = MasteryStatus.NEED_REVISION,
                advanceSpacedRepetition = false
            )
        }
    }

    fun openForReview(entity: SavedQuestionEntity) {
        container.activeSession.loadSavedQuestionIntoSession(entity)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MasteryViewModel(container) as T
    }
}
