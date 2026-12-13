package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.R
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.ExamFocus
import com.example.data.model.ImportanceLevel
import com.example.overlay.SolvePhase
import com.example.ui.theme.AcademicCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.ImportanceHigh
import com.example.ui.theme.ImportanceLow
import com.example.ui.theme.ImportanceNegligible
import com.example.ui.theme.ImportanceVeryHigh
import com.example.ui.theme.MasteryEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.HubViewModel
import com.example.util.CameraCaptureHelper

@Composable
fun HubScreen(
    container: AppContainer,
    viewModel: HubViewModel,
    onOpenSolverScreen: () -> Unit,
    onOpenVaultTab: () -> Unit,
    onOpenMasteryTab: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by viewModel.studyStats.collectAsStateWithLifecycle()
    val pomodoro by viewModel.pomodoroState.collectAsStateWithLifecycle()
    val activeSolve by viewModel.activeSolveState.collectAsStateWithLifecycle()
    val recentQuestions by viewModel.recentQuestions.collectAsStateWithLifecycle()
    val dueReviewCount by viewModel.dueReviewCount.collectAsStateWithLifecycle()
    val hasCaptureConsent by viewModel.hasScreenCaptureConsent.collectAsStateWithLifecycle()

    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var showTypeQuestionDialog by remember { mutableStateOf(false) }
    var prefilledVoiceDraft by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = CameraCaptureHelper.decodeSoftwareBitmap(context, uri)
            if (bitmap != null) {
                viewModel.solveFromBitmapOrText(bitmap = bitmap, textPrompt = null)
                onOpenSolverScreen()
            }
        }
    }

    // Zero-permission Full-Resolution System Camera capture via FileProvider
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) {
            val bitmap = CameraCaptureHelper.decodeSoftwareBitmap(context, uri)
            if (bitmap != null) {
                viewModel.solveFromBitmapOrText(bitmap = bitmap, textPrompt = null)
                onOpenSolverScreen()
            }
        }
    }

    // Zero-permission System Speech Recognizer for Voice Ask
    val voiceAskLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                if (showTypeQuestionDialog) {
                    prefilledVoiceDraft = if (prefilledVoiceDraft.isBlank()) spoken else "$prefilledVoiceDraft $spoken"
                } else {
                    viewModel.solveFromBitmapOrText(bitmap = null, textPrompt = spoken)
                    onOpenSolverScreen()
                }
            }
        }
    }

    val startProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        container.screenCaptureManager.storeProjectionConsent(result.resultCode, result.data)
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startFloatingTutor(context)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Command Banner & Floating Tutor Control
            item(key = "hero_control") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ElectricIndigo.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_study_hub_hero_1795711146283),
                                contentDescription = "MasterSolve AI Study Hub Banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x4405070B), Color(0xF00A0E17))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = if (activeSolve.floatingServiceRunning) MasteryEmerald.copy(alpha = 0.25f) else ElectricIndigo.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = if (activeSolve.floatingServiceRunning) "● BUBBLE ACTIVE" else "● READY TO LAUNCH",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (activeSolve.floatingServiceRunning) MasteryEmerald else AcademicCyan,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        color = Color(0x88141B29),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${settings.reasoningModel.shortBadge} • ${settings.thinkingDepth.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "MasterSolve AI Hub",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Float over any textbook, NTA mock, or lecture video.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Primary Start / Stop Floating Tutor CTA
                            Button(
                                onClick = {
                                    if (activeSolve.floatingServiceRunning) {
                                        viewModel.stopFloatingTutor(context)
                                    } else if (!overlayGranted) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                    } else if (!container.screenCaptureManager.isProjectionReady()) {
                                        startProjectionLauncher.launch(
                                            container.screenCaptureManager.createCaptureConsentIntent()
                                        )
                                    } else {
                                        viewModel.startFloatingTutor(context)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (activeSolve.floatingServiceRunning) MaterialTheme.colorScheme.error else ElectricIndigo,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("hub_toggle_floating_tutor_button")
                            ) {
                                Icon(
                                    imageVector = if (activeSolve.floatingServiceRunning) Icons.Filled.Stop else Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (activeSolve.floatingServiceRunning) "Stop Floating Tutor" else "Launch Floating Tutor Bubble",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Permission Health Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HealthPill(
                                    label = if (overlayGranted) "Overlay ✓" else "Overlay Off",
                                    ok = overlayGranted,
                                    modifier = Modifier.weight(1f)
                                )
                                HealthPill(
                                    label = if (hasCaptureConsent) "Capture ✓" else "Tap to Grant",
                                    ok = hasCaptureConsent,
                                    modifier = Modifier.weight(1f)
                                )
                                HealthPill(
                                    label = settings.activeExamMode.shortTag,
                                    ok = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Quick In-App Solve Actions
            item(key = "quick_solve_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "INSTANT IN-APP SOLVER",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExamFocus.entries) { focus ->
                            FilterChip(
                                selected = settings.activeExamMode == focus,
                                onClick = { viewModel.selectActiveExamMode(focus) },
                                label = { Text(focus.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                try {
                                    val uri = CameraCaptureHelper.createTempCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraCaptureLauncher.launch(uri)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Camera app not available.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("hub_camera_capture_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Camera")
                        }
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("hub_pick_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                try {
                                    voiceAskLauncher.launch(
                                        CameraCaptureHelper.createVoiceAskIntent(settings.ttsLanguageTag)
                                    )
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Voice recognition not available on this device.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("hub_voice_ask_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = AcademicCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Voice Ask")
                        }
                        FilledTonalButton(
                            onClick = {
                                prefilledVoiceDraft = ""
                                showTypeQuestionDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("hub_type_question_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Type Doubt")
                        }
                    }

                    if (activeSolve.solvePhase !is SolvePhase.Idle) {
                        OutlinedButton(
                            onClick = onOpenSolverScreen,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_resume_active_solution_button")
                        ) {
                            Text("Open Active Solution Session →")
                        }
                    }
                }
            }

            // Daily Streak & Today's Solves Metrics
            item(key = "stats_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        icon = Icons.Filled.LocalFireDepartment,
                        accent = FocusAmber,
                        value = "${stats.streakCount}d",
                        label = "Study Streak",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        icon = Icons.Filled.AutoAwesome,
                        accent = AcademicCyan,
                        value = "${stats.todaySolvedCount}",
                        label = "Solved Today",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        icon = Icons.Filled.TrendingUp,
                        accent = MasteryEmerald,
                        value = "$dueReviewCount",
                        label = "Due Review",
                        onClick = onOpenMasteryTab,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Pomodoro Focus Timer Card (synced live to floating bubble)
            item(key = "pomodoro_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = AcademicCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (pomodoro.isBreak) "Break Sprint" else "Deep Study Pomodoro",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Syncs live to floating bubble • ${pomodoro.completedSessions} done",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = pomodoro.formattedTime,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pomodoro.isBreak) MasteryEmerald else AcademicCyan
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = pomodoro.workMinutes == 25,
                                    onClick = { viewModel.setPomodoroPreset(25, 5) },
                                    label = { Text("25/5") }
                                )
                                FilterChip(
                                    selected = pomodoro.workMinutes == 50,
                                    onClick = { viewModel.setPomodoroPreset(50, 10) },
                                    label = { Text("50/10") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { viewModel.resetPomodoro() },
                                    modifier = Modifier.testTag("pomodoro_reset_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Reset Pomodoro")
                                }
                                Button(
                                    onClick = { viewModel.togglePomodoro() },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("pomodoro_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (pomodoro.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (pomodoro.isRunning) "Pause" else "Start")
                                }
                            }
                        }
                    }
                }
            }

            // Recent Solves Carousel
            item(key = "recent_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT SAVED SOLVES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(onClick = onOpenVaultTab) {
                        Text("View Vault →")
                    }
                }
            }

            if (recentQuestions.isEmpty()) {
                item(key = "recent_empty") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No saved doubts yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Solve a question via Floating Crop, Gallery Photo, or Type Doubt and save it to build your offline revision Vault.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item(key = "recent_carousel") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentQuestions, key = { it.id }) { q ->
                            RecentSolveCard(
                                entity = q,
                                onClick = {
                                    viewModel.openSavedQuestion(q)
                                    onOpenSolverScreen()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTypeQuestionDialog) {
        TypeDoubtDialog(
            activeExam = settings.activeExamMode,
            draft = prefilledVoiceDraft,
            onDraftChange = { prefilledVoiceDraft = it },
            onVoiceDictate = {
                try {
                    voiceAskLauncher.launch(
                        CameraCaptureHelper.createVoiceAskIntent(settings.ttsLanguageTag)
                    )
                } catch (_: Exception) {
                    Toast.makeText(context, "Voice recognition not available.", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showTypeQuestionDialog = false },
            onSubmit = { text ->
                showTypeQuestionDialog = false
                prefilledVoiceDraft = ""
                viewModel.solveFromBitmapOrText(bitmap = null, textPrompt = text)
                onOpenSolverScreen()
            }
        )
    }
}

@Composable
private fun HealthPill(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (ok) MasteryEmerald else FocusAmber
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentSolveCard(
    entity: SavedQuestionEntity,
    onClick: () -> Unit
) {
    val impColor = when (ImportanceLevel.fromRaw(entity.importanceLevel)) {
        ImportanceLevel.VERY_IMPORTANT -> ImportanceVeryHigh
        ImportanceLevel.IMPORTANT -> ImportanceHigh
        ImportanceLevel.NOT_IMPORTANT -> ImportanceLow
        ImportanceLevel.NEGLIGIBLE -> ImportanceNegligible
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .width(230.dp)
            .border(1.dp, impColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entity.subject.ifBlank { "STEM" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(impColor)
                )
            }
            Text(
                text = entity.chapter.ifBlank { entity.topic },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entity.questionSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TypeDoubtDialog(
    activeExam: ExamFocus,
    draft: String,
    onDraftChange: (String) -> Unit,
    onVoiceDictate: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ask Doubt (${activeExam.shortTag})")
                IconButton(
                    onClick = onVoiceDictate,
                    modifier = Modifier.testTag("type_doubt_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "Dictate doubt by voice",
                        tint = AcademicCyan
                    )
                }
            }
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = { Text("Type or tap the mic to dictate a physics, chemistry, math, or engineering problem...") },
                minLines = 4,
                maxLines = 7,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("type_doubt_dialog_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (draft.isNotBlank()) onSubmit(draft.trim()) },
                enabled = draft.isNotBlank(),
                modifier = Modifier.testTag("type_doubt_submit_button")
            ) {
                Text("Solve Zero-to-Mastery")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
