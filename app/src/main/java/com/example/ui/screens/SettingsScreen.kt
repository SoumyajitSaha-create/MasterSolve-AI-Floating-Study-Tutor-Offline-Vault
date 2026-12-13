package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AiConnectionMode
import com.example.data.model.ExamFocus
import com.example.data.model.ImageModelOption
import com.example.data.model.ReasoningModelOption
import com.example.data.model.ThinkingDepth
import com.example.ui.theme.AcademicCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.MasteryEmerald
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.AudioTutorController
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onReopenWizard: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshAuthState()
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
            item(key = "title") {
                Text(
                    text = "AI Engine & Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // 1. Google Account & Cloud Firestore Sync
            item(key = "account_card") {
                SettingsSectionCard(title = "Google Account & Cloud Sync") {
                    val user = uiState.signedInUser
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = if (user != null) MasteryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user?.displayName ?: "Local-First Mode (Not Signed In)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = user?.email ?: "Optional: Sign in with Google to back up Vault & streaks to Cloud Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (user == null) {
                            Button(
                                onClick = {
                                    (context as? Activity)?.let { viewModel.signInWithGoogle(it) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_google_signin_button")
                            ) {
                                Text("Sign in with Google")
                            }
                        } else {
                            Button(
                                onClick = { viewModel.syncCloudNow() },
                                enabled = !uiState.isSyncingCloud,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_sync_now_button")
                            ) {
                                if (uiState.isSyncingCloud) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Vault Now")
                            }
                            OutlinedButton(
                                onClick = { viewModel.signOut(context) },
                                modifier = Modifier.testTag("settings_signout_button")
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-sync Vault & streaks", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.cloudSyncEnabled,
                            onCheckedChange = { viewModel.setCloudSyncEnabled(it) }
                        )
                    }

                    uiState.cloudSyncMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = AcademicCyan
                        )
                    }
                }
            }

            // 2. Dual AI Connection Mode (Built-in Firebase AI Logic vs Direct Gemini API Key)
            item(key = "connection_mode") {
                SettingsSectionCard(title = "AI Connection Mode") {
                    AiConnectionMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.connectionMode == mode,
                                onClick = { viewModel.setConnectionMode(mode) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (settings.connectionMode == AiConnectionMode.DIRECT_GEMINI_API) {
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = {
                                Text(
                                    if (uiState.hasStoredApiKey) "Replace Stored AI Studio API Key" else "Enter Google AI Studio API Key"
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_api_key_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.saveDirectApiKey(apiKeyDraft)
                                    apiKeyDraft = ""
                                },
                                enabled = apiKeyDraft.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_key_button")
                            ) {
                                Text("Encrypt & Save Key")
                            }
                            if (uiState.hasStoredApiKey) {
                                OutlinedButton(onClick = { viewModel.saveDirectApiKey("") }) {
                                    Text("Clear")
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.testAiConnection() },
                        enabled = !uiState.isTestingConnection,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_connection_button")
                    ) {
                        if (uiState.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Test Active AI Connection")
                    }

                    uiState.connectionTestMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.connectionTestIsError) MaterialTheme.colorScheme.error else MasteryEmerald
                        )
                    }

                    Text(
                        text = stringResource(R.string.api_consumer_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Reasoning Model & Thinking Depth
            item(key = "reasoning_model") {
                SettingsSectionCard(title = "Reasoning Model & Thinking Depth") {
                    ReasoningModelOption.entries.forEach { model ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.reasoningModel == model,
                                onClick = { viewModel.setReasoningModel(model) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${model.displayName} (${model.modelId})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = model.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (settings.reasoningModel.supportsThinkingDepth) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Thinking Depth (Neon / Carbon)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThinkingDepth.entries.forEach { depth ->
                                FilterChip(
                                    selected = settings.thinkingDepth == depth,
                                    onClick = { viewModel.setThinkingDepth(depth) },
                                    label = { Text(depth.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Visual Diagram & Solution Sheet Model (Nano Banana)
            item(key = "image_model") {
                SettingsSectionCard(title = "Visual Diagrams & Solution Sheets") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-generate Conceptual Diagrams", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Automatically draw FBDs, circuits, ray optics & orbitals when relevant.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoGenerateDiagrams,
                            onCheckedChange = { viewModel.setAutoGenerateDiagrams(it) }
                        )
                    }

                    ImageModelOption.entries.forEach { imgModel ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.imageModel == imgModel,
                                onClick = { viewModel.setImageModel(imgModel) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(imgModel.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = imgModel.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 5. Theme, Overlay Appearance & Exam Focus
            item(key = "appearance_card") {
                SettingsSectionCard(title = "Theme, Overlay & Exam Focus") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("OLED Dark Theme", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (settings.darkTheme) "True OLED Dark (#05070B)" else "Clean Paper Light (#F8FAFC)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.darkTheme,
                            onCheckedChange = { viewModel.setDarkTheme(it) },
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }

                    Text(
                        text = "Floating Bubble Size: ${settings.bubbleSizeDp.roundToInt()} dp",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = settings.bubbleSizeDp,
                        onValueChange = { viewModel.setBubbleSize(it) },
                        valueRange = 48f..74f
                    )

                    Text(
                        text = "Bubble Opacity: ${(settings.bubbleOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = settings.bubbleOpacity,
                        onValueChange = { viewModel.setBubbleOpacity(it) },
                        valueRange = 0.5f..1.0f
                    )

                    Text(
                        text = "Floating Window Default Opacity: ${(settings.floatingWindowOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = settings.floatingWindowOpacity,
                        onValueChange = { viewModel.setFloatingWindowOpacity(it) },
                        valueRange = 0.45f..1.0f,
                        modifier = Modifier.testTag("settings_window_opacity_slider")
                    )

                    Text(
                        text = "Audio Tutor Default Speed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AudioTutorController.SPEED_STEPS.forEach { step ->
                            FilterChip(
                                selected = kotlin.math.abs(settings.ttsSpeed - step) < 0.05f,
                                onClick = { viewModel.setTtsSpeed(step) },
                                label = { Text("${step}x") },
                                modifier = Modifier.testTag("settings_tts_speed_$step")
                            )
                        }
                    }

                    Text(
                        text = "Audio Tutor Default Voice & Voice Ask Locale",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "en-IN" to "English (India)",
                            "en-US" to "English (US)",
                            "en-GB" to "English (UK)",
                            "hi-IN" to "Hindi (India)"
                        ).forEach { (tag, label) ->
                            FilterChip(
                                selected = settings.ttsLanguageTag == tag,
                                onClick = { viewModel.setTtsLanguageTag(tag) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("settings_tts_lang_$tag")
                            )
                        }
                    }

                    Text(
                        text = "Target Exam Focus",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExamFocus.entries.forEach { focus ->
                            FilterChip(
                                selected = focus in settings.examFocusSet,
                                onClick = { viewModel.toggleExamFocus(focus) },
                                label = { Text(focus.label) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.resetOnboardingToRevisit()
                            onReopenWizard()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Re-open Permissions & Setup Checklist")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ElectricIndigo.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
