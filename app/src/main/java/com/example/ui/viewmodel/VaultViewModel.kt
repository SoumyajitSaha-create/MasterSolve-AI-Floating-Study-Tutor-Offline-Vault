package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.ImportanceLevel
import com.example.data.model.MasteryStatus
import com.example.util.PdfExportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultFolder(
    val folderKey: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val questions: List<SavedQuestionEntity>,
    val masteredCount: Int,
    val veryImportantCount: Int,
    val withVisualsCount: Int,
    val latestUpdatedMillis: Long
)

data class VaultFilterState(
    val searchQuery: String = "",
    val selectedSubject: String = "All",
    val selectedChapter: String = "All",
    val selectedTopic: String = "All",
    val selectedImportance: ImportanceLevel? = null,
    val selectedMastery: MasteryStatus? = null,
    val openedFolderKey: String? = null,
    val selectedIdsForPdf: Set<String> = emptySet(),
    val isExportingPdf: Boolean = false,
    val statusMessage: String? = null,
    val lastExportedPdf: PdfExportResult? = null
)

class VaultViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _filterState = MutableStateFlow(VaultFilterState())
    val filterState: StateFlow<VaultFilterState> = _filterState.asStateFlow()

    val allQuestions: StateFlow<List<SavedQuestionEntity>> = container.vaultRepository.allQuestions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableSubjects: StateFlow<List<String>> = allQuestions
        .combine(_filterState) { list, _ ->
            listOf("All") + list.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("All"))

    val availableChapters: StateFlow<List<String>> = allQuestions
        .combine(_filterState) { list, filter ->
            val scoped = if (filter.selectedSubject == "All") {
                list
            } else {
                list.filter { it.subject.equals(filter.selectedSubject, ignoreCase = true) }
            }
            listOf("All") + scoped.map { it.chapter }.filter { it.isNotBlank() }.distinct().sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("All"))

    val availableTopics: StateFlow<List<String>> = allQuestions
        .combine(_filterState) { list, filter ->
            val scoped = list.filter { item ->
                val subjOk = filter.selectedSubject == "All" ||
                    item.subject.equals(filter.selectedSubject, ignoreCase = true)
                val chapOk = filter.selectedChapter == "All" ||
                    item.chapter.equals(filter.selectedChapter, ignoreCase = true)
                subjOk && chapOk
            }
            listOf("All") + scoped.map { it.topic }.filter { it.isNotBlank() }.distinct().sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("All"))

    val filteredQuestions: StateFlow<List<SavedQuestionEntity>> =
        combine(allQuestions, _filterState) { list, filter ->
            list.filter { item ->
                val subjOk = filter.selectedSubject == "All" ||
                    item.subject.equals(filter.selectedSubject, ignoreCase = true)
                val chapOk = filter.selectedChapter == "All" ||
                    item.chapter.equals(filter.selectedChapter, ignoreCase = true)
                val topicOk = filter.selectedTopic == "All" ||
                    item.topic.equals(filter.selectedTopic, ignoreCase = true)
                val impOk = filter.selectedImportance == null ||
                    item.importanceLevel == filter.selectedImportance.name
                val mastOk = filter.selectedMastery == null ||
                    item.masteryStatus == filter.selectedMastery.name
                val qOk = filter.searchQuery.isBlank() ||
                    item.questionSummary.contains(filter.searchQuery, ignoreCase = true) ||
                    item.originalQuestionText.contains(filter.searchQuery, ignoreCase = true) ||
                    item.chapter.contains(filter.searchQuery, ignoreCase = true) ||
                    item.topic.contains(filter.searchQuery, ignoreCase = true) ||
                    item.subject.contains(filter.searchQuery, ignoreCase = true) ||
                    (item.mistakeTag?.contains(filter.searchQuery, ignoreCase = true) == true) ||
                    (item.userNote?.contains(filter.searchQuery, ignoreCase = true) == true)
                subjOk && chapOk && topicOk && impOk && mastOk && qOk
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultFolders: StateFlow<List<VaultFolder>> = filteredQuestions
        .combine(_filterState) { questions, _ ->
            questions
                .groupBy { entity ->
                    val subj = entity.subject.trim().ifBlank { "General STEM" }
                    val chap = entity.chapter.trim().ifBlank { "Core Concepts" }
                    val top = entity.topic.trim().ifBlank { "Problem Solving" }
                    "${subj.lowercase()}||${chap.lowercase()}||${top.lowercase()}"
                }
                .map { (key, items) ->
                    val sortedItems = items.sortedByDescending { it.updatedAtMillis }
                    val head = sortedItems.first()
                    VaultFolder(
                        folderKey = key,
                        subject = head.subject.trim().ifBlank { "General STEM" },
                        chapter = head.chapter.trim().ifBlank { "Core Concepts" },
                        topic = head.topic.trim().ifBlank { "Problem Solving" },
                        questions = sortedItems,
                        masteredCount = sortedItems.count { it.masteryStatus == MasteryStatus.MASTERED.name },
                        veryImportantCount = sortedItems.count { it.importanceLevel == ImportanceLevel.VERY_IMPORTANT.name },
                        withVisualsCount = sortedItems.count {
                            !it.diagramImagePath.isNullOrBlank() ||
                                !it.diagramSvgMarkup.isNullOrBlank() ||
                                !it.solutionSheetImagePath.isNullOrBlank() ||
                                !it.solutionSheetSvgMarkup.isNullOrBlank()
                        },
                        latestUpdatedMillis = sortedItems.maxOf { it.updatedAtMillis }
                    )
                }
                .sortedByDescending { it.latestUpdatedMillis }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeOpenedFolder: StateFlow<VaultFolder?> =
        combine(vaultFolders, _filterState) { folders, filter ->
            val key = filter.openedFolderKey ?: return@combine null
            folders.firstOrNull { it.folderKey == key }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun openFolder(folderKey: String) {
        _filterState.update { it.copy(openedFolderKey = folderKey) }
    }

    fun closeFolder() {
        _filterState.update { it.copy(openedFolderKey = null) }
    }

    fun updateSearch(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    fun selectSubject(subject: String) {
        _filterState.update {
            it.copy(
                selectedSubject = subject,
                selectedChapter = "All",
                selectedTopic = "All",
                openedFolderKey = null
            )
        }
    }

    fun selectChapter(chapter: String) {
        _filterState.update {
            it.copy(
                selectedChapter = chapter,
                selectedTopic = "All",
                openedFolderKey = null
            )
        }
    }

    fun selectTopic(topic: String) {
        _filterState.update { it.copy(selectedTopic = topic, openedFolderKey = null) }
    }

    fun selectImportance(level: ImportanceLevel?) {
        _filterState.update {
            it.copy(selectedImportance = if (it.selectedImportance == level) null else level)
        }
    }

    fun selectMastery(status: MasteryStatus?) {
        _filterState.update {
            it.copy(selectedMastery = if (it.selectedMastery == status) null else status)
        }
    }

    fun toggleSelectForPdf(id: String) {
        _filterState.update { curr ->
            val updated = if (id in curr.selectedIdsForPdf) curr.selectedIdsForPdf - id else curr.selectedIdsForPdf + id
            curr.copy(selectedIdsForPdf = updated)
        }
    }

    fun clearPdfSelection() {
        _filterState.update { it.copy(selectedIdsForPdf = emptySet()) }
    }

    fun clearStatusMessage() {
        _filterState.update { it.copy(statusMessage = null) }
    }

    fun clearExportedPdf() {
        _filterState.update { it.copy(lastExportedPdf = null) }
    }

    fun exportFolderToPdf(folder: VaultFolder) {
        exportQuestionListToPdf(
            sheetTitle = "${folder.chapter} — ${folder.topic}",
            targets = folder.questions
        )
    }

    fun exportSelectedOrFilteredToPdf() {
        val currentFilter = _filterState.value
        val opened = activeOpenedFolder.value
        val targets = when {
            currentFilter.selectedIdsForPdf.isNotEmpty() -> {
                allQuestions.value.filter { it.id in currentFilter.selectedIdsForPdf }
            }
            opened != null -> opened.questions
            else -> filteredQuestions.value
        }

        val title = when {
            opened != null && currentFilter.selectedIdsForPdf.isEmpty() -> {
                "${opened.chapter} — ${opened.topic}"
            }
            else -> {
                val titleParts = listOf(
                    currentFilter.selectedSubject,
                    currentFilter.selectedChapter,
                    currentFilter.selectedTopic
                ).filter { it != "All" }
                if (titleParts.isEmpty()) {
                    "MasterSolve Revision Sheet"
                } else {
                    "${titleParts.joinToString(" • ")} Revision Sheet"
                }
            }
        }
        exportQuestionListToPdf(title, targets)
    }

    private fun exportQuestionListToPdf(sheetTitle: String, targets: List<SavedQuestionEntity>) {
        if (targets.isEmpty()) {
            _filterState.update { it.copy(statusMessage = "No saved questions available to export.") }
            return
        }
        if (_filterState.value.isExportingPdf) return

        viewModelScope.launch {
            _filterState.update {
                it.copy(
                    isExportingPdf = true,
                    statusMessage = null,
                    lastExportedPdf = null
                )
            }
            val result = container.pdfExporter.exportRevisionSheetPdf(sheetTitle, targets)
            result.onSuccess { exportResult ->
                _filterState.update {
                    it.copy(
                        isExportingPdf = false,
                        selectedIdsForPdf = emptySet(),
                        lastExportedPdf = exportResult,
                        statusMessage = null
                    )
                }
            }.onFailure { err ->
                _filterState.update {
                    it.copy(
                        isExportingPdf = false,
                        statusMessage = "PDF export failed: ${err.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun updateMastery(questionId: String, status: MasteryStatus) {
        viewModelScope.launch {
            container.vaultRepository.updateMasteryAndAdvanceSchedule(questionId, status)
        }
    }

    fun updateNotes(questionId: String, mistakeTag: String?, userNote: String?) {
        viewModelScope.launch {
            container.vaultRepository.updateNotesAndTag(questionId, mistakeTag, userNote)
            _filterState.update { it.copy(statusMessage = "Revision notes updated.") }
        }
    }

    fun deleteQuestion(questionId: String) {
        viewModelScope.launch {
            container.vaultRepository.deleteQuestion(questionId)
            _filterState.update {
                it.copy(
                    selectedIdsForPdf = it.selectedIdsForPdf - questionId,
                    statusMessage = "Removed from Question Vault."
                )
            }
        }
    }

    fun openQuestionInSession(entity: SavedQuestionEntity) {
        container.activeSession.loadSavedQuestionIntoSession(entity)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VaultViewModel(container) as T
    }
}
