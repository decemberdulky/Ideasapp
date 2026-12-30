package com.ideasapp.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.ScheduleFilter
import com.ideasapp.speech.VoiceState
import com.ideasapp.ui.components.EntryCard
import com.ideasapp.ui.theme.IdeasColors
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

    val openCount = uiState.entries.count { EntryStatus.fromString(it.status) == EntryStatus.OPEN }
    val todayCount = uiState.entries.count {
        DateHorizonResolver.matchesScheduleFilter(
            ScheduleFilter.TODAY, EntryStatus.fromString(it.status),
            DateBucket.fromString(it.dateBucket), it.dueAtMillis
        ) && EntryStatus.fromString(it.status) == EntryStatus.OPEN
    }
    val overdueCount = uiState.entries.count {
        DateHorizonResolver.isOverdue(EntryStatus.fromString(it.status), it.dueAtMillis)
    }

    val pulseScale by animateFloatAsState(
        targetValue = if (voiceState.isListening) 1.06f + (voiceState.amplitude * 0.25f) else 1f,
        label = "mic_pulse"
    )
    val micBgColor by animateColorAsState(
        targetValue = when {
            voiceState.isListening -> MaterialTheme.colorScheme.error
            uiState.hasGeminiKey && !uiState.settings.offlineOnly -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        },
        label = "mic_color"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Branded Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("CAPTURE-RK", style = MaterialTheme.typography.headlineMedium)
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = "Hardened",
                            tint = IdeasColors.ActionsEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        "Voice to Department › Project › Folder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenSettings() },
                    color = if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                        IdeasColors.ActionsEmerald.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) IdeasColors.ActionsEmerald
                                    else MaterialTheme.colorScheme.error
                                )
                        )
                        Text(
                            text = when {
                                uiState.settings.offlineOnly -> "Offline"
                                uiState.hasGeminiKey -> "AI Live"
                                else -> "Add Key"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) IdeasColors.ActionsEmerald
                            else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Glanceable 4-Stat Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickStatTile("Open", "$openCount", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                QuickStatTile("Today", "$todayCount", IdeasColors.TodosSky, Modifier.weight(1f))
                QuickStatTile(
                    "Overdue",
                    "$overdueCount",
                    if (overdueCount > 0) IdeasColors.OverdueRose else MaterialTheme.colorScheme.onSurfaceVariant,
                    Modifier.weight(1f)
                )
                QuickStatTile(
                    "AI Rules",
                    "${uiState.memoryFacts.size}",
                    IdeasColors.LaterViolet,
                    Modifier
                        .weight(1f)
                        .clickable { onOpenBrain() }
                )
            }
        }

        // Inline Direct Gemini API Key Setup Card (shown when no key saved)
        if (!uiState.hasGeminiKey) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.38f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Paste Google Gemini API Key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Stored encrypted with Android Keystore on this device only. Zero third-party servers — connects only to Google Gemini over HTTPS.",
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
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                onSaveApiKeyInline(apiKeyDraft)
                                apiKeyDraft = ""
                            },
                            enabled = apiKeyDraft.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Key & Activate AI")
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
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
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

        // Flagship Continuous 1-Minute Studio Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (voiceState.isListening) {
                            CircularProgressIndicator(
                                progress = { voiceState.progress },
                                modifier = Modifier.size(126.dp),
                                strokeWidth = 6.dp,
                                color = MaterialTheme.colorScheme.error,
                                trackColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            micBgColor.copy(alpha = if (voiceState.isListening) 0.30f else 0.14f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Surface(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isProcessing) {
                                    if (voiceState.isListening) onFinishRecording() else onStartRecording()
                                },
                            color = micBgColor,
                            shape = CircleShape,
                            shadowElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (voiceState.isListening) "Finish and process" else "Start 1-minute recording",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (voiceState.isListening) {
                        // Animated 5-bar waveform visualizer
                        VoiceWaveformBars(amplitude = voiceState.amplitude, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                        val elapsedFormatted = "00:${voiceState.elapsedSeconds.toString().padStart(2, '0')}"
                        Text(
                            text = "$elapsedFormatted / 01:00",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Recording continuously · auto-stops at 1:00",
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
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel")
                            }
                            Button(
                                onClick = onFinishRecording,
                                modifier = Modifier.weight(1.5f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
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
                                !uiState.hasGeminiKey -> "Add your Gemini API key above to start"
                                else -> "Tap mic to speak up to 1 minute"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (voiceState.errorMessage != null) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${uiState.settings.geminiModel.displayName} · Auto-files & reviews",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (!voiceState.isListening) {
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text("Or type: \"New idea for App, call Rahul tomorrow\"")
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                                    "Sort with Gemini AI & Review"
                                } else {
                                    "Sort Note & Review"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Subtle AI Brain link pill when memory exists
        if (uiState.memoryFacts.isNotEmpty() || uiState.projectMemories.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenBrain() },
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "AI Brain: ${uiState.memoryFacts.size} rule(s) · ${uiState.projectMemories.count { it.scopeType == "PROJECT" }} project(s) learned",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            "View",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Recent Captures
        val recent = uiState.entries.take(6)
        if (recent.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Captures", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${uiState.entries.size} total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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

@Composable
private fun QuickStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = accent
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
private fun VoiceWaveformBars(amplitude: Float, color: Color) {
    val weights = listOf(0.45f, 0.85f, 1.0f, 0.78f, 0.50f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(28.dp)
    ) {
        weights.forEachIndexed { idx, w ->
            val target = (8f + (amplitude * 20f * w)).coerceIn(6f, 28f).dp
            val h by animateDpAsState(targetValue = target, label = "bar_$idx")
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(h)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}
