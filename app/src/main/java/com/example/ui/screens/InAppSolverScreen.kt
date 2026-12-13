package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.ui.components.SolutionExplorer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppSolverScreen(
    container: AppContainer,
    onNavigateBack: () -> Unit
) {
    val sessionState by container.activeSession.state.collectAsStateWithLifecycle()
    val ttsState by container.audioTutor.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Solution Explorer",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${sessionState.examFocus.label} • Zero-to-Mastery KaTeX",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("solver_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            SolutionExplorer(
                state = sessionState,
                ttsState = ttsState,
                onRetryWithModel = { container.activeSession.retryWithLighterModel(it) },
                onGenerateDiagram = { container.activeSession.generateConceptualDiagram() },
                onGenerateSolutionSheet = { container.activeSession.generateSolutionSheetImage() },
                onDownloadBitmap = { bmp, prefix -> container.activeSession.downloadImageToGallery(bmp, prefix) },
                onLoadPyqsAndPractice = { container.activeSession.loadPyqsAndPractice() },
                onTogglePracticeMastered = { container.activeSession.togglePracticeMastered(it) },
                onSaveToVault = { tag, note -> container.activeSession.saveCurrentToVault(tag, note) },
                onSendFollowUp = { container.activeSession.sendFollowUpDoubt(it) },
                onTtsTogglePlayPause = { sol, tab -> container.audioTutor.togglePlayPause(sol, tab) },
                onTtsStop = { container.audioTutor.stop() },
                onTtsSkip = { container.audioTutor.skipSection() },
                onTtsCycleSpeed = { container.audioTutor.cycleSpeed() },
                onTtsChangeScope = { container.audioTutor.setScope(it) },
                onTtsChangeLanguage = { container.audioTutor.setLanguage(it) },
                onClearBanner = { container.activeSession.clearBanner() },
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
