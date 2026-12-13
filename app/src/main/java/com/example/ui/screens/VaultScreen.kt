package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.ImportanceLevel
import com.example.data.model.MasteryStatus
import com.example.ui.theme.AcademicCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.ImportanceHigh
import com.example.ui.theme.ImportanceLow
import com.example.ui.theme.ImportanceNegligible
import com.example.ui.theme.ImportanceVeryHigh
import com.example.ui.theme.MasteryEmerald
import com.example.ui.viewmodel.VaultFolder
import com.example.ui.viewmodel.VaultViewModel
import com.example.util.PdfExportResult

@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    onOpenQuestionDetail: () -> Unit
) {
    val context = LocalContext.current
    val filter by viewModel.filterState.collectAsStateWithLifecycle()
    val subjects by viewModel.availableSubjects.collectAsStateWithLifecycle()
    val chapters by viewModel.availableChapters.collectAsStateWithLifecycle()
    val topics by viewModel.availableTopics.collectAsStateWithLifecycle()
    val questions by viewModel.filteredQuestions.collectAsStateWithLifecycle()
    val folders by viewModel.vaultFolders.collectAsStateWithLifecycle()
    val openedFolder by viewModel.activeOpenedFolder.collectAsStateWithLifecycle()

    var editingNoteFor by remember { mutableStateOf<SavedQuestionEntity?>(null) }

    BackHandler(enabled = openedFolder != null) {
        viewModel.closeFolder()
    }

    val currentViewQuestions = openedFolder?.questions ?: questions

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Header + Global / Contextual Export A4 PDF Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (openedFolder != null) {
                        IconButton(
                            onClick = { viewModel.closeFolder() },
                            modifier = Modifier.testTag("vault_folder_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Vault folders"
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = openedFolder?.chapter ?: "Question Vault",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (openedFolder != null) {
                                "${openedFolder!!.topic} • ${openedFolder!!.questions.size} saved offline"
                            } else {
                                "${folders.size} folders • ${questions.size} offline solutions"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { viewModel.exportSelectedOrFilteredToPdf() },
                    enabled = currentViewQuestions.isNotEmpty() && !filter.isExportingPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("vault_export_pdf_button")
                ) {
                    if (filter.isExportingPdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (filter.selectedIdsForPdf.isNotEmpty()) {
                            "A4 PDF (${filter.selectedIdsForPdf.size})"
                        } else "A4 PDF"
                    )
                }
            }

            // Transient Status Banner
            AnimatedVisibility(visible = !filter.statusMessage.isNullOrBlank()) {
                val isError = filter.statusMessage?.startsWith("PDF export failed") == true
                val tint = if (isError) MaterialTheme.colorScheme.error else MasteryEmerald
                Surface(
                    color = tint.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.clearStatusMessage() }
                ) {
                    Text(
                        text = filter.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = tint,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Search Input (filters across both folders and questions)
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = { viewModel.updateSearch(it) },
                placeholder = { Text("Search chapter, topic, mistake tag, or note...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearch("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_search_input")
            )

            // Subject Filter Chips (shown in Folders view)
            AnimatedVisibility(visible = openedFolder == null && subjects.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects) { subj ->
                        FilterChip(
                            selected = filter.selectedSubject == subj,
                            onClick = { viewModel.selectSubject(subj) },
                            label = { Text(subj) }
                        )
                    }
                }
            }

            // Cascading Chapter Filter Chips
            AnimatedVisibility(visible = openedFolder == null && chapters.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("vault_chapter_filters")
                ) {
                    items(chapters) { chap ->
                        FilterChip(
                            selected = filter.selectedChapter == chap,
                            onClick = { viewModel.selectChapter(chap) },
                            label = { Text(if (chap == "All") "All Chapters" else chap) }
                        )
                    }
                }
            }

            // Cascading Topic Filter Chips
            AnimatedVisibility(visible = openedFolder == null && topics.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("vault_topic_filters")
                ) {
                    items(topics) { topic ->
                        FilterChip(
                            selected = filter.selectedTopic == topic,
                            onClick = { viewModel.selectTopic(topic) },
                            label = { Text(if (topic == "All") "All Topics" else topic) }
                        )
                    }
                }
            }

            // Importance & Mastery Filter Row (works across both Folders and Opened Folder)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(ImportanceLevel.VERY_IMPORTANT, ImportanceLevel.IMPORTANT)) { imp ->
                    FilterChip(
                        selected = filter.selectedImportance == imp,
                        onClick = { viewModel.selectImportance(imp) },
                        label = { Text("${imp.emoji} ${imp.label}") }
                    )
                }
                items(MasteryStatus.entries) { status ->
                    FilterChip(
                        selected = filter.selectedMastery == status,
                        onClick = { viewModel.selectMastery(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            // Main Body: Either Folder Detail View OR Responsive Chapter & Topic Folder Grid/List
            val currentFolder = openedFolder
            if (currentFolder != null) {
                // Folder Action Strip with Single-Folder Export A4 PDF Button
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ElectricIndigo.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = AcademicCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "${currentFolder.subject} • ${currentFolder.chapter}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentFolder.topic,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { viewModel.exportFolderToPdf(currentFolder) },
                            enabled = !filter.isExportingPdf,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("folder_detail_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export A4 PDF")
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(currentFolder.questions, key = { it.id }) { entity ->
                        VaultQuestionCard(
                            entity = entity,
                            isSelectedForPdf = entity.id in filter.selectedIdsForPdf,
                            onTogglePdfSelect = { viewModel.toggleSelectForPdf(entity.id) },
                            onOpen = {
                                viewModel.openQuestionInSession(entity)
                                onOpenQuestionDetail()
                            },
                            onToggleMastered = {
                                val next = if (entity.masteryStatus == MasteryStatus.MASTERED.name) {
                                    MasteryStatus.NEED_REVISION
                                } else MasteryStatus.MASTERED
                                viewModel.updateMastery(entity.id, next)
                            },
                            onEditNotes = { editingNoteFor = entity },
                            onDelete = { viewModel.deleteQuestion(entity.id) }
                        )
                    }
                }
            } else if (folders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (filter.searchQuery.isNotBlank() ||
                                filter.selectedImportance != null ||
                                filter.selectedMastery != null
                            ) "No Matching Folders Found" else "Your Offline Vault is Empty",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap Save Question after any solve to organize questions into Chapter & Topic folders with offline KaTeX, diagrams, PYQs, and A4 PDF cheat sheets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val columns = if (maxWidth >= 600.dp) 2 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("vault_folders_grid")
                    ) {
                        items(folders, key = { it.folderKey }) { folder ->
                            VaultFolderCard(
                                folder = folder,
                                isExportingPdf = filter.isExportingPdf,
                                onOpenFolder = { viewModel.openFolder(folder.folderKey) },
                                onExportFolderPdf = { viewModel.exportFolderToPdf(folder) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom PDF Export Confirmation Snackbar with one-tap Open / Share PDF actions
        AnimatedVisibility(
            visible = filter.lastExportedPdf != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
        ) {
            filter.lastExportedPdf?.let { pdf ->
                PdfExportedSnackbar(
                    pdf = pdf,
                    onOpenPdf = { openPdfIntent(context, pdf) },
                    onSharePdf = { sharePdfIntent(context, pdf) },
                    onDismiss = { viewModel.clearExportedPdf() }
                )
            }
        }
    }

    editingNoteFor?.let { entity ->
        EditVaultNoteDialog(
            entity = entity,
            onDismiss = { editingNoteFor = null },
            onSave = { tag, note ->
                viewModel.updateNotes(entity.id, tag, note)
                editingNoteFor = null
            }
        )
    }
}

@Composable
private fun VaultFolderCard(
    folder: VaultFolder,
    isExportingPdf: Boolean,
    onOpenFolder: () -> Unit,
    onExportFolderPdf: () -> Unit
) {
    val accentColor = remember(folder.subject) {
        when {
            folder.subject.contains("Phys", ignoreCase = true) -> ElectricIndigo
            folder.subject.contains("Chem", ignoreCase = true) -> AcademicCyan
            folder.subject.contains("Math", ignoreCase = true) -> FocusAmber
            folder.subject.contains("Bio", ignoreCase = true) -> MasteryEmerald
            else -> ElectricIndigo
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenFolder)
            .testTag("vault_folder_${folder.chapter}_${folder.topic}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = accentColor.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = folder.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${folder.questions.size} ${if (folder.questions.size == 1) "Saved" else "Saved"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = folder.chapter,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Topic: ${folder.topic}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${folder.masteredCount}/${folder.questions.size} Mastered",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (folder.masteredCount == folder.questions.size) MasteryEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (folder.withVisualsCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                tint = AcademicCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${folder.withVisualsCount} Visuals",
                                style = MaterialTheme.typography.labelSmall,
                                color = AcademicCyan
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onExportFolderPdf,
                    enabled = !isExportingPdf,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("folder_card_export_pdf_${folder.chapter}")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("A4 PDF", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun VaultQuestionCard(
    entity: SavedQuestionEntity,
    isSelectedForPdf: Boolean,
    onTogglePdfSelect: () -> Unit,
    onOpen: () -> Unit,
    onToggleMastered: () -> Unit,
    onEditNotes: () -> Unit,
    onDelete: () -> Unit
) {
    val imp = ImportanceLevel.fromRaw(entity.importanceLevel)
    val impColor = when (imp) {
        ImportanceLevel.VERY_IMPORTANT -> ImportanceVeryHigh
        ImportanceLevel.IMPORTANT -> ImportanceHigh
        ImportanceLevel.NOT_IMPORTANT -> ImportanceLow
        ImportanceLevel.NEGLIGIBLE -> ImportanceNegligible
    }
    val mastery = MasteryStatus.fromRaw(entity.masteryStatus)
    val hasDiagram = !entity.diagramImagePath.isNullOrBlank() || !entity.diagramSvgMarkup.isNullOrBlank()
    val hasSheet = !entity.solutionSheetImagePath.isNullOrBlank() || !entity.solutionSheetSvgMarkup.isNullOrBlank()
    val hasSnapshot = !entity.questionImagePath.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isSelectedForPdf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onOpen)
            .testTag("vault_item_${entity.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(152.dp)
                    .background(impColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${imp.emoji} ${entity.examCategory} • ${entity.difficulty}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Checkbox(
                        checked = isSelectedForPdf,
                        onCheckedChange = { onTogglePdfSelect() }
                    )
                }

                Text(
                    text = entity.questionSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Offline Saved Assets Badges
                if (hasSnapshot || hasDiagram || hasSheet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (hasSnapshot) OfflineAssetPill("Snapshot", MaterialTheme.colorScheme.primary)
                        if (hasDiagram) OfflineAssetPill("Diagram", AcademicCyan)
                        if (hasSheet) OfflineAssetPill("Solution Sheet", MasteryEmerald)
                    }
                }

                if (!entity.mistakeTag.isNullOrBlank() || !entity.userNote.isNullOrBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        entity.mistakeTag?.let { tag ->
                            Surface(
                                color = FocusAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FocusAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        entity.userNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onToggleMastered,
                        color = if (mastery == MasteryStatus.MASTERED) MasteryEmerald.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (mastery == MasteryStatus.MASTERED) MasteryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = mastery.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mastery == MasteryStatus.MASTERED) MasteryEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = onEditNotes) {
                            Icon(Icons.Filled.EditNote, contentDescription = "Edit revision note")
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete question",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineAssetPill(label: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PdfExportedSnackbar(
    pdf: PdfExportResult,
    onOpenPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_exported_snackbar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saved A4 PDF (${pdf.pageCount} ${if (pdf.pageCount == 1) "page" else "pages"})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MasteryEmerald,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Downloads/MasterSolveAI/${pdf.fileName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss notification",
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenPdf,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("snackbar_open_pdf_button")
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open / View PDF")
                }
                TextButton(
                    onClick = onSharePdf,
                    modifier = Modifier.testTag("snackbar_share_pdf_button")
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = null,
                        tint = AcademicCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Share", color = AcademicCyan)
                }
            }
        }
    }
}

private fun openPdfIntent(context: Context, pdf: PdfExportResult) {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(pdf.uri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(viewIntent)
    } catch (_: ActivityNotFoundException) {
        // Fallback to Share sheet if no standalone PDF viewer is installed
        sharePdfIntent(context, pdf)
    }
}

private fun sharePdfIntent(context: Context, pdf: PdfExportResult) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, pdf.uri)
        putExtra(Intent.EXTRA_SUBJECT, "MasterSolve AI Revision Sheet: ${pdf.fileName}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(shareIntent, "Open or Share A4 Revision PDF").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

@Composable
private fun EditVaultNoteDialog(
    entity: SavedQuestionEntity,
    onDismiss: () -> Unit,
    onSave: (String?, String?) -> Unit
) {
    var tag by remember(entity.id) { mutableStateOf(entity.mistakeTag.orEmpty()) }
    var note by remember(entity.id) { mutableStateOf(entity.userNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Revision Notes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Mistake Tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Personal Revision Note") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(tag.trim().ifBlank { null }, note.trim().ifBlank { null }) }) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
