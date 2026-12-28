package com.ideasapp.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.speech.VoiceState
import com.ideasapp.ui.components.EntryCard
import com.ideasapp.ui.viewmodel.MainUiState

@Composable
fun CaptureScreen(
    uiState: MainUiState,
    voiceState: VoiceState,
    inputText: String,
    isProcessing: Boolean,
    processingMessage: String,
    onInputChange: (String) -> Unit,
    onStartRecording: () -> Unit,
    onFinishRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onProcessText: () -> Unit,
    onSaveApiKeyInline: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBrain: () -> Unit = {},
    onEntryClick: (EntryEntity) -> Unit,
    onToggleEntryDone: (EntryEntity) -> Unit,
    onQuickDateChange: (EntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    val pulseScale by animateFloatAsState(
        targetValue = if (voiceState.isListening) 1.06f + (voiceState.amplitude * 0.25f) else 1f,
        label = "mic_pulse"
    )
    val micBgColor by animateColorAsState(
        targetValue = when {
            voiceState.isListening -> MaterialTheme.colorScheme.error
            uiState.hasGeminiKey && !uiState.settings.offlineOnly -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        },
        label = "mic_color"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ideasapp", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Speak up to 1 minute — AI files & reviews each item",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenSettings() },
                    color = if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = when {
                            uiState.settings.offlineOnly -> "Offline Mode"
                            uiState.hasGeminiKey -> "Gemini Ready"
                            else -> "Add API Key"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Subtle live AI Memory indicator pill
        if (uiState.memoryFacts.isNotEmpty() || uiState.projectMemories.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenBrain() },
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "AI Memory active: ${uiState.memoryFacts.size} rule(s) · ${uiState.projectMemories.count { it.scopeType == "PROJECT" }} project profile(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            "Open",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Inline Direct Gemini API Key Setup Card (shown prominently when no key is saved yet!)
        if (!uiState.hasGeminiKey) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Paste Google Gemini API Key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Paste your Gemini key from Google AI Studio to enable continuous 1-minute voice recording, automatic sorting into Projects & Folders, and visual review. Stored encrypted on this phone only.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            placeholder = { Text("AIza…") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Show or hide API key"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                onSaveApiKeyInline(apiKeyDraft)
                                apiKeyDraft = ""
                            },
                            enabled = apiKeyDraft.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save API Key & Activate AI")
                        }
                    }
                }
            }
        }

        // Processing Banner
        if (isProcessing) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Column {
                            Text("Organizing your note…", style = MaterialTheme.typography.titleMedium)
                            Text(
                                processingMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Hero Continuous 1-Minute Voice Capture Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Big Mic Orb + 60s Countdown Progress Ring
                    Box(contentAlignment = Alignment.Center) {
                        if (voiceState.isListening) {
                            CircularProgressIndicator(
                                progress = { voiceState.progress },
                                modifier = Modifier.size(120.dp),
                                strokeWidth = 6.dp,
                                color = MaterialTheme.colorScheme.error,
                                trackColor = MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            micBgColor.copy(alpha = if (voiceState.isListening) 0.28f else 0.14f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Surface(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isProcessing) {
                                    if (voiceState.isListening) onFinishRecording() else onStartRecording()
                                },
                            color = micBgColor,
                            shape = CircleShape,
                            shadowElevation = 6.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (voiceState.isListening) "Finish and process" else "Start 1-minute recording",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (voiceState.isListening) {
                        val elapsedFormatted = "00:${voiceState.elapsedSeconds.toString().padStart(2, '0')}"
                        Text(
                            text = "$elapsedFormatted / 01:00",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Listening continuously — pause anytime! Auto-processes at 1:00.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCancelRecording,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel")
                            }
                            Button(
                                onClick = onFinishRecording,
                                modifier = Modifier.weight(1.4f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Finish & Sort")
                            }
                        }
                    } else {
                        Text(
                            text = when {
                                voiceState.errorMessage != null -> voiceState.errorMessage
                                !uiState.hasGeminiKey -> "Add your Gemini API key above to record"
                                else -> "Tap mic to speak continuously (up to 1 minute)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (voiceState.errorMessage != null) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Using ${uiState.settings.geminiModel.displayName} · Auto-files & reviews",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Companion Text Input
                    if (!voiceState.isListening) {
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text("Or type a note: \"New idea for App, plus call Rahul tomorrow\"")
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                if (inputText.isNotEmpty()) {
                                    IconButton(onClick = { onInputChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                    }
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onProcessText,
                            enabled = inputText.isNotBlank() && !isProcessing,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                                    "Sort with Gemini AI & Review"
                                } else {
                                    "Sort Note & Review"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Example hint when empty
        if (uiState.entries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("How it works:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("1. Tap the mic and speak freely for up to 1 full minute (pauses are fine!).", style = MaterialTheme.typography.bodyMedium)
                        Text("2. Tap Finish & Sort (or wait for 1:00 auto-stop).", style = MaterialTheme.typography.bodyMedium)
                        Text("3. Gemini splits your thoughts, moves each into Department › Project › Folder, and opens a visual review one by one.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Recent Captures
        val recent = uiState.entries.take(6)
        if (recent.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Recent Captures", style = MaterialTheme.typography.titleMedium)
            }
            items(recent, key = { it.id }) { entry ->
                EntryCard(
                    entry = entry,
                    locationLabel = uiState.locationLabel(entry),
                    folderLabel = uiState.folderName(entry.folderId) ?: uiState.folderKind(entry).displayName,
                    folderKind = uiState.folderKind(entry),
                    onToggleDone = { onToggleEntryDone(entry) },
                    onClick = { onEntryClick(entry) },
                    onDateClick = { onQuickDateChange(entry) }
                )
            }
        }
    }
}
