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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.ParsedDraftItem
import com.ideasapp.speech.VoiceState
import com.ideasapp.ui.components.DateHorizonBadge
import com.ideasapp.ui.components.DateHorizonPickerSheet
import com.ideasapp.ui.components.EntryCard
import com.ideasapp.ui.components.FolderBadge
import com.ideasapp.ui.components.LocationPickerSheet
import com.ideasapp.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
fun CaptureScreen(
    uiState: MainUiState,
    voiceState: VoiceState,
    inputText: String,
    draftItems: List<ParsedDraftItem>,
    isAnalyzing: Boolean,
    onInputChange: (String) -> Unit,
    onMicClick: () -> Unit,
    onAnalyzeLocal: () -> Unit,
    onAnalyzeGemini: () -> Unit,
    onUpdateDraft: (Int, (ParsedDraftItem) -> ParsedDraftItem) -> Unit,
    onSaveDraft: (ParsedDraftItem, Boolean) -> Unit,
    onSaveAllDrafts: (Boolean) -> Unit,
    onClearDrafts: () -> Unit,
    onEntryClick: (EntryEntity) -> Unit,
    onToggleEntryDone: (EntryEntity) -> Unit,
    onQuickDateChange: (EntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingLocationIndex by remember { mutableStateOf<Int?>(null) }
    var editingDateIndex by remember { mutableStateOf<Int?>(null) }
    var reminderEnabled by remember { mutableStateOf(true) }

    val pulseScale by animateFloatAsState(
        targetValue = if (voiceState.isListening) 1.08f + (voiceState.rmsDb * 0.02f) else 1f,
        label = "mic_pulse"
    )
    val micBgColor by animateColorAsState(
        targetValue = if (voiceState.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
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
                Column {
                    Text("Ideasapp", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Speak or type anything — sorted in English only",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (uiState.settings.offlineOnly || !uiState.hasGeminiKey) {
                            "${uiState.settings.englishLocale.bcp47} · Offline"
                        } else {
                            "${uiState.settings.englishLocale.bcp47} · AI Ready"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Hero Voice Capture Card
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
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(106.dp)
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
                                .size(78.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onMicClick),
                            color = micBgColor,
                            shape = CircleShape,
                            shadowElevation = 6.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (voiceState.isListening) "Stop recording" else "Start voice capture",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when {
                            voiceState.isListening -> "Listening… tap to finish"
                            voiceState.errorMessage != null -> voiceState.errorMessage
                            else -> "Tap mic and speak naturally"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (voiceState.errorMessage != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (voiceState.isListening && voiceState.partialText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "\"${voiceState.partialText}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("e.g. \"New idea for Business App: add dark mode this week\"")
                        },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            if (inputText.isNotEmpty()) {
                                IconButton(onClick = onClearDrafts) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAnalyzeLocal,
                            enabled = inputText.isNotBlank() && !isAnalyzing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Categorize")
                        }
                        if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                            OutlinedButton(
                                onClick = onAnalyzeGemini,
                                enabled = inputText.isNotBlank() && !isAnalyzing,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AI Sort")
                            }
                        }
                    }
                }
            }
        }

        // Parsed Preview Cards
        if (draftItems.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (draftItems.size == 1) "Ready to File" else "Split into ${draftItems.size} Items",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (draftItems.size > 1) {
                        Button(onClick = { onSaveAllDrafts(reminderEnabled) }) {
                            Text("Save All")
                        }
                    }
                }
            }

            itemsIndexed(draftItems) { idx, draft ->
                val deptName = uiState.departmentName(draft.departmentId) ?: draft.suggestedDepartmentName ?: "Select Dept"
                val projName = uiState.projectName(draft.projectId) ?: draft.suggestedProjectName ?: "Select Project"
                val folderName = uiState.folderName(draft.folderId) ?: draft.preferredFolderKind.displayName

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FolderBadge(label = folderName, kind = draft.preferredFolderKind)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (draft.classifierTier == ClassifierTier.GEMINI) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = "Gemini AI",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    "${(draft.confidence * 100).roundToInt()}% · ${draft.classifierTier.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = draft.title,
                            onValueChange = { newTitle -> onUpdateDraft(idx) { it.copy(title = newTitle) } },
                            label = { Text("Title") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Location Chip
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { editingLocationIndex = idx },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "$deptName › $projName › $folderName",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "Change",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DateHorizonBadge(
                                bucket = draft.dateBucket,
                                dueAtMillis = draft.dueAtMillis,
                                reminderEnabled = reminderEnabled && draft.dateBucket != DateBucket.NONE,
                                onClick = { editingDateIndex = idx }
                            )
                            if (draft.dateBucket != DateBucket.NONE) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Notify", style = MaterialTheme.typography.labelMedium)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = reminderEnabled,
                                        onCheckedChange = { reminderEnabled = it }
                                    )
                                }
                            }
                        }

                        if (draft.reason.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                draft.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onSaveDraft(draft, reminderEnabled) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (draft.departmentId != null && draft.projectId != null) "Save Entry"
                                else "Save to Inbox"
                            )
                        }
                    }
                }
            }
        }

        // Quick spoken examples hint
        if (draftItems.isEmpty() && uiState.entries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Try saying:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text("• \"New idea for App & Product: voice widget this week\"", style = MaterialTheme.typography.bodyMedium)
                        Text("• \"Call designer for Growth & Marketing tomorrow at 5 pm\"", style = MaterialTheme.typography.bodyMedium)
                        Text("• \"To-do for Personal: renew insurance next month\"", style = MaterialTheme.typography.bodyMedium)
                        Text("• \"Save for later: redesign website after next quarter\"", style = MaterialTheme.typography.bodyMedium)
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

    editingLocationIndex?.let { idx ->
        val draft = draftItems.getOrNull(idx)
        if (draft != null) {
            LocationPickerSheet(
                departments = uiState.departments,
                projects = uiState.projects,
                folders = uiState.folders,
                initialDepartmentId = draft.departmentId,
                initialProjectId = draft.projectId,
                initialFolderId = draft.folderId,
                onSelect = { dId, pId, fId ->
                    val folder = uiState.folderById(fId)
                    onUpdateDraft(idx) {
                        it.copy(
                            departmentId = dId,
                            projectId = pId,
                            folderId = fId,
                            preferredFolderKind = folder?.let { f -> com.ideasapp.domain.model.FolderKind.fromString(f.kind) }
                                ?: it.preferredFolderKind,
                            confidence = 1f,
                            classifierTier = ClassifierTier.MANUAL
                        )
                    }
                },
                onDismiss = { editingLocationIndex = null }
            )
        }
    }

    editingDateIndex?.let { idx ->
        val draft = draftItems.getOrNull(idx)
        if (draft != null) {
            DateHorizonPickerSheet(
                currentBucket = draft.dateBucket,
                currentDueMillis = draft.dueAtMillis,
                defaultReminderHour = uiState.settings.defaultReminderHour,
                weekEndDay = uiState.settings.weekEndDay,
                onSelect = { bucket, exactDt ->
                    val dueMillis = DateHorizonResolver.resolveDueAtMillis(
                        bucket = bucket,
                        exactDateTime = exactDt,
                        defaultReminderHour = uiState.settings.defaultReminderHour,
                        weekEndDay = uiState.settings.weekEndDay
                    )
                    onUpdateDraft(idx) { it.copy(dateBucket = bucket, dueAtMillis = dueMillis) }
                },
                onDismiss = { editingDateIndex = null }
            )
        }
    }
}
