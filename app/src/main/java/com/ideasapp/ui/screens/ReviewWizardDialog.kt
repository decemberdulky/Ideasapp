package com.ideasapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.ui.components.DateHorizonPickerSheet
import com.ideasapp.ui.components.LocationPickerSheet
import com.ideasapp.ui.components.folderIcon
import com.ideasapp.ui.theme.IdeasColors
import com.ideasapp.ui.viewmodel.MainUiState
import com.ideasapp.ui.viewmodel.ReviewState
import java.time.LocalDateTime

/**
 * Step-by-step visual review sheet shown right after Gemini AI auto-files a voice or text note.
 * Displays each item one-by-one with large visual cards for:
 *   DEPARTMENT -> PROJECT -> FOLDER / ACTION -> DUE DATE / HORIZON
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewWizardSheet(
    reviewState: ReviewState,
    entry: EntryEntity,
    uiState: MainUiState,
    onConfirmAndNext: (EntryEntity, String) -> Unit,
    onPrevious: () -> Unit,
    onChangeLocation: (EntryEntity, String, String, String) -> Unit,
    onChangeDueDate: (EntryEntity, DateBucket, LocalDateTime?) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleDraft by remember(entry.id) { mutableStateOf(entry.title) }
    var showLocationPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dark = isSystemInDarkTheme()

    val dept = uiState.departmentById(entry.departmentId)
    val deptColor = dept?.let { IdeasColors.parseHexOrDefault(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val projName = uiState.projectName(entry.projectId) ?: "Unassigned Project"
    val folderKind = uiState.folderKind(entry)
    val folderName = uiState.folderName(entry.folderId) ?: folderKind.displayName
    val folderTint = IdeasColors.folderTint(folderKind)
    val folderBg = IdeasColors.folderBackground(folderKind, dark)
    val bucket = DateBucket.fromString(entry.dateBucket)
    val dateLabel = DateHorizonResolver.formatDateBadge(bucket, entry.dueAtMillis)

    val isLast = reviewState.currentIndex + 1 >= reviewState.total

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Top bar: Review X of Y
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "Review ${reviewState.currentIndex + 1} of ${reviewState.total}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close review")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (reviewState.currentIndex + 1).toFloat() / reviewState.total.coerceAtLeast(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Visual Hierarchy Flow: DEPARTMENT -> PROJECT -> FOLDER / ACTION
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showLocationPicker = true },
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 1. DEPARTMENT
                    VisualHierarchyRow(
                        label = "DEPARTMENT",
                        value = dept?.name ?: "Unassigned",
                        accentColor = deptColor,
                        bgColor = MaterialTheme.colorScheme.surface,
                        leading = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(deptColor)
                            )
                        }
                    )

                    Icon(
                        Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )

                    // 2. PROJECT
                    VisualHierarchyRow(
                        label = "PROJECT",
                        value = projName,
                        accentColor = deptColor,
                        bgColor = MaterialTheme.colorScheme.surface,
                        leading = {
                            Icon(
                                Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = deptColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )

                    Icon(
                        Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )

                    // 3. FOLDER / ACTION LABEL
                    VisualHierarchyRow(
                        label = "ACTION / FOLDER",
                        value = folderName,
                        accentColor = folderTint,
                        bgColor = folderBg,
                        leading = {
                            Icon(
                                folderIcon(folderKind),
                                contentDescription = null,
                                tint = folderTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "Tap anywhere above to change Department / Project / Folder",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. DUE DATE / HORIZON CARD
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDatePicker = true },
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "DUE DATE / REMINDER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                        )
                        Text(
                            text = if (bucket == DateBucket.NONE) "No due date — tap to set" else dateLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit date",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Editable Title
            OutlinedTextField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                label = { Text("Note Title") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Spoken Transcript
            if (entry.rawText.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "WHAT I HEARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(entry.rawText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (entry.reason.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Why here: ${entry.reason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Navigation & Confirm Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (reviewState.currentIndex > 0) {
                    IconButton(onClick = onPrevious) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous")
                    }
                }
                IconButton(onClick = { onDelete(entry.id) }) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedButton(
                    onClick = { showLocationPicker = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Move")
                }
                Button(
                    onClick = { onConfirmAndNext(entry, titleDraft) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isLast) "Confirm & Done" else "Looks Good →")
                }
            }
            if (reviewState.total > 1) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Close (already filed in your folders)")
                }
            }
        }
    }

    if (showLocationPicker) {
        LocationPickerSheet(
            departments = uiState.departments,
            projects = uiState.projects,
            folders = uiState.folders,
            initialDepartmentId = entry.departmentId,
            initialProjectId = entry.projectId,
            initialFolderId = entry.folderId,
            onSelect = { d, p, f -> onChangeLocation(entry, d, p, f) },
            onDismiss = { showLocationPicker = false }
        )
    }

    if (showDatePicker) {
        DateHorizonPickerSheet(
            currentBucket = bucket,
            currentDueMillis = entry.dueAtMillis,
            defaultReminderHour = uiState.settings.defaultReminderHour,
            weekEndDay = uiState.settings.weekEndDay,
            onSelect = { b, dt -> onChangeDueDate(entry, b, dt) },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun VisualHierarchyRow(
    label: String,
    value: String,
    accentColor: Color,
    bgColor: Color,
    leading: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
