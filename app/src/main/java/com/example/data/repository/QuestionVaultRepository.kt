package com.example.data.repository

import android.graphics.Bitmap
import com.example.data.ai.StructuredSolutionParser
import com.example.data.local.ImageFileStore
import com.example.data.local.SavedQuestionDao
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.ExamFocus
import com.example.data.model.FlashcardItem
import com.example.data.model.ImportanceLevel
import com.example.data.model.MasteryStatus
import com.example.data.model.StructuredSolution
import com.example.data.model.WeakTopicItem
import com.example.data.prefs.SecurePreferences
import com.example.data.remote.FirestoreSyncRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit

class QuestionVaultRepository(
    private val dao: SavedQuestionDao,
    private val imageStore: ImageFileStore,
    private val firestoreSync: FirestoreSyncRepository,
    private val prefs: SecurePreferences
) {
    val allQuestions: Flow<List<SavedQuestionEntity>> = dao.observeAllQuestions()

    val weakTopics: Flow<List<WeakTopicItem>> = allQuestions.map { list ->
        list.groupBy { it.subject to it.chapter }
            .map { (key, items) ->
                val total = items.size
                val mastered = items.count { it.masteryStatus == MasteryStatus.MASTERED.name }
                val veryImp = items.count { it.importanceLevel == ImportanceLevel.VERY_IMPORTANT.name }
                val needsRev = items.count { it.masteryStatus == MasteryStatus.NEED_REVISION.name }
                WeakTopicItem(
                    subject = key.first,
                    chapter = key.second,
                    totalQuestions = total,
                    veryImportantCount = veryImp,
                    needsRevisionCount = needsRev,
                    masteryPercent = if (total == 0) 0f else mastered.toFloat() / total.toFloat()
                )
            }
            .sortedWith(
                compareByDescending<WeakTopicItem> { it.needsRevisionCount }
                    .thenByDescending { it.veryImportantCount }
                    .thenBy { it.masteryPercent }
            )
    }

    val dueForReview: Flow<List<SavedQuestionEntity>> = allQuestions.map { list ->
        val now = System.currentTimeMillis()
        list.filter {
            it.masteryStatus != MasteryStatus.MASTERED.name || it.nextReviewAtMillis <= now
        }.sortedBy { it.nextReviewAtMillis }
    }

    val flashcards: Flow<List<FlashcardItem>> = allQuestions.map { list ->
        val cards = mutableListOf<FlashcardItem>()
        list.forEach { entity ->
            val parsed = try {
                StructuredSolutionParser.parseSolutionJson(entity.structuredJson, entity.examCategory)
            } catch (_: Exception) {
                null
            }
            parsed?.formulas?.forEach { formula ->
                if (formula.formulaLatex.isNotBlank()) {
                    cards.add(
                        FlashcardItem(
                            questionId = entity.id,
                            subject = entity.subject,
                            chapter = entity.chapter,
                            frontPrompt = "${formula.title} (${entity.topic})",
                            backAnswer = "${formula.formulaLatex}\n\n${formula.variablesAndUnits}",
                            categoryLabel = "Formula"
                        )
                    )
                }
            }
            parsed?.thingsToRemember?.take(2)?.forEach { rule ->
                cards.add(
                    FlashcardItem(
                        questionId = entity.id,
                        subject = entity.subject,
                        chapter = entity.chapter,
                        frontPrompt = "Key Checkpoint: ${entity.chapter} — ${entity.topic}",
                        backAnswer = rule,
                        categoryLabel = "Golden Rule"
                    )
                )
            }
        }
        cards
    }

    suspend fun saveSolvedQuestion(
        solution: StructuredSolution,
        questionBitmap: Bitmap?,
        diagramBitmap: Bitmap?,
        solutionSheetBitmap: Bitmap?,
        originalQuestionText: String? = null,
        diagramSvgMarkup: String? = null,
        solutionSheetSvgMarkup: String? = null,
        mistakeTag: String? = null,
        userNote: String? = null,
        existingId: String? = null
    ): SavedQuestionEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = existingId ?: "q_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val existing = dao.getById(id)
        val qImgPath = when {
            questionBitmap != null -> existing?.questionImagePath
                ?: imageStore.saveBitmapPrivate(questionBitmap, "q_$id")
            else -> existing?.questionImagePath
        }
        val dImgPath = when {
            diagramBitmap != null -> imageStore.saveBitmapPrivate(diagramBitmap, "diag_$id")
            else -> existing?.diagramImagePath
        }
        val sImgPath = when {
            solutionSheetBitmap != null -> imageStore.saveBitmapPrivate(solutionSheetBitmap, "sheet_$id")
            else -> existing?.solutionSheetImagePath
        }

        // 1-3-7-21 day spaced repetition schedule: Stage 0 starts due in 1 day
        val nextReview = existing?.nextReviewAtMillis ?: (now + TimeUnit.DAYS.toMillis(1))
        val resolvedOriginalText = originalQuestionText?.trim()?.ifBlank { null }
            ?: existing?.originalQuestionText?.ifBlank { null }
            ?: solution.questionSummary

        val entity = SavedQuestionEntity(
            id = id,
            subject = solution.subject.ifBlank { "General STEM" },
            chapter = solution.chapter.ifBlank { "Core Concepts" },
            topic = solution.topic.ifBlank { "Problem Solving" },
            examCategory = solution.examCategory,
            difficulty = solution.difficulty.name,
            targetTimeMinutes = solution.targetTimeMinutes,
            importanceLevel = solution.importanceLevel.name,
            importanceReasoning = solution.importanceReasoning,
            questionSummary = solution.questionSummary,
            finalAnswer = solution.finalAnswer,
            structuredJson = StructuredSolutionParser.toJsonString(solution),
            questionImagePath = qImgPath,
            diagramImagePath = dImgPath,
            solutionSheetImagePath = sImgPath,
            masteryStatus = existing?.masteryStatus ?: MasteryStatus.NEED_REVISION.name,
            repetitionStage = existing?.repetitionStage ?: 0,
            nextReviewAtMillis = nextReview,
            mistakeTag = mistakeTag?.trim()?.ifBlank { null } ?: existing?.mistakeTag,
            userNote = userNote?.trim()?.ifBlank { null } ?: existing?.userNote,
            practiceCompletedMask = existing?.practiceCompletedMask ?: 0,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncedToCloud = false,
            originalQuestionText = resolvedOriginalText,
            diagramSvgMarkup = diagramSvgMarkup?.ifBlank { null } ?: existing?.diagramSvgMarkup,
            solutionSheetSvgMarkup = solutionSheetSvgMarkup?.ifBlank { null } ?: existing?.solutionSheetSvgMarkup
        )

        dao.upsert(entity)
        runCatching { tryCloudUpsert(entity) }
        entity
    }

    suspend fun attachSolutionSheetAfterSave(questionId: String, sheetBitmap: Bitmap) =
        withContext(Dispatchers.IO) {
            val path = imageStore.saveBitmapPrivate(sheetBitmap, "sheet_$questionId")
            dao.attachSolutionSheetImage(questionId, path, System.currentTimeMillis())
        }

    suspend fun attachSolutionSheetSvgAfterSave(questionId: String, svgMarkup: String) =
        withContext(Dispatchers.IO) {
            dao.attachSolutionSheetSvg(questionId, svgMarkup, System.currentTimeMillis())
        }

    suspend fun attachDiagramAfterSave(questionId: String, diagramBitmap: Bitmap) =
        withContext(Dispatchers.IO) {
            val path = imageStore.saveBitmapPrivate(diagramBitmap, "diag_$questionId")
            dao.attachDiagramImage(questionId, path, System.currentTimeMillis())
        }

    suspend fun attachDiagramSvgAfterSave(questionId: String, svgMarkup: String) =
        withContext(Dispatchers.IO) {
            dao.attachDiagramSvg(questionId, svgMarkup, System.currentTimeMillis())
        }

    suspend fun updateStructuredSolutionAfterSave(questionId: String, solution: StructuredSolution) =
        withContext(Dispatchers.IO) {
            dao.updateStructuredJson(
                id = questionId,
                structuredJson = StructuredSolutionParser.toJsonString(solution),
                updatedAt = System.currentTimeMillis()
            )
            dao.getById(questionId)?.let { runCatching { tryCloudUpsert(it) } }
        }

    suspend fun updateMasteryAndAdvanceSchedule(
        questionId: String,
        newStatus: MasteryStatus,
        advanceSpacedRepetition: Boolean = true
    ) {
        val existing = dao.getById(questionId) ?: return
        val now = System.currentTimeMillis()
        val intervalsDays = listOf(1L, 3L, 7L, 21L, 45L)
        val nextStage = when {
            newStatus == MasteryStatus.NEED_REVISION -> 0
            advanceSpacedRepetition -> (existing.repetitionStage + 1).coerceAtMost(4)
            else -> existing.repetitionStage
        }
        val nextReview = now + TimeUnit.DAYS.toMillis(intervalsDays[nextStage])
        dao.updateMasteryAndSchedule(
            id = questionId,
            status = newStatus.name,
            stage = nextStage,
            nextReview = nextReview,
            updatedAt = now
        )
        dao.getById(questionId)?.let { tryCloudUpsert(it) }
    }

    suspend fun updateNotesAndTag(questionId: String, mistakeTag: String?, userNote: String?) {
        dao.updateNotes(
            id = questionId,
            mistakeTag = mistakeTag?.ifBlank { null },
            userNote = userNote?.ifBlank { null },
            updatedAt = System.currentTimeMillis()
        )
        dao.getById(questionId)?.let { tryCloudUpsert(it) }
    }

    suspend fun togglePracticeQuestionMastered(questionId: String, index: Int) {
        if (index !in 0..3) return
        val existing = dao.getById(questionId) ?: return
        val newMask = existing.practiceCompletedMask xor (1 shl index)
        dao.updatePracticeMask(questionId, newMask, System.currentTimeMillis())
        if (newMask == 15 && existing.masteryStatus != MasteryStatus.MASTERED.name) {
            updateMasteryAndAdvanceSchedule(questionId, MasteryStatus.MASTERED, advanceSpacedRepetition = true)
        } else {
            dao.getById(questionId)?.let { tryCloudUpsert(it) }
        }
    }

    suspend fun deleteQuestion(questionId: String) {
        val existing = dao.getById(questionId)
        dao.deleteById(questionId)
        imageStore.deleteFileIfExists(existing?.questionImagePath)
        imageStore.deleteFileIfExists(existing?.diagramImagePath)
        imageStore.deleteFileIfExists(existing?.solutionSheetImagePath)
        val settings = prefs.settingsFlow.first()
        if (settings.cloudSyncEnabled && firestoreSync.isSignedIn()) {
            firestoreSync.deleteQuestion(questionId)
        }
    }

    suspend fun syncAllWithCloud(): Result<Int> {
        val settings = prefs.settingsFlow.first()
        if (!settings.cloudSyncEnabled || !firestoreSync.isSignedIn()) {
            return Result.success(0)
        }
        val user = Firebase.auth.currentUser
        val localStats = prefs.studyStatsFlow.first()
        val remoteProfile = firestoreSync.fetchUserProfile().getOrNull()
        if (remoteProfile != null) {
            prefs.mergeRemoteStats(remoteProfile)
        }
        val mergedStats = prefs.studyStatsFlow.first()
        firestoreSync.syncUserProfile(
            displayName = user?.displayName ?: "Student",
            stats = mergedStats,
            examFocusSet = settings.examFocusSet.ifEmpty { setOf(ExamFocus.JEE_MAIN) }
        )

        var syncedCount = 0
        // Pull cloud questions missing locally
        val cloudResult = firestoreSync.fetchAllCloudQuestions()
        cloudResult.getOrNull()?.forEach { remoteEntity ->
            val local = dao.getById(remoteEntity.id)
            if (local == null) {
                dao.upsert(remoteEntity)
                syncedCount++
            }
        }
        // Push unsynced local questions
        val localAll = dao.observeAllQuestions().first()
        localAll.filter { !it.syncedToCloud }.forEach { entity ->
            if (firestoreSync.upsertQuestion(entity).isSuccess) {
                dao.markSynced(entity.id)
                syncedCount++
            }
        }
        return Result.success(syncedCount)
    }

    private suspend fun tryCloudUpsert(entity: SavedQuestionEntity) {
        val settings = prefs.settingsFlow.first()
        if (settings.cloudSyncEnabled && firestoreSync.isSignedIn()) {
            val result = firestoreSync.upsertQuestion(entity)
            if (result.isSuccess) {
                dao.markSynced(entity.id)
            }
        }
    }
}
