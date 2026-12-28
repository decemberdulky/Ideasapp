package com.ideasapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.ui.components.DateHorizonBadge
import com.ideasapp.ui.components.FolderBadge
import com.ideasapp.ui.components.LocationPickerSheet
import com.ideasapp.ui.viewmodel.MainUiState

@Composable
fun InboxScreen(
    uiState: MainUiState,
    isAnalyzing: Boolean,
    onEntryClick: (EntryEntity) -> Unit,
    onConfirmLocation: (EntryEntity, String?, String?, String?) -> Unit,
    onDateClick: (EntryEntity) -> Unit,
    onDelete: (String) -> Unit,
    onResortWithGemini: (EntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var movingEntry by remember { mutableStateOf<EntryEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Inbox", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Items needing quick confirmation or filing (${uiState.inboxEntries.size})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (uiState.inboxEntries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Inbox Zero!", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "All your ideas, actions, and to-dos are neatly filed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.inboxEntries, key = { it.id }) { entry ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onEntryClick(entry) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FolderBadge(
                                    label = uiState.folderName(entry.folderId) ?: uiState.folderKind(entry).displayName,
                                    kind = uiState.folderKind(entry)
                                )
                                DateHorizonBadge(
                                    bucket = DateBucket.fromString(entry.dateBucket),
                                    dueAtMillis = entry.dueAtMillis,
                                    reminderEnabled = entry.reminderEnabled,
                                    onClick = { onDateClick(entry) }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(entry.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                entry.rawText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Suggested: ${uiState.locationLabel(entry)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (entry.departmentId != null && entry.projectId != null && entry.folderId != null) {
                                    Button(
                                        onClick = {
                                            onConfirmLocation(entry, entry.departmentId, entry.projectId, entry.folderId)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Confirm")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { movingEntry = entry },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Move")
                                }
                                if (uiState.hasGeminiKey && !uiState.settings.offlineOnly) {
                                    IconButton(
                                        onClick = { onResortWithGemini(entry) },
                                        enabled = !isAnalyzing
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = "Smart Sort with Gemini AI",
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
                    }
                }
            }
        }
    }

    movingEntry?.let { entry ->
        LocationPickerSheet(
            departments = uiState.departments,
            projects = uiState.projects,
            folders = uiState.folders,
            initialDepartmentId = entry.departmentId,
            initialProjectId = entry.projectId,
            initialFolderId = entry.folderId,
            onSelect = { dId, pId, fId -> onConfirmLocation(entry, dId, pId, fId) },
            onDismiss = { movingEntry = null }
        )
    }
}
