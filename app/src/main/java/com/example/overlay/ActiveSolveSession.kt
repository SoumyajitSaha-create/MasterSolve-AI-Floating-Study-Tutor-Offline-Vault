package com.example.overlay

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.ai.AiTutorRepository
import com.example.data.ai.StructuredSolutionParser
import com.example.data.local.ImageFileStore
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.ExamFocus
import com.example.data.model.FollowUpMessage
import com.example.data.model.MasteryStatus
import com.example.data.model.PracticeQuestion
import com.example.data.model.PyqMatch
import com.example.data.model.ReasoningModelOption
import com.example.data.model.StructuredSolution
import com.example.data.prefs.SecurePreferences
import com.example.data.repository.QuestionVaultRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface SolvePhase {
    data object Idle : SolvePhase
    data class Analyzing(val stageMessage: String) : SolvePhase
    data class Ready(val solution: StructuredSolution) : SolvePhase
    data class Error(val message: String) : SolvePhase
}

sealed interface AsyncImageState {
    data object Idle : AsyncImageState
    data object Loading : AsyncImageState
    data class Ready(val bitmap: Bitmap) : AsyncImageState
    data class SvgFallback(val svgMarkup: String, val caption: String) : AsyncImageState
    data class Error(val message: String) : AsyncImageState
}

sealed interface PyqPhase {
    data object Idle : PyqPhase
    data object Loading : PyqPhase
    data class Ready(
        val pyqs: List<PyqMatch>,
        val practice: List<PracticeQuestion>
    ) : PyqPhase
    data class Error(val message: String) : PyqPhase
}

data class ActiveSolveState(
    val floatingServiceRunning: Boolean = false,
    val questionBitmap: Bitmap? = null,
    val questionTextInput: String = "",
    val examFocus: ExamFocus = ExamFocus.JEE_MAIN,
    val solvePhase: SolvePhase = SolvePhase.Idle,
    val diagramState: AsyncImageState = AsyncImageState.Idle,
    val solutionSheetState: AsyncImageState = AsyncImageState.Idle,
    val pyqPhase: PyqPhase = PyqPhase.Idle,
    val followUpMessages: List<FollowUpMessage> = emptyList(),
    val isFollowUpSending: Boolean = false,
    val savedQuestionId: String? = null,
    val savedMistakeTag: String? = null,
    val savedUserNote: String? = null,
    val isSavingToVault: Boolean = false,
    val statusBannerMessage: String? = null,
    val statusBannerIsError: Boolean = false,
    val lastDownloadedUri: Uri? = null
)

