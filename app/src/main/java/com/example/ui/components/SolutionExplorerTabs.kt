package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.data.model.FormulaEntry
import com.example.data.model.PracticeQuestion
import com.example.data.model.PyqMatch
import com.example.data.model.StructuredSolution
import com.example.overlay.AsyncImageState
import com.example.overlay.PyqPhase
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.MasteryEmerald

@Composable
internal fun SolutionTabContent(solution: StructuredSolution) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PedagogicalCard(title = "What the Question Asks") {
            KaTeXMathView(markdownLatex = solution.questionSummary)
        }
        if (solution.givenDataAndUnits.isNotBlank()) {
            PedagogicalCard(title = "Given Data & SI Conversions") {
                KaTeXMathView(markdownLatex = solution.givenDataAndUnits)
            }
        }
        PedagogicalCard(title = "Zero-Skipped-Steps Derivation") {
            KaTeXMathView(markdownLatex = solution.stepByStepSolution)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "FINAL ANSWER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                KaTeXMathView(markdownLatex = solution.finalAnswer, fontSizePx = 15)
            }
        }
    }
}

@Composable
internal fun ConceptTheoryTabContent(solution: StructuredSolution) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PedagogicalCard(title = "First-Principles Theory & Intuition") {
            KaTeXMathView(markdownLatex = solution.detailedTheory)
        }
        if (solution.conceptAndEdgeCases.isNotBlank()) {
            PedagogicalCard(title = "Deep Concept & Boundary Conditions") {
                KaTeXMathView(markdownLatex = solution.conceptAndEdgeCases)
            }
        }
        if (solution.numberOneMisconception.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "#1 Student Misconception & Trap",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KaTeXMathView(markdownLatex = solution.numberOneMisconception)
                }
            }
        }
        if (solution.formulas.isNotEmpty()) {
            PedagogicalCard(title = "Formulas, SI Units & Derivations") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    solution.formulas.forEach { formula ->
                        FormulaDerivationItem(formula)
                    }
                }
            }
        }
        if (solution.shortcutTricks.isNotBlank()) {
            PedagogicalCard(title = "Shortcut Tricks & Exam Hacks") {
                KaTeXMathView(markdownLatex = solution.shortcutTricks)
            }
        }
        if (solution.thingsToRemember.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, FocusAmber.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = FocusAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "High-Yield Cheat Box (Golden Rules)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    solution.thingsToRemember.forEach { rule ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "• ",
                                color = FocusAmber,
                                fontWeight = FontWeight.Bold
                            )
                            KaTeXMathView(markdownLatex = rule, fontSizePx = 13)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormulaDerivationItem(formula: FormulaEntry) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = formula.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            KaTeXMathView(markdownLatex = formula.formulaLatex)
            if (formula.variablesAndUnits.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                KaTeXMathView(markdownLatex = formula.variablesAndUnits, fontSizePx = 12)
            }
            if (formula.fullDerivation.isNotBlank()) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(if (expanded) "Hide Derivation" else "Show Step-by-Step Derivation")
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        KaTeXMathView(markdownLatex = formula.fullDerivation, fontSizePx = 13)
                    }
                }
            }
        }
    }
}

