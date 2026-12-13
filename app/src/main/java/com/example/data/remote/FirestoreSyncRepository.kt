package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.ai.StructuredSolutionParser
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExamFocus
import com.example.data.model.ImportanceLevel
import com.example.data.model.MasteryStatus
import com.example.data.model.StructuredSolution
import com.example.data.model.StudyStats
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class SyncedUserProfileDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val streakCount: Long = 0L,
    val lastStudyDay: String = "",
    val todaySolvedCount: Long = 0L,
    val totalSolvedCount: Long = 0L,
    val examFocusList: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedQuestionDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val topic: String = "",
    val examCategory: String = "",
    val difficulty: String = "MODERATE",
    val targetTimeMinutes: Long = 3L,
    val importanceLevel: String = "IMPORTANT",
    val importanceReasoning: String = "",
    val questionSummary: String = "",
    val finalAnswer: String = "",
    val solutionBody: String = "",
    val theorySummary: String = "",
    val formulasSummary: String = "",
    val cheatRules: List<String> = emptyList(),
    val masteryStatus: String = "NEED_REVISION",
    val repetitionStage: Long = 0L,
    val nextReviewAtMillis: Long = 0L,
    val mistakeTag: String? = null,
    val userNote: String? = null,
    val practiceCompletedMask: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google Sign-In is required before accessing Cloud Firestore.")
        }
        return uid
    }

    fun isSignedIn(): Boolean = !auth.currentUser?.uid.isNullOrBlank()

    suspend fun syncUserProfile(
        displayName: String,
        stats: StudyStats,
        examFocusSet: Set<ExamFocus>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeName = displayName.ifBlank { "Student" }.take(100)
            val focusList = examFocusSet.map { it.label }.take(8)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "streakCount" to stats.streakCount.coerceIn(0, 100000),
                    "lastStudyDay" to stats.lastStudyDay.take(32),
                    "todaySolvedCount" to stats.todaySolvedCount.coerceIn(0, 10000),
                    "totalSolvedCount" to stats.totalSolvedCount.coerceIn(0, 1000000),
                    "examFocusList" to focusList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "streakCount" to stats.streakCount.coerceIn(0, 100000),
                    "lastStudyDay" to stats.lastStudyDay.take(32),
                    "todaySolvedCount" to stats.todaySolvedCount.coerceIn(0, 10000),
                    "totalSolvedCount" to stats.totalSolvedCount.coerceIn(0, 1000000),
                    "examFocusList" to focusList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchUserProfile(): Result<StudyStats?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(null)
            val dto = snap.toObject(
                SyncedUserProfileDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val stats = dto?.let {
                StudyStats(
                    streakCount = it.streakCount.toInt(),
                    lastStudyDay = it.lastStudyDay,
                    todaySolvedCount = it.todaySolvedCount.toInt(),
                    totalSolvedCount = it.totalSolvedCount.toInt()
                )
            }
            Result.success(stats)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertQuestion(entity: SavedQuestionEntity): Result<Unit> {
        val safeId = sanitizeDocId(entity.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("questions")
                .document(safeId)
            docPath = docRef.path

            val parsed = try {
                StructuredSolutionParser.parseSolutionJson(entity.structuredJson, entity.examCategory)
            } catch (_: Exception) {
                null
            }

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mutableMapOf<String, Any?>(
                    "masteryStatus" to MasteryStatus.fromRaw(entity.masteryStatus).name,
                    "repetitionStage" to entity.repetitionStage.coerceIn(0, 4),
                    "nextReviewAtMillis" to entity.nextReviewAtMillis.coerceAtLeast(0L),
                    "mistakeTag" to entity.mistakeTag?.take(100),
                    "userNote" to entity.userNote?.take(2000),
                    "practiceCompletedMask" to entity.practiceCompletedMask.coerceIn(0, 15),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updatePayload).await()
            } else {
                val solutionBody = parsed?.stepByStepSolution?.take(55000) ?: entity.questionSummary.take(55000)
                val theorySummary = parsed?.detailedTheory?.take(28000) ?: ""
                val formulasSummary = parsed?.formulas?.joinToString("\n") { "${it.title}: ${it.formulaLatex}" }
                    ?.take(28000) ?: ""
                val cheatRules = parsed?.thingsToRemember?.take(20)?.map { it.take(500) } ?: emptyList()

                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "subject" to entity.subject.ifBlank { "General" }.take(80),
                    "chapter" to entity.chapter.ifBlank { "Core" }.take(160),
                    "topic" to entity.topic.ifBlank { "Topic" }.take(200),
                    "examCategory" to entity.examCategory.ifBlank { "JEE Main" }.take(80),
                    "difficulty" to DifficultyLevel.fromRaw(entity.difficulty).name,
                    "targetTimeMinutes" to entity.targetTimeMinutes.coerceIn(1, 180),
                    "importanceLevel" to ImportanceLevel.fromRaw(entity.importanceLevel).name,
                    "importanceReasoning" to entity.importanceReasoning.take(1500),
                    "questionSummary" to entity.questionSummary.ifBlank { "Saved question" }.take(3000),
                    "finalAnswer" to entity.finalAnswer.take(2000),
                    "solutionBody" to solutionBody,
                    "theorySummary" to theorySummary,
                    "formulasSummary" to formulasSummary,
                    "cheatRules" to cheatRules,
                    "masteryStatus" to MasteryStatus.fromRaw(entity.masteryStatus).name,
                    "repetitionStage" to entity.repetitionStage.coerceIn(0, 4),
                    "nextReviewAtMillis" to entity.nextReviewAtMillis.coerceAtLeast(0L),
                    "mistakeTag" to entity.mistakeTag?.take(100),
                    "userNote" to entity.userNote?.take(2000),
                    "practiceCompletedMask" to entity.practiceCompletedMask.coerceIn(0, 15),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllCloudQuestions(): Result<List<SavedQuestionEntity>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions"
        return try {
            val uid = requireUserId()
            path = "users/$uid/questions"
            val snap = db.collection("users").document(uid).collection("questions").get().await()
            val dtos = snap.toObjects(
                SyncedQuestionDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val entities = dtos.map { dto ->
                val reconstructed = StructuredSolution(
                    subject = dto.subject,
                    chapter = dto.chapter,
                    topic = dto.topic,
                    examCategory = dto.examCategory,
                    difficulty = DifficultyLevel.fromRaw(dto.difficulty),
                    targetTimeMinutes = dto.targetTimeMinutes.toInt().coerceIn(1, 180),
                    importanceLevel = ImportanceLevel.fromRaw(dto.importanceLevel),
                    importanceReasoning = dto.importanceReasoning,
                    questionSummary = dto.questionSummary,
                    givenDataAndUnits = "",
                    stepByStepSolution = dto.solutionBody,
                    finalAnswer = dto.finalAnswer,
                    detailedTheory = dto.theorySummary,
                    conceptAndEdgeCases = "",
                    numberOneMisconception = "",
                    formulas = emptyList(),
                    shortcutTricks = dto.formulasSummary,
                    importantGraphsNotes = "",
                    requiresVisualDiagram = false,
                    diagramPrompt = "",
                    thingsToRemember = dto.cheatRules
                )
                val now = System.currentTimeMillis()
                SavedQuestionEntity(
                    id = dto.id,
                    subject = dto.subject,
                    chapter = dto.chapter,
                    topic = dto.topic,
                    examCategory = dto.examCategory,
                    difficulty = DifficultyLevel.fromRaw(dto.difficulty).name,
                    targetTimeMinutes = dto.targetTimeMinutes.toInt().coerceIn(1, 180),
                    importanceLevel = ImportanceLevel.fromRaw(dto.importanceLevel).name,
                    importanceReasoning = dto.importanceReasoning,
                    questionSummary = dto.questionSummary,
                    finalAnswer = dto.finalAnswer,
                    structuredJson = StructuredSolutionParser.toJsonString(reconstructed),
                    questionImagePath = null,
                    diagramImagePath = null,
                    solutionSheetImagePath = null,
                    masteryStatus = MasteryStatus.fromRaw(dto.masteryStatus).name,
                    repetitionStage = dto.repetitionStage.toInt().coerceIn(0, 4),
                    nextReviewAtMillis = dto.nextReviewAtMillis,
                    mistakeTag = dto.mistakeTag,
                    userNote = dto.userNote,
                    practiceCompletedMask = dto.practiceCompletedMask.toInt().coerceIn(0, 15),
                    createdAtMillis = dto.createdAt?.toDate()?.time ?: now,
                    updatedAtMillis = dto.updatedAt?.toDate()?.time ?: now,
                    syncedToCloud = true
                )
            }
            Result.success(entities)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(questionId: String): Result<Unit> {
        val safeId = sanitizeDocId(questionId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("questions").document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "q_${System.currentTimeMillis()}" }
    }
}
