package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedQuestionDao {
    @Query("SELECT * FROM saved_questions ORDER BY createdAtMillis DESC")
    fun observeAllQuestions(): Flow<List<SavedQuestionEntity>>

    @Query("SELECT * FROM saved_questions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedQuestionEntity?

    @Query("SELECT * FROM saved_questions WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SavedQuestionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedQuestionEntity)

    @Query(
        "UPDATE saved_questions SET solutionSheetImagePath = :path, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun attachSolutionSheetImage(id: String, path: String, updatedAt: Long)

    @Query(
        "UPDATE saved_questions SET solutionSheetSvgMarkup = :svgMarkup, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun attachSolutionSheetSvg(id: String, svgMarkup: String, updatedAt: Long)

    @Query(
        "UPDATE saved_questions SET diagramImagePath = :path, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun attachDiagramImage(id: String, path: String, updatedAt: Long)

    @Query(
        "UPDATE saved_questions SET diagramSvgMarkup = :svgMarkup, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun attachDiagramSvg(id: String, svgMarkup: String, updatedAt: Long)

    @Query(
        "UPDATE saved_questions SET structuredJson = :structuredJson, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun updateStructuredJson(id: String, structuredJson: String, updatedAt: Long)

    @Query(
        "UPDATE saved_questions SET masteryStatus = :status, repetitionStage = :stage, nextReviewAtMillis = :nextReview, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun updateMasteryAndSchedule(
        id: String,
        status: String,
        stage: Int,
        nextReview: Long,
        updatedAt: Long
    )

    @Query(
        "UPDATE saved_questions SET mistakeTag = :mistakeTag, userNote = :userNote, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun updateNotes(id: String, mistakeTag: String?, userNote: String?, updatedAt: Long)

    @Query(
        "UPDATE saved_questions SET practiceCompletedMask = :mask, updatedAtMillis = :updatedAt WHERE id = :id"
    )
    suspend fun updatePracticeMask(id: String, mask: Int, updatedAt: Long)

    @Query("UPDATE saved_questions SET syncedToCloud = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM saved_questions WHERE id = :id")
    suspend fun deleteById(id: String)
}