@Composable
internal fun VisualsTabContent(
    solution: StructuredSolution,
    diagramState: AsyncImageState,
    solutionSheetState: AsyncImageState,
    onGenerateDiagram: () -> Unit,
    onGenerateSheet: () -> Unit,
    onDownloadBitmap: (Bitmap, String) -> Unit
) {
    var zoomedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (solution.importantGraphsNotes.isNotBlank()) {
            PedagogicalCard(title = "Key Graphs, Slopes & Qualitative Visuals") {
                KaTeXMathView(markdownLatex = solution.importantGraphsNotes)
            }
        }

        // Auto-Generated Conceptual Diagram Card
        GeneratedVisualCard(
            title = "Labeled Conceptual Diagram (Nano Banana)",
            subtitle = "Auto-generated FBD, circuit, orbital, or ray diagram",
            state = diagramState,
            actionLabel = "Generate Conceptual Diagram",
            testTagPrefix = "diagram",
            onGenerate = onGenerateDiagram,
            onZoom = { zoomedBitmap = it },
            onDownload = { onDownloadBitmap(it, "MasterSolve_Diagram") }
        )

        // Visual Solution Infographic Sheet Card
        GeneratedVisualCard(
            title = "Visual Solution Sheet Infographic",
            subtitle = "High-contrast textbook-grade revision board ready for Gallery",
            state = solutionSheetState,
            actionLabel = "Generate Image of Solution",
            testTagPrefix = "solution_sheet",
            onGenerate = onGenerateSheet,
            onZoom = { zoomedBitmap = it },
            onDownload = { onDownloadBitmap(it, "MasterSolve_SolutionSheet") }
        )
        // Inline expanded image preview (Service-safe, zero Activity Dialogs)
        AnimatedVisibility(visible = zoomedBitmap != null) {
            zoomedBitmap?.let { bmp ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Expanded Visual Preview",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Zoomed visual diagram",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 520.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton(onClick = { onDownloadBitmap(bmp, "MasterSolve_Visual") }) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save to Gallery")
                            }
                            TextButton(onClick = { zoomedBitmap = null }) {
                                Text("Collapse Preview")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedVisualCard(
    title: String,
    subtitle: String,
    state: AsyncImageState,
    actionLabel: String,
    testTagPrefix: String,
    onGenerate: () -> Unit,
    onZoom: (Bitmap) -> Unit,
    onDownload: (Bitmap) -> Unit
) {
    PedagogicalCard(title = title) {
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        when (state) {
            is AsyncImageState.Idle -> {
                FilledTonalButton(
                    onClick = onGenerate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_generate_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(actionLabel)
                }
            }
            is AsyncImageState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = "Synthesizing diagram (Nano Banana with Spark SVG fallback)...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            is AsyncImageState.SvgFallback -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Spark Free-Tier Vector Diagram (SVG)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("${testTagPrefix}_svg_fallback_view")
                    ) {
                        Box(modifier = Modifier.padding(8.dp)) {
                            KaTeXMathView(
                                markdownLatex = state.caption,
                                inlineSvg = state.svgMarkup,
                                fontSizePx = 13
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onGenerate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_regenerate_svg_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Regenerate Diagram")
                    }
                }
            }
            is AsyncImageState.Error -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = onGenerate) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry Generation")
                    }
                }
            }
            is AsyncImageState.Ready -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onZoom(state.bitmap) }
                    ) {
                        Image(
                            bitmap = state.bitmap.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ZoomIn,
                                    contentDescription = "Zoom image",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tap to Zoom", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onDownload(state.bitmap) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_download_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download to Gallery")
                        }
                        OutlinedButton(onClick = onGenerate) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PyqsAndPracticeTabContent(
    pyqPhase: PyqPhase,
    onFetchPyqs: () -> Unit,
    onTogglePracticeMastered: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (pyqPhase) {
            is PyqPhase.Idle -> {
                PedagogicalCard(title = "Verified PYQ Finder & 4-Level Practice") {
                    Text(
                        text = "Search Google-grounded JEE Main, JEE Advanced, NEET & Engineering Previous Year Questions matching this concept, plus 4 progressive practice drills.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onFetchPyqs,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fetch_pyqs_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Find PYQs & Generate 4-Tier Practice")
                    }
                }
            }
            is PyqPhase.Loading -> {
                PedagogicalCard(title = "Searching Verified PYQs...") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = "Grounding past exam papers & crafting Warm-Up to Boss-Level drills...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is PyqPhase.Error -> {
                PedagogicalCard(title = "PYQ Lookup Interrupted") {
                    Text(
                        text = pyqPhase.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onFetchPyqs) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry PYQ Search")
                    }
                }
            }
            is PyqPhase.Ready -> {
                if (pyqPhase.pyqs.isNotEmpty()) {
                    Text(
                        text = "PREVIOUS YEAR QUESTION MATCHES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    pyqPhase.pyqs.forEach { pyq ->
                        PyqMatchCard(pyq)
                    }
                }
                if (pyqPhase.practice.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "4-LEVEL PROGRESSIVE PRACTICE DRILLS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    pyqPhase.practice.forEachIndexed { idx, pq ->
                        PracticeQuestionCard(
                            index = idx,
                            question = pq,
                            onToggleMastered = { onTogglePracticeMastered(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PyqMatchCard(pyq: PyqMatch) {
    var showSolution by remember { mutableStateOf(false) }
    PedagogicalCard(title = "${pyq.examName} (${pyq.year})") {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = pyq.matchType,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        KaTeXMathView(markdownLatex = pyq.questionText)
        TextButton(
            onClick = { showSolution = !showSolution },
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(if (showSolution) "Hide PYQ Solution" else "Reveal PYQ Solution")
        }
        AnimatedVisibility(visible = showSolution) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(8.dp))
                KaTeXMathView(markdownLatex = pyq.solutionText, fontSizePx = 13)
            }
        }
    }
}

@Composable
private fun PracticeQuestionCard(
    index: Int,
    question: PracticeQuestion,
    onToggleMastered: () -> Unit
) {
    var showHint by remember { mutableStateOf(false) }
    var showSol by remember { mutableStateOf(false) }
    val borderColor = if (question.mastered) MasteryEmerald else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "L${index + 1} • ${question.tier}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { onToggleMastered() }
                        .testTag("practice_mastered_checkbox_$index")
                ) {
                    Checkbox(
                        checked = question.mastered,
                        onCheckedChange = { onToggleMastered() }
                    )
                    Text(
                        text = if (question.mastered) "Mastered ✓" else "Mark Mastered",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (question.mastered) MasteryEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            KaTeXMathView(markdownLatex = question.questionText)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showHint = !showHint }) {
                    Text(if (showHint) "Hide Hint" else "Hint")
                }
                FilledTonalButton(onClick = { showSol = !showSol }) {
                    Text(if (showSol) "Hide Solution" else "Full Solution")
                }
            }
            AnimatedVisibility(visible = showHint) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Hint", style = MaterialTheme.typography.labelMedium, color = FocusAmber)
                        Spacer(modifier = Modifier.height(4.dp))
                        KaTeXMathView(markdownLatex = question.hint, fontSizePx = 13)
                    }
                }
            }
            AnimatedVisibility(visible = showSol) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MasteryEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Complete Solution", style = MaterialTheme.typography.labelMedium, color = MasteryEmerald)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        KaTeXMathView(markdownLatex = question.fullSolution, fontSizePx = 13)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PedagogicalCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}
