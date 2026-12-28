package com.ideasapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.ui.components.DateHorizonBadge
import com.ideasapp.ui.components.DateHorizonPickerSheet
import com.ideasapp.ui.components.LocationPickerSheet
import com.ideasapp.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDetailSheet(
    entry: EntryEntity,
    uiState: MainUiState,
    isAnalyzing: Boolean,
    onSave: (EntryEntity, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onResortWithGemini: (EntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(entry.id) { mutableStateOf(entry.title) }
    var body by remember(entry.id) { mutableStateOf(entry.body) }
    var status by remember(entry.id) { mutableStateOf(EntryStatus.fromString(entry.status)) }
    var deptId by remember(entry.id) { mutableStateOf(entry.departmentId) }
    var projId by remember(entry.id) { mutableStateOf(entry.projectId) }
    var folderId by remember(entry.id) { mutableStateOf(entry.folderId) }
    var bucket by remember(entry.id) { mutableStateOf(DateBucket.fromString(entry.dateBucket)) }
    var dueAtMillis by remember(entry.id) { mutableStateOf(entry.dueAtMillis) }
    var reminderEnabled by remember(entry.id) { mutableStateOf(entry.reminderEnabled) }

    var showLocationPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val locText = listOfNotNull(
        uiState.departmentName(deptId),
        uiState.projectName(projId),
        uiState.folderName(folderId)
    ).joinToString(" › ").ifBlank { "Unassigned" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Edit Entry", style = MaterialTheme.typography.titleLarge)
                Row {
                    if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                        IconButton(
                            onClick = { onResortWithGemini(entry) },
                            enabled = !isAnalyzing
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = "Re-sort with Gemini AI",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = { onDelete(entry.id) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Details") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Status chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EntryStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.displayName) }
                    )
                }
            }

            // Location selector
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showLocationPicker = true },
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Department › Project › Folder", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(locText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                    Text("Change", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            // Date Horizon + Reminder Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateHorizonBadge(
                    bucket = bucket,
                    dueAtMillis = dueAtMillis,
                    isOverdue = DateHorizonResolver.isOverdue(status, dueAtMillis),
                    reminderEnabled = reminderEnabled,
                    onClick = { showDatePicker = true }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Remind", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = reminderEnabled && bucket != DateBucket.NONE,
                        onCheckedChange = { reminderEnabled = it },
                        enabled = bucket != DateBucket.NONE
                    )
                }
            }

            if (entry.rawText != body && entry.rawText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Original transcript", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(entry.rawText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val locChanged = deptId != entry.departmentId || projId != entry.projectId || folderId != entry.folderId
                        val folderKind = uiState.folderById(folderId)?.kind ?: entry.preferredFolderKind
                        onSave(
                            entry.copy(
                                title = title.ifBlank { entry.title },
                                body = body,
                                status = status.name,
                                departmentId = deptId,
                                projectId = projId,
                                folderId = folderId,
                                preferredFolderKind = folderKind,
                                dateBucket = bucket.name,
                                dueAtMillis = dueAtMillis,
                                reminderEnabled = reminderEnabled && dueAtMillis != null,
                                needsReview = false,
                                classifierTier = if (locChanged) ClassifierTier.MANUAL.name else entry.classifierTier
                            ),
                            locChanged
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Save Changes")
                }
            }
        }
    }

    if (showLocationPicker) {
        LocationPickerSheet(
            departments = uiState.departments,
            projects = uiState.projects,
            folders = uiState.folders,
            initialDepartmentId = deptId,
            initialProjectId = projId,
            initialFolderId = folderId,
            onSelect = { d, p, f ->
                deptId = d; projId = p; folderId = f
            },
            onDismiss = { showLocationPicker = false }
        )
    }

    if (showDatePicker) {
        DateHorizonPickerSheet(
            currentBucket = bucket,
            currentDueMillis = dueAtMillis,
            defaultReminderHour = uiState.settings.defaultReminderHour,
            weekEndDay = uiState.settings.weekEndDay,
            onSelect = { nextBucket, exactDt ->
                bucket = nextBucket
                dueAtMillis = DateHorizonResolver.resolveDueAtMillis(
                    bucket = nextBucket,
                    exactDateTime = exactDt,
                    defaultReminderHour = uiState.settings.defaultReminderHour,
                    weekEndDay = uiState.settings.weekEndDay
                )
                if (nextBucket != DateBucket.NONE) reminderEnabled = true
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