class ActiveSolveSession(
    private val aiRepo: AiTutorRepository,
    private val vaultRepo: QuestionVaultRepository,
    private val imageStore: ImageFileStore,
    private val prefs: SecurePreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeSolveJob: Job? = null

    private val _state = MutableStateFlow(ActiveSolveState())
    val state: StateFlow<ActiveSolveState> = _state.asStateFlow()

    fun setFloatingServiceRunning(running: Boolean) {
        _state.update { it.copy(floatingServiceRunning = running) }
    }

    fun clearBanner() {
        _state.update { it.copy(statusBannerMessage = null, statusBannerIsError = false) }
    }

    fun startNewSolve(
        bitmap: Bitmap?,
        textPrompt: String?,
        examFocus: ExamFocus
    ) {
        activeSolveJob?.cancel()
        activeSolveJob = scope.launch {
            _state.update {
                it.copy(
                    questionBitmap = bitmap,
                    questionTextInput = textPrompt.orEmpty(),
                    examFocus = examFocus,
                    solvePhase = SolvePhase.Analyzing("Analyzing question & reading equations..."),
                    diagramState = AsyncImageState.Idle,
                    solutionSheetState = AsyncImageState.Idle,
                    pyqPhase = PyqPhase.Idle,
                    followUpMessages = emptyList(),
                    savedQuestionId = null,
                    statusBannerMessage = null
                )
            }

            val result = aiRepo.solveQuestion(
                questionBitmap = bitmap,
                questionText = textPrompt,
                examFocus = examFocus,
                onProgressStage = { stage ->
                    _state.update { s ->
                        if (s.solvePhase is SolvePhase.Analyzing) {
                            s.copy(solvePhase = SolvePhase.Analyzing(stage))
                        } else s
                    }
                }
            )

            result.onSuccess { solution ->
                _state.update {
                    it.copy(
                        solvePhase = SolvePhase.Ready(solution),
                        pyqPhase = if (solution.pyqMatches.isNotEmpty() || solution.practiceQuestions.isNotEmpty()) {
                            PyqPhase.Ready(solution.pyqMatches, solution.practiceQuestions)
                        } else {
                            PyqPhase.Idle
                        }
                    )
                }
                prefs.recordQuestionSolved()

                // Auto-trigger Nano Banana conceptual diagram when relevant & enabled
                val settings = prefs.settingsFlow.first()
                if (settings.autoGenerateDiagrams && solution.requiresVisualDiagram) {
                    generateConceptualDiagram(solution)
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        solvePhase = SolvePhase.Error(
                            err.localizedMessage ?: "Failed to solve question. Please check connection or model settings."
                        )
                    )
                }
            }
        }
    }

    fun retryWithLighterModel(model: ReasoningModelOption) {
        scope.launch {
            prefs.updateSettings { it.copy(reasoningModel = model) }
            val current = _state.value
            startNewSolve(current.questionBitmap, current.questionTextInput, current.examFocus)
        }
    }

    fun generateConceptualDiagram(solutionOverride: StructuredSolution? = null) {
        val solution = solutionOverride
            ?: (_state.value.solvePhase as? SolvePhase.Ready)?.solution
            ?: return
        scope.launch {
            _state.update { it.copy(diagramState = AsyncImageState.Loading) }
            val result = aiRepo.generateConceptualDiagram(solution)
            result.onSuccess { bmp ->
                _state.update { it.copy(diagramState = AsyncImageState.Ready(bmp)) }
                val savedId = _state.value.savedQuestionId
                if (savedId != null) {
                    runCatching { vaultRepo.attachDiagramAfterSave(savedId, bmp) }
                }
            }.onFailure { err ->
                // Free-tier Spark fallback: render a clean labeled inline SVG conceptual diagram
                val svgFallback = aiRepo.generateInlineSvgDiagram(solution, isSolutionSheet = false)
                svgFallback.onSuccess { svgMarkup ->
                    _state.update {
                        it.copy(
                            diagramState = AsyncImageState.SvgFallback(
                                svgMarkup = svgMarkup,
                                caption = "**Labeled Vector Diagram:** ${solution.topic} (${solution.chapter})"
                            )
                        )
                    }
                    val savedId = _state.value.savedQuestionId
                    if (savedId != null) {
                        runCatching { vaultRepo.attachDiagramSvgAfterSave(savedId, svgMarkup) }
                    }
                }.onFailure {
                    _state.update {
                        it.copy(
                            diagramState = AsyncImageState.Error(
                                err.localizedMessage ?: "Diagram generation failed."
                            )
                        )
                    }
                }
            }
        }
    }

    fun generateSolutionSheetImage() {
        val solution = (_state.value.solvePhase as? SolvePhase.Ready)?.solution ?: return
        scope.launch {
            _state.update { it.copy(solutionSheetState = AsyncImageState.Loading) }
            val dark = prefs.settingsFlow.first().darkTheme
            val result = aiRepo.generateVisualSolutionSheet(solution, darkBoard = dark)
            result.onSuccess { bmp ->
                _state.update { it.copy(solutionSheetState = AsyncImageState.Ready(bmp)) }
                // Automatically attach generated solution sheet if the user already saved this question!
                val savedId = _state.value.savedQuestionId
                if (savedId != null) {
                    runCatching { vaultRepo.attachSolutionSheetAfterSave(savedId, bmp) }
                        .onSuccess {
                            _state.update {
                                it.copy(
                                    statusBannerMessage = "Solution Sheet generated & attached to your Vault record ✓",
                                    statusBannerIsError = false
                                )
                            }
                        }
                }
            }.onFailure { err ->
                // Free-tier Spark fallback: render a clean inline SVG Visual Solution Summary Card
                val svgFallback = aiRepo.generateInlineSvgDiagram(solution, isSolutionSheet = true)
                svgFallback.onSuccess { svgMarkup ->
                    _state.update {
                        it.copy(
                            solutionSheetState = AsyncImageState.SvgFallback(
                                svgMarkup = svgMarkup,
                                caption = "**Visual Solution Summary:** ${solution.finalAnswer}"
                            )
                        )
                    }
                    val savedId = _state.value.savedQuestionId
                    if (savedId != null) {
                        runCatching { vaultRepo.attachSolutionSheetSvgAfterSave(savedId, svgMarkup) }
                            .onSuccess {
                                _state.update {
                                    it.copy(
                                        statusBannerMessage = "Visual Summary Card attached to your Vault record ✓",
                                        statusBannerIsError = false
                                    )
                                }
                            }
                    }
                }.onFailure {
                    _state.update {
                        it.copy(
                            solutionSheetState = AsyncImageState.Error(
                                err.localizedMessage ?: "Visual Solution Sheet generation failed."
                            )
                        )
                    }
                }
            }
        }
    }

    fun downloadImageToGallery(bitmap: Bitmap, prefix: String) {
        scope.launch {
            val res = imageStore.exportToGallery(bitmap, prefix)
            res.onSuccess { uri ->
                _state.update {
                    it.copy(
                        lastDownloadedUri = uri,
                        statusBannerMessage = "Saved to Gallery → Pictures/MasterSolveAI/",
                        statusBannerIsError = false
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        statusBannerMessage = "Gallery save failed: ${err.localizedMessage ?: "Unknown error"}",
                        statusBannerIsError = true
                    )
                }
            }
        }
    }

    fun loadPyqsAndPractice() {
        val solution = (_state.value.solvePhase as? SolvePhase.Ready)?.solution ?: return
        if (_state.value.pyqPhase is PyqPhase.Loading) return
        scope.launch {
            _state.update { it.copy(pyqPhase = PyqPhase.Loading) }
            val result = aiRepo.fetchPyqsAndPractice(solution, _state.value.examFocus)
            result.onSuccess { (pyqs, practice) ->
                val updatedSolution = solution.copy(
                    pyqMatches = pyqs,
                    practiceQuestions = practice
                )
                _state.update {
                    it.copy(
                        solvePhase = SolvePhase.Ready(updatedSolution),
                        pyqPhase = PyqPhase.Ready(pyqs, practice)
                    )
                }
                // Patch saved Vault record so PYQs and 4-tier practice stay 100% offline too
                val savedId = _state.value.savedQuestionId
                if (savedId != null) {
                    runCatching { vaultRepo.updateStructuredSolutionAfterSave(savedId, updatedSolution) }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        pyqPhase = PyqPhase.Error(
                            err.localizedMessage ?: "Unable to fetch PYQs & practice questions."
                        )
                    )
                }
            }
        }
    }

    fun togglePracticeMastered(index: Int) {
        val currentPyq = _state.value.pyqPhase as? PyqPhase.Ready ?: return
        if (index !in currentPyq.practice.indices) return
        val updatedList = currentPyq.practice.mapIndexed { i, q ->
            if (i == index) q.copy(mastered = !q.mastered) else q
        }
        val currentSol = (_state.value.solvePhase as? SolvePhase.Ready)?.solution
        _state.update {
            it.copy(
                pyqPhase = currentPyq.copy(practice = updatedList),
                solvePhase = if (currentSol != null) {
                    SolvePhase.Ready(currentSol.copy(practiceQuestions = updatedList))
                } else it.solvePhase
            )
        }
        val savedId = _state.value.savedQuestionId
        if (savedId != null) {
            scope.launch {
                vaultRepo.togglePracticeQuestionMastered(savedId, index)
            }
        }
    }

    fun sendFollowUpDoubt(questionText: String) {
        val trimmed = questionText.trim()
        if (trimmed.isEmpty()) return
        val solution = (_state.value.solvePhase as? SolvePhase.Ready)?.solution ?: return
        if (_state.value.isFollowUpSending) return

        val userMsg = FollowUpMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed
        )
        val priorHistory = _state.value.followUpMessages
        _state.update {
            it.copy(
                followUpMessages = it.followUpMessages + userMsg,
                isFollowUpSending = true
            )
        }

        scope.launch {
            try {
                val reply = aiRepo.askFollowUpDoubt(solution, priorHistory, trimmed)
                reply.onSuccess { answer ->
                    val aiMsg = FollowUpMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = answer
                    )
                    _state.update {
                        it.copy(
                            followUpMessages = it.followUpMessages + aiMsg,
                            isFollowUpSending = false
                        )
                    }
                }.onFailure { err ->
                    val errMsg = FollowUpMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = "Unable to answer follow-up: ${err.localizedMessage ?: "Please retry."}"
                    )
                    _state.update {
                        it.copy(
                            followUpMessages = it.followUpMessages + errMsg,
                            isFollowUpSending = false
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun saveCurrentToVault(mistakeTag: String?, userNote: String?) {
        val current = _state.value
        val baseSolution = (current.solvePhase as? SolvePhase.Ready)?.solution ?: return
        if (current.isSavingToVault) return

        // Merge any loaded PYQs & 4-tier practice into the saved solution JSON bundle
        val readyPyq = current.pyqPhase as? PyqPhase.Ready
        val fullSolution = if (readyPyq != null) {
            baseSolution.copy(
                pyqMatches = readyPyq.pyqs,
                practiceQuestions = readyPyq.practice
            )
        } else {
            baseSolution
        }

        val diagBmp = (current.diagramState as? AsyncImageState.Ready)?.bitmap
        val diagSvg = (current.diagramState as? AsyncImageState.SvgFallback)?.svgMarkup
        val sheetBmp = (current.solutionSheetState as? AsyncImageState.Ready)?.bitmap
        val sheetSvg = (current.solutionSheetState as? AsyncImageState.SvgFallback)?.svgMarkup

        scope.launch {
            _state.update { it.copy(isSavingToVault = true) }
            try {
                val saved = withContext(Dispatchers.IO) {
                    vaultRepo.saveSolvedQuestion(
                        solution = fullSolution,
                        questionBitmap = current.questionBitmap,
                        diagramBitmap = diagBmp,
                        solutionSheetBitmap = sheetBmp,
                        originalQuestionText = current.questionTextInput,
                        diagramSvgMarkup = diagSvg,
                        solutionSheetSvgMarkup = sheetSvg,
                        mistakeTag = mistakeTag,
                        userNote = userNote,
                        existingId = current.savedQuestionId
                    )
                }
                _state.update {
                    it.copy(
                        isSavingToVault = false,
                        savedQuestionId = saved.id,
                        savedMistakeTag = saved.mistakeTag,
                        savedUserNote = saved.userNote,
                        statusBannerMessage = "Saved to Vault ✓ (${saved.chapter} • ${saved.topic})",
                        statusBannerIsError = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ActiveSolveSession", "Failed to save question to Vault", e)
                _state.update {
                    it.copy(
                        isSavingToVault = false,
                        statusBannerMessage = "Save failed: ${e.localizedMessage ?: "Could not write to offline Vault"}",
                        statusBannerIsError = true
                    )
                }
            }
        }
    }

    fun loadSavedQuestionIntoSession(entity: SavedQuestionEntity) {
        scope.launch {
            try {
                val parsed = StructuredSolutionParser.parseSolutionJson(entity.structuredJson, entity.examCategory)
                val (qBmp, dBmp, sBmp) = withContext(Dispatchers.IO) {
                    Triple(
                        imageStore.loadBitmapPrivate(entity.questionImagePath),
                        imageStore.loadBitmapPrivate(entity.diagramImagePath),
                        imageStore.loadBitmapPrivate(entity.solutionSheetImagePath)
                    )
                }

                val practiceWithMask = parsed.practiceQuestions.mapIndexed { idx, pq ->
                    val done = (entity.practiceCompletedMask and (1 shl idx)) != 0
                    pq.copy(mastered = done)
                }

                val restoredDiagramState = when {
                    dBmp != null -> AsyncImageState.Ready(dBmp)
                    !entity.diagramSvgMarkup.isNullOrBlank() -> AsyncImageState.SvgFallback(
                        svgMarkup = entity.diagramSvgMarkup,
                        caption = "**Labeled Vector Diagram:** ${parsed.topic} (${parsed.chapter})"
                    )
                    else -> AsyncImageState.Idle
                }

                val restoredSheetState = when {
                    sBmp != null -> AsyncImageState.Ready(sBmp)
                    !entity.solutionSheetSvgMarkup.isNullOrBlank() -> AsyncImageState.SvgFallback(
                        svgMarkup = entity.solutionSheetSvgMarkup,
                        caption = "**Visual Solution Summary:** ${parsed.finalAnswer}"
                    )
                    else -> AsyncImageState.Idle
                }

                _state.update {
                    ActiveSolveState(
                        floatingServiceRunning = it.floatingServiceRunning,
                        questionBitmap = qBmp,
                        questionTextInput = entity.originalQuestionText.ifBlank { parsed.questionSummary },
                        examFocus = ExamFocus.fromNameOrDefault(entity.examCategory),
                        solvePhase = SolvePhase.Ready(parsed.copy(practiceQuestions = practiceWithMask)),
                        diagramState = restoredDiagramState,
                        solutionSheetState = restoredSheetState,
                        pyqPhase = if (parsed.pyqMatches.isNotEmpty() || practiceWithMask.isNotEmpty()) {
                            PyqPhase.Ready(parsed.pyqMatches, practiceWithMask)
                        } else PyqPhase.Idle,
                        savedQuestionId = entity.id,
                        savedMistakeTag = entity.mistakeTag,
                        savedUserNote = entity.userNote
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ActiveSolveSession", "Failed to load saved question ${entity.id}", e)
                _state.update {
                    it.copy(
                        statusBannerMessage = "Could not load saved question: ${e.localizedMessage ?: "Corrupt record"}",
                        statusBannerIsError = true
                    )
                }
            }
        }
    }

    fun resetToIdle() {
        activeSolveJob?.cancel()
        _state.update {
            ActiveSolveState(
                floatingServiceRunning = it.floatingServiceRunning,
                examFocus = it.examFocus
            )
        }
    }

    fun markSavedMasteryStatus(status: MasteryStatus) {
        val savedId = _state.value.savedQuestionId ?: return
        scope.launch {
            vaultRepo.updateMasteryAndAdvanceSchedule(savedId, status)
            _state.update { it.copy(statusBannerMessage = "Marked as ${status.label}") }
        }
    }
}
