package com.ideasapp.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.WeekEndDay
import com.ideasapp.ui.theme.IdeasColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

fun folderIcon(kind: FolderKind): ImageVector = when (kind) {
    FolderKind.IDEAS -> Icons.Rounded.Lightbulb
    FolderKind.ACTIONS -> Icons.Rounded.TaskAlt
    FolderKind.TODOS -> Icons.Rounded.Checklist
    FolderKind.LATER -> Icons.Rounded.Schedule
    FolderKind.CUSTOM -> Icons.Rounded.Folder
}

@Composable
fun FolderBadge(
    label: String,
    kind: FolderKind,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val tint = IdeasColors.folderTint(kind)
    val bg = IdeasColors.folderBackground(kind, dark)

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = folderIcon(kind),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DateHorizonBadge(
    bucket: DateBucket,
    dueAtMillis: Long?,
    isOverdue: Boolean = false,
    reminderEnabled: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val text = DateHorizonResolver.formatDateBadge(bucket, dueAtMillis)
    val (bg, fg) = when {
        isOverdue -> (if (dark) Color(0xFF4C0519) else IdeasColors.OverdueRoseBg) to IdeasColors.OverdueRose
        bucket == DateBucket.NONE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        bucket == DateBucket.TODAY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (reminderEnabled && bucket != DateBucket.NONE) {
                    Icons.Rounded.NotificationsActive
                } else {
                    Icons.Rounded.CalendarMonth
                },
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isOverdue) "Overdue · $text" else text,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EntryCard(
    entry: EntryEntity,
    locationLabel: String,
    folderLabel: String,
    folderKind: FolderKind,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    onDateClick: () -> Unit,
    showDateColumnStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDone = EntryStatus.fromString(entry.status) == EntryStatus.DONE
    val bucket = DateBucket.fromString(entry.dateBucket)
    val overdue = DateHorizonResolver.isOverdue(EntryStatus.fromString(entry.status), entry.dueAtMillis)
    val accentColor = when {
        isDone -> IdeasColors.ActionsEmerald.copy(alpha = 0.45f)
        overdue -> IdeasColors.OverdueRose
        else -> IdeasColors.folderTint(folderKind)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = if (isDone) 0.dp else 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (overdue && !isDone) IdeasColors.OverdueRose.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(64.dp)
                    .padding(vertical = 10.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(accentColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
            IconButton(
                onClick = onToggleDone,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isDone) "Mark open" else "Mark done",
                    tint = if (isDone) IdeasColors.ActionsEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = locationLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FolderBadge(label = folderLabel, kind = folderKind)
                    if (!showDateColumnStyle) {
                        DateHorizonBadge(
                            bucket = bucket,
                            dueAtMillis = entry.dueAtMillis,
                            isOverdue = overdue,
                            reminderEnabled = entry.reminderEnabled,
                            onClick = onDateClick
                        )
                    }
                    if (entry.classifierTier == "GEMINI") {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Sorted by Gemini AI",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (showDateColumnStyle) {
                Spacer(modifier = Modifier.width(8.dp))
                DateHorizonBadge(
                    bucket = bucket,
                    dueAtMillis = entry.dueAtMillis,
                    isOverdue = overdue,
                    reminderEnabled = entry.reminderEnabled,
                    onClick = onDateClick,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DateHorizonPickerSheet(
    currentBucket: DateBucket,
    currentDueMillis: Long?,
    defaultReminderHour: Int = 9,
    weekEndDay: WeekEndDay = WeekEndDay.SUNDAY,
    onSelect: (DateBucket, LocalDateTime?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun openExactDateTimePicker() {
        val initial = currentDueMillis?.let { DateHorizonResolver.toLocalDateTime(it) }
            ?: LocalDateTime.now().plusDays(1).withHour(defaultReminderHour).withMinute(0)
        DatePickerDialog(
            context,
            { _, year, monthZeroBased, dayOfMonth ->
                val pickedDate = LocalDate.of(year, monthZeroBased + 1, dayOfMonth)
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        onSelect(DateBucket.EXACT, pickedDate.atTime(LocalTime.of(hourOfDay, minute)))
                        onDismiss()
                    },
                    initial.hour,
                    initial.minute,
                    false
                ).show()
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        ).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Due Date & Horizon", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            Text(
                "Choose a specific date or a time horizon bucket for local reminder notifications.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateBucket.quickPickerOrder.filter { it != DateBucket.EXACT && it != DateBucket.NONE }.forEach { bucket ->
                    val previewMillis = DateHorizonResolver.resolveDueAtMillis(
                        bucket = bucket,
                        defaultReminderHour = defaultReminderHour,
                        weekEndDay = weekEndDay
                    )
                    val label = DateHorizonResolver.formatDateBadge(bucket, previewMillis)
                    FilterChip(
                        selected = currentBucket == bucket,
                        onClick = {
                            onSelect(bucket, null)
                            onDismiss()
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSelect(DateBucket.NONE, null)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("No Date")
                }
                Button(
                    onClick = { openExactDateTimePicker() },
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Exact Date & Time")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerSheet(
    departments: List<DepartmentEntity>,
    projects: List<ProjectEntity>,
    folders: List<FolderEntity>,
    initialDepartmentId: String?,
    initialProjectId: String?,
    initialFolderId: String?,
    onSelect: (departmentId: String, projectId: String, folderId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selDeptId by remember { mutableStateOf(initialDepartmentId ?: departments.firstOrNull()?.id) }
    val deptProjects = projects.filter { it.departmentId == selDeptId && !it.archived }
    var selProjId by remember {
        mutableStateOf(
            initialProjectId?.takeIf { id -> deptProjects.any { it.id == id } }
                ?: deptProjects.firstOrNull()?.id
        )
    }
    val projFolders = folders.filter { it.projectId == selProjId }
    var selFolderId by remember {
        mutableStateOf(
            initialFolderId?.takeIf { id -> projFolders.any { it.id == id } }
                ?: projFolders.firstOrNull()?.id
        )
    }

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
            Text("Move to Department › Project › Folder", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(14.dp))

            Text("1. Department", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            departments.forEach { dept ->
                val selected = dept.id == selDeptId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable {
                            selDeptId = dept.id
                            val nextProjs = projects.filter { it.departmentId == dept.id && !it.archived }
                            selProjId = nextProjs.firstOrNull()?.id
                            selFolderId = selProjId?.let { pid -> folders.firstOrNull { it.projectId == pid }?.id }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(IdeasColors.parseHexOrDefault(dept.colorHex))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        dept.name,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Text("2. Project", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            if (deptProjects.isEmpty()) {
                Text(
                    "No projects in this department yet. Add one in the Browse tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                deptProjects.forEach { proj ->
                    val selected = proj.id == selProjId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable {
                                selProjId = proj.id
                                selFolderId = folders.firstOrNull { it.projectId == proj.id }?.id
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            proj.name,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Text("3. Folder Label", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                projFolders.take(4).forEach { folder ->
                    val selected = folder.id == selFolderId
                    FilterChip(
                        selected = selected,
                        onClick = { selFolderId = folder.id },
                        label = { Text(folder.name, maxLines = 1) }
                    )
                }
            }
            if (projFolders.size > 4) {
                Spacer(modifier = Modifier.height(4.dp))
                projFolders.drop(4).forEach { folder ->
                    FilterChip(
                        selected = folder.id == selFolderId,
                        onClick = { selFolderId = folder.id },
                        label = { Text(folder.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    val d = selDeptId
                    val p = selProjId
                    val f = selFolderId
                    if (d != null && p != null && f != null) {
                        onSelect(d, p, f)
                        onDismiss()
                    }
                },
                enabled = selDeptId != null && selProjId != null && selFolderId != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Confirm Location")
            }
        }
    }
}
