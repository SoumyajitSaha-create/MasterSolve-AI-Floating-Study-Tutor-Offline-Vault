package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.FlashcardItem
import com.example.data.model.WeakTopicItem
import com.example.ui.components.KaTeXMathView
import com.example.ui.theme.AcademicCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.ImportanceVeryHigh
import com.example.ui.theme.MasteryEmerald
import com.example.ui.viewmodel.MasteryViewModel
import kotlin.math.roundToInt

private val SPACED_STAGE_LABELS = listOf("Day 1", "Day 3", "Day 7", "Day 21", "Mastered")

@Composable
fun MasteryScreen(
    viewModel: MasteryViewModel,
    onOpenQuestionReview: () -> Unit
) {
    val overallPercent by viewModel.overallMasteryPercent.collectAsStateWithLifecycle()
    val subjectBreakdown by viewModel.subjectBreakdown.collectAsStateWithLifecycle()
    val weakTopics by viewModel.weakTopics.collectAsStateWithLifecycle()
    val dueForReview by viewModel.dueForReview.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()

    var subTab by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Mastery & Revision",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            TabRow(
                selectedTabIndex = subTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    text = { Text("Dashboard") },
                    modifier = Modifier.testTag("mastery_tab_dashboard")
                )
                Tab(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    text = { Text("Queue (${dueForReview.size})") },
                    modifier = Modifier.testTag("mastery_tab_queue")
                )
                Tab(
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    text = { Text("Flashcards (${flashcards.size})") },
                    modifier = Modifier.testTag("mastery_tab_flashcards")
                )
            }

            when (subTab) {
                0 -> MasteryDashboardTab(
                    overallPercent = overallPercent,
                    subjectBreakdown = subjectBreakdown,
                    weakTopics = weakTopics
                )
                1 -> SpacedRepetitionQueueTab(
                    dueItems = dueForReview,
                    onReviewNow = { entity ->
                        viewModel.openForReview(entity)
                        onOpenQuestionReview()
                    },
                    onMarkMastered = { viewModel.markReviewedMastered(it.id) },
                    onMarkNeedsRevision = { viewModel.markNeedsMoreRevision(it.id) }
                )
                else -> AutoFlashcardsTab(flashcards = flashcards)
            }
        }
    }
}

@Composable
private fun MasteryDashboardTab(
    overallPercent: Float,
    subjectBreakdown: List<com.example.ui.viewmodel.SubjectMasterySummary>,
    weakTopics: List<WeakTopicItem>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overall Mastery Ring Card
        item(key = "overall_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ElectricIndigo.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(76.dp)) {
                        CircularProgressIndicator(
                            progress = { overallPercent.coerceIn(0f, 1f) },
                            strokeWidth = 7.dp,
                            color = MasteryEmerald,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxSize()
                        )
                        Text(
                            text = "${(overallPercent * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Overall Syllabus Mastery",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "1-3-7-21 day spaced repetition advances automatically as you master Vault questions & 4-level practice drills.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Subject Breakdown
        if (subjectBreakdown.isNotEmpty()) {
            item(key = "subj_header") {
                Text(
                    text = "SUBJECT MASTERY PROGRESS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            items(subjectBreakdown, key = { it.subject }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.subject, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${item.mastered}/${item.total} mastered",
                                style = MaterialTheme.typography.labelMedium,
                                color = MasteryEmerald
                            )
                        }
                        LinearProgressIndicator(
                            progress = { item.progress.coerceIn(0f, 1f) },
                            color = AcademicCyan,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }

        // Weak Topic Radar
        item(key = "radar_header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Radar, contentDescription = null, tint = ImportanceVeryHigh, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "WEAK TOPIC RADAR",
                    style = MaterialTheme.typography.labelMedium,
                    color = ImportanceVeryHigh
                )
            }
        }

        if (weakTopics.isEmpty()) {
            item(key = "radar_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Save solved questions to activate Weak Topic Radar and highlight high-yield chapters needing revision.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(weakTopics, key = { "${it.subject}_${it.chapter}" }) { wt ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (wt.veryImportantCount > 0) ImportanceVeryHigh.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(16.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = wt.chapter.ifBlank { "Core Chapter" },
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(wt.masteryPercent * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (wt.masteryPercent < 0.5f) FocusAmber else MasteryEmerald
                            )
                        }
                        Text(
                            text = "${wt.subject} • ${wt.needsRevisionCount} to revise • ${wt.veryImportantCount} Very Important",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpacedRepetitionQueueTab(
    dueItems: List<SavedQuestionEntity>,
    onReviewNow: (SavedQuestionEntity) -> Unit,
    onMarkMastered: (SavedQuestionEntity) -> Unit,
    onMarkNeedsRevision: (SavedQuestionEntity) -> Unit
) {
    if (dueItems.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MasteryEmerald, modifier = Modifier.size(44.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("All Caught Up!", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "No spaced-repetition items due right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(dueItems, key = { it.id }) { entity ->
                val stageLabel = SPACED_STAGE_LABELS[entity.repetitionStage.coerceIn(0, SPACED_STAGE_LABELS.lastIndex)]
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${entity.subject} • ${entity.chapter}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Surface(
                                color = FocusAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = FocusAmber, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stageLabel, style = MaterialTheme.typography.labelSmall, color = FocusAmber)
                                }
                            }
                        }
                        Text(
                            text = entity.questionSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { onReviewNow(entity) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Review Solution")
                            }
                            Button(
                                onClick = { onMarkMastered(entity) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Mastered ✓")
                            }
                        }
                        OutlinedButton(
                            onClick = { onMarkNeedsRevision(entity) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Still Fuzzy — Reset to Day 1")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoFlashcardsTab(flashcards: List<FlashcardItem>) {
    if (flashcards.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = AcademicCyan, modifier = Modifier.size(42.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("Auto Flashcards Ready Soon", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Every formula & Golden Rule from your saved Vault solutions automatically becomes an active-recall flashcard here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }
        }
        return
    }

    var currentIndex by remember(flashcards.size) { mutableIntStateOf(0) }
    var flipped by remember(currentIndex) { mutableStateOf(false) }
    val card = flashcards[currentIndex.coerceIn(0, flashcards.lastIndex)]

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Card ${currentIndex + 1} of ${flashcards.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "${card.categoryLabel} • ${card.subject}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(
                    width = 1.5.dp,
                    color = if (flipped) MasteryEmerald else ElectricIndigo,
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable { flipped = !flipped }
                .testTag("flashcard_flip_surface")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Flip,
                        contentDescription = null,
                        tint = if (flipped) MasteryEmerald else AcademicCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (flipped) "ANSWER / FORMULA (Tap to flip)" else "RECALL PROMPT (Tap to reveal)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (flipped) MasteryEmerald else AcademicCyan
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (!flipped) {
                    Text(
                        text = card.frontPrompt,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    KaTeXMathView(markdownLatex = card.backAnswer, fontSizePx = 15)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    currentIndex = if (currentIndex == 0) flashcards.lastIndex else currentIndex - 1
                    flipped = false
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Previous")
            }
            Button(
                onClick = {
                    currentIndex = (currentIndex + 1) % flashcards.size
                    flipped = false
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("flashcard_next_button")
            ) {
                Text("Next Card")
            }
        }
    }
}
