package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ImportanceLevel
import com.example.data.model.ReasoningModelOption
import com.example.data.model.StructuredSolution
import com.example.overlay.ActiveSolveState
import com.example.overlay.SolvePhase
import com.example.ui.theme.ImportanceHigh
import com.example.ui.theme.ImportanceLow
import com.example.ui.theme.ImportanceNegligible
import com.example.ui.theme.ImportanceVeryHigh
import com.example.ui.theme.MasteryEmerald
import com.example.util.TtsReadScope
import com.example.util.TtsUiState

private val MISTAKE_TAGS = listOf(
    "Concept gap",
    "Forgot formula",
    "Silly calculation error",
    "Unit conversion trap",
    "Sign / direction error",
    "Misread question"
)

private val QUICK_FOLLOW_UP_CHIPS = listOf(
    "Explain Step 2 simpler",
    "Why did we use this formula?",
    "Test me with a quick check"
)

/**
 * Full Zero-to-Mastery Solution Explorer shared cleanly between the Floating Overlay Window
 * and the Main App In-App Solver / Vault Detail viewer.
 */
@Composable
fun SolutionExplorer(
    state: ActiveSolveState,
    ttsState: TtsUiState,
    onRetryWithModel: (ReasoningModelOption) -> Unit,
    onGenerateDiagram: () -> Unit,
    onGenerateSolutionSheet: () -> Unit,
    onDownloadBitmap: (Bitmap, String) -> Unit,
    onLoadPyqsAndPractice: () -> Unit,
    onTogglePracticeMastered: (Int) -> Unit,
    onSaveToVault: (mistakeTag: String?, userNote: String?) -> Unit,
    onSendFollowUp: (String) -> Unit,
    onTtsTogglePlayPause: (StructuredSolution, Int) -> Unit,
    onTtsStop: () -> Unit,
    onTtsSkip: () -> Unit,
    onTtsCycleSpeed: () -> Unit,
    onTtsChangeScope: (TtsReadScope) -> Unit,
    onTtsChangeLanguage: (String) -> Unit,
    onClearBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showTtsBar by remember { mutableStateOf(false) }
    var showMiniTools by remember { mutableStateOf(false) }
    var showInlineSavePanel by remember { mutableStateOf(false) }
    var selectedMistakeTag by remember(state.savedQuestionId, state.savedMistakeTag) {
        mutableStateOf(state.savedMistakeTag)
    }
    var noteDraft by remember(state.savedQuestionId, state.savedUserNote) {
        mutableStateOf(state.savedUserNote.orEmpty())
    }
    var followUpDraft by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        // Transient status banner (Saved to Vault ✓ / Gallery / visible inline error)
        AnimatedVisibility(visible = !state.statusBannerMessage.isNullOrBlank()) {
            val isErr = state.statusBannerIsError
            val bgColor = if (isErr) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
            } else {
                MasteryEmerald.copy(alpha = 0.16f)
            }
            val fgColor = if (isErr) MaterialTheme.colorScheme.error else MasteryEmerald
            Surface(
                color = bgColor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .border(1.dp, fgColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { onClearBanner() }
                    .testTag("solution_status_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.statusBannerMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = fgColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss banner",
                        tint = fgColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        when (val phase = state.solvePhase) {
            is SolvePhase.Idle -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Crop a question on screen, pick from gallery, or type a doubt to begin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }

            is SolvePhase.Analyzing -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    state.questionBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Cropped question",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 150.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.secondary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = phase.stageMessage,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Deep zero-to-mastery derivations may take 15–90s depending on thinking depth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is SolvePhase.Error -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Could Not Complete Solve",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = phase.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Quick fallback options:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onRetryWithModel(ReasoningModelOption.GEMINI_3_8_FLASH) },
                                    modifier = Modifier.testTag("fallback_flash_38_button")
                                ) {
                                    Text("Switch to Flash 3.8")
                                }
                                OutlinedButton(
                                    onClick = { onRetryWithModel(ReasoningModelOption.GEMINI_3_5_FLASH_LITE) },
                                    modifier = Modifier.testTag("fallback_flash_lite_button")
                                ) {
                                    Text("Flash-Lite 3.5")
                                }
                            }
                        }
                    }
                }
            }

            is SolvePhase.Ready -> {
                val solution = phase.solution

                // Pinned Quick Action Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = {
                            selectedTab = 2
                            onGenerateSolutionSheet()
                        },
                        label = { Text("Solution Sheet") },
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("action_generate_sheet_chip")
                    )
                    AssistChip(
                        onClick = {
                            if (state.savedQuestionId == null) {
                                // Immediately persist to Room on Dispatchers.IO without opening any Activity Dialog
                                onSaveToVault(selectedMistakeTag, noteDraft.trim().ifBlank { null })
                                showInlineSavePanel = true
                            } else {
                                showInlineSavePanel = !showInlineSavePanel
                            }
                        },
                        enabled = !state.isSavingToVault,
                        label = {
                            Text(
                                when {
                                    state.isSavingToVault -> "Saving..."
                                    state.savedQuestionId != null -> "Saved ✓"
                                    else -> "Save Question"
                                }
                            )
                        },
                        leadingIcon = {
                            if (state.isSavingToVault) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.savedQuestionId != null) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (state.savedQuestionId != null) MasteryEmerald else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag("action_save_question_chip")
                    )
                    FilterChip(
                        selected = showTtsBar || ttsState.isPlaying,
                        onClick = { showTtsBar = !showTtsBar },
                        label = { Text(if (ttsState.isPlaying) "Speaking..." else "Audio Tutor") },
                        leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("action_toggle_tts_chip")
                    )
                    FilterChip(
                        selected = showMiniTools,
                        onClick = { showMiniTools = !showMiniTools },
                        label = { Text("Calc & Constants") },
                        leadingIcon = { Icon(Icons.Filled.Calculate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("action_toggle_minitools_chip")
                    )
                }

                // Inline Overlay Panel for optional Mistake Tag & Personal Revision Note (Service-safe, zero Dialogs)
                AnimatedVisibility(visible = showInlineSavePanel) {
                    InlineSaveNotesPanel(
                        isSaved = state.savedQuestionId != null,
                        isSaving = state.isSavingToVault,
                        selectedTag = selectedMistakeTag,
                        note = noteDraft,
                        onSelectTag = { tag ->
                            selectedMistakeTag = if (selectedMistakeTag == tag) null else tag
                        },
                        onNoteChange = { noteDraft = it },
                        onSaveTagAndNote = {
                            onSaveToVault(selectedMistakeTag, noteDraft.trim().ifBlank { null })
                            showInlineSavePanel = false
                        },
                        onClose = { showInlineSavePanel = false },
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                // Expandable Mini Audio Tutor Bar
                AnimatedVisibility(visible = showTtsBar) {
                    AudioTutorBar(
                        ttsState = ttsState,
                        onPlayPause = { onTtsTogglePlayPause(solution, selectedTab) },
                        onStop = onTtsStop,
                        onSkip = onTtsSkip,
                        onCycleSpeed = onTtsCycleSpeed,
                        onScopeChange = onTtsChangeScope,
                        onLanguageChange = onTtsChangeLanguage,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                // Expandable Scientific Calculator + Constants Drawer
                AnimatedVisibility(visible = showMiniTools) {
                    MiniToolsDrawerPanel(
                        onClose = { showMiniTools = false },
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                // Scrollable Main Content + Tabs
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cropped Question Thumbnail if present
                    state.questionBitmap?.let { bmp ->
                        item(key = "q_thumb") {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Cropped question preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 150.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            )
                        }
                    }

                    // Original typed / voice question text if captured
                    if (state.questionTextInput.isNotBlank() &&
                        !state.questionTextInput.equals(solution.questionSummary, ignoreCase = true)
                    ) {
                        item(key = "q_original_text") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "ORIGINAL QUESTION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = state.questionTextInput,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Smart Header Card
                    item(key = "smart_header") {
                        SmartHeaderCard(solution = solution)
                    }

                    // 4 Structured Tabs
                    item(key = "tabs_bar") {
                        val tabs = listOf("Solution", "Concept & Theory", "Visuals", "PYQs & Practice")
                        ScrollableTabRow(
                            selectedTabIndex = selectedTab,
                            edgePadding = 0.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = {
                                        selectedTab = idx
                                        if (idx == 3 && state.pyqPhase is com.example.overlay.PyqPhase.Idle) {
                                            onLoadPyqsAndPractice()
                                        }
                                    },
                                    text = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("solution_tab_$idx")
                                )
                            }
                        }
                    }

                    // Active Tab Body
                    item(key = "tab_body_$selectedTab") {
                        when (selectedTab) {
                            0 -> SolutionTabContent(solution = solution)
                            1 -> ConceptTheoryTabContent(solution = solution)
                            2 -> VisualsTabContent(
                                solution = solution,
                                diagramState = state.diagramState,
                                solutionSheetState = state.solutionSheetState,
                                onGenerateDiagram = onGenerateDiagram,
                                onGenerateSheet = onGenerateSolutionSheet,
                                onDownloadBitmap = onDownloadBitmap
                            )
                            else -> PyqsAndPracticeTabContent(
                                pyqPhase = state.pyqPhase,
                                onFetchPyqs = onLoadPyqsAndPractice,
                                onTogglePracticeMastered = onTogglePracticeMastered
                            )
                        }
                    }

                    // Follow-Up Conversation Messages
                    if (state.followUpMessages.isNotEmpty()) {
                        item(key = "followup_header") {
                            Text(
                                text = "FOLLOW-UP DOUBT THREAD",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        items(state.followUpMessages, key = { it.id }) { msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (msg.isUser) "You" else "MasterSolve Tutor",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (msg.isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (msg.isUser) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        KaTeXMathView(markdownLatex = msg.text, fontSizePx = 13)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pinned Bottom Interactive Follow-Up Doubt Bar
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(QUICK_FOLLOW_UP_CHIPS) { chipText ->
                            AssistChip(
                                onClick = { onSendFollowUp(chipText) },
                                label = { Text(chipText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                enabled = !state.isFollowUpSending
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = followUpDraft,
                            onValueChange = { followUpDraft = it },
                            placeholder = { Text("Ask any follow-up doubt...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("followup_doubt_input")
                        )
                        IconButton(
                            onClick = {
                                if (followUpDraft.isNotBlank()) {
                                    onSendFollowUp(followUpDraft)
                                    followUpDraft = ""
                                }
                            },
                            enabled = !state.isFollowUpSending && followUpDraft.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("followup_send_button")
                        ) {
                            if (state.isFollowUpSending) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send doubt",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartHeaderCard(solution: StructuredSolution) {
    val badgeColor = when (solution.importanceLevel) {
        ImportanceLevel.VERY_IMPORTANT -> ImportanceVeryHigh
        ImportanceLevel.IMPORTANT -> ImportanceHigh
        ImportanceLevel.NOT_IMPORTANT -> ImportanceLow
        ImportanceLevel.NEGLIGIBLE -> ImportanceNegligible
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(1.dp, badgeColor, RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = "${solution.importanceLevel.emoji} ${solution.importanceLevel.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${solution.difficulty.label} • ~${solution.targetTimeMinutes} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (solution.importanceReasoning.isNotBlank()) {
                Text(
                    text = solution.importanceReasoning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(solution.examCategory, solution.subject, solution.chapter, solution.topic)
                    .filter { it.isNotBlank() }
                    .forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
            }
        }
    }
}

@Composable
private fun AudioTutorBar(
    ttsState: TtsUiState,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onSkip: () -> Unit,
    onCycleSpeed: () -> Unit,
    onScopeChange: (TtsReadScope) -> Unit,
    onLanguageChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlayPause, modifier = Modifier.testTag("tts_play_pause_button")) {
                        Icon(
                            imageVector = if (ttsState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (ttsState.isPlaying) "Pause Audio Tutor" else "Play Audio Tutor",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onSkip, modifier = Modifier.testTag("tts_skip_button")) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next section")
                    }
                    IconButton(onClick = onStop, modifier = Modifier.testTag("tts_stop_button")) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop audio")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onCycleSpeed,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("tts_speed_button")
                    ) {
                        Text(
                            text = "${ttsState.speed}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    val nextLang = ttsState.availableLanguages.let { langs ->
                        val idx = langs.indexOfFirst { it.first == ttsState.languageTag }
                        langs.getOrNull((idx + 1) % langs.size.coerceAtLeast(1))?.first ?: "en-IN"
                    }
                    Surface(
                        onClick = { onLanguageChange(nextLang) },
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = ttsState.languageTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            if (ttsState.currentSectionTitle.isNotBlank()) {
                Text(
                    text = "Reading (${ttsState.currentSectionIndex + 1}/${ttsState.totalSections.coerceAtLeast(1)}): ${ttsState.currentSectionTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TtsReadScope.entries.forEach { scope ->
                    FilterChip(
                        selected = ttsState.readScope == scope,
                        onClick = { onScopeChange(scope) },
                        label = { Text(scope.label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineSaveNotesPanel(
    isSaved: Boolean,
    isSaving: Boolean,
    selectedTag: String?,
    note: String,
    onSelectTag: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onSaveTagAndNote: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSaved) MasteryEmerald.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                RoundedCornerShape(16.dp)
            )
            .testTag("inline_save_vault_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isSaved) "Saved to Vault ✓ • Optional Tag & Note" else "Saving to Offline Vault...",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSaved) MasteryEmerald else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close note panel",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MISTAKE_TAGS) { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { onSelectTag(tag) },
                        label = { Text(tag) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = onNoteChange,
                label = { Text("Personal Revision Note (optional)") },
                placeholder = { Text("e.g., Remember sign convention for convex lens") },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_vault_note_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onClose) {
                    Text("Done")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Button(
                    onClick = onSaveTagAndNote,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_save_vault_button")
                ) {
                    Text(if (isSaved) "Save Tag & Note" else "Save Offline")
                }
            }
        }
    }
}
