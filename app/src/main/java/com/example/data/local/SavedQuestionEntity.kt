package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_questions")
data class SavedQuestionEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String,
    val topic: String,
    val examCategory: String,
    val difficulty: String,
    val targetTimeMinutes: Int,
    val importanceLevel: String,
    val importanceReasoning: String,
    val questionSummary: String,
    val finalAnswer: String,
    val structuredJson: String,
    val questionImagePath: String?,
    val diagramImagePath: String?,
    val solutionSheetImagePath: String?,
    val masteryStatus: String,
    val repetitionStage: Int,
    val nextReviewAtMillis: Long,
    val mistakeTag: String?,
    val userNote: String?,
    val practiceCompletedMask: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncedToCloud: Boolean = false,
    val originalQuestionText: String = "",
    val diagramSvgMarkup: String? = null,
    val solutionSheetSvgMarkup: String? = null
)
