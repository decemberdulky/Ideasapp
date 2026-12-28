package com.ideasapp.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.ui.components.EntryCard
import com.ideasapp.ui.components.folderIcon
import com.ideasapp.ui.theme.IdeasColors
import com.ideasapp.ui.viewmodel.MainUiState

@Composable
fun BrowseScreen(
    uiState: MainUiState,
    onEntryClick: (EntryEntity) -> Unit,
    onToggleEntryDone: (EntryEntity) -> Unit,
    onDateClick: (EntryEntity) -> Unit,
    onAddDepartment: (String, String, String) -> Unit,
    onUpdateDepartment: (DepartmentEntity) -> Unit,
    onDeleteDepartment: (DepartmentEntity) -> Unit,
    onAddProject: (String, String, String) -> Unit,
    onUpdateProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onAddFolder: (String, String, String) -> Unit,
    onUpdateFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDeptId by remember { mutableStateOf<String?>(null) }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }

    var showAddDeptDialog by remember { mutableStateOf(false) }
    var editingDept by remember { mutableStateOf<DepartmentEntity?>(null) }
    var showAddProjDialog by remember { mutableStateOf(false) }
    var editingProj by remember { mutableStateOf<ProjectEntity?>(null) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<FolderEntity?>(null) }

    val selectedDept = uiState.departments.firstOrNull { it.id == selectedDeptId }
    val selectedProj = uiState.projects.firstOrNull { it.id == selectedProjectId }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Back navigation for Dept -> Project -> Folder drill-down
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (selectedDept != null) {
                        IconButton(onClick = {
                            if (selectedProj != null) {
                                selectedProjectId = null
                                selectedFolderId = null
                            } else {
                                selectedDeptId = null
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = when {
                                selectedProj != null -> selectedProj.name
                                selectedDept != null -> selectedDept.name
                                else -> "Departments"
                            },
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = when {
                                selectedProj != null -> "${selectedDept?.name ?: ""} › Folder Labels"
                                selectedDept != null -> "Projects under ${selectedDept.name}"
                                else -> "Department › Project › Folder"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        when {
                            selectedProj != null -> showAddFolderDialog = true
                            selectedDept != null -> showAddProjDialog = true
                            else -> showAddDeptDialog = true
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        when {
                            selectedProj != null -> "Folder"
                            selectedDept != null -> "Project"
                            else -> "Dept"
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search ideas, actions, to-dos…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }

        // Global search results if query non-empty
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            val matches = uiState.entries.filter {
                it.title.lowercase().contains(q) ||
                    it.body.lowercase().contains(q) ||
                    it.rawText.lowercase().contains(q) ||
                    uiState.locationLabel(it).lowercase().contains(q)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (matches.isEmpty()) {
                    item {
                        Text(
                            "No matches found for \"$searchQuery\".",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(matches, key = { it.id }) { entry ->
                        EntryCard(
                            entry = entry,
                            locationLabel = uiState.locationLabel(entry),
                            folderLabel = uiState.folderName(entry.folderId) ?: uiState.folderKind(entry).displayName,
                            folderKind = uiState.folderKind(entry),
                            onToggleDone = { onToggleEntryDone(entry) },
                            onClick = { onEntryClick(entry) },
                            onDateClick = { onDateClick(entry) }
                        )
                    }
                }
            }
            return@Column
        }

        when {
            // Level 1: Departments
            selectedDept == null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.departments, key = { it.id }) { dept ->
                        val projCount = uiState.projects.count { it.departmentId == dept.id && !it.archived }
                        val openCount = uiState.entries.count {
                            it.departmentId == dept.id && EntryStatus.fromString(it.status) == EntryStatus.OPEN
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { selectedDeptId = dept.id },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(IdeasColors.parseHexOrDefault(dept.colorHex))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dept.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "$projCount projects · $openCount open items",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (dept.keywordsCsv.isNotBlank()) {
                                        Text(
                                            "Keywords: ${dept.keywordsCsv.replace(",", ", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                }
                                IconButton(onClick = { editingDept = dept }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit department", modifier = Modifier.size(18.dp))
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                }
            }

            // Level 2: Projects under selected Department
            selectedProj == null -> {
                val projects = uiState.projects.filter { it.departmentId == selectedDept.id && !it.archived }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (projects.isEmpty()) {
                        item {
                            Text(
                                "No projects under ${selectedDept.name} yet. Tap + Project to create one with Ideas, Actions, To-Dos & Later folders.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(projects, key = { it.id }) { proj ->
                            val folderCount = uiState.folders.count { it.projectId == proj.id }
                            val openCount = uiState.entries.count {
                                it.projectId == proj.id && EntryStatus.fromString(it.status) == EntryStatus.OPEN
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        selectedProjectId = proj.id
                                        selectedFolderId = null
                                    },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = IdeasColors.parseHexOrDefault(selectedDept.colorHex),
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "$folderCount folders · $openCount open items",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (proj.keywordsCsv.isNotBlank()) {
                                            Text(
                                                "Keywords: ${proj.keywordsCsv.replace(",", ", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    IconButton(onClick = { editingProj = proj }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit project", modifier = Modifier.size(18.dp))
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }

            // Level 3: Folders (Ideas, Actions, To-Dos, Later, Custom) inside selected Project
            else -> {
                val projFolders = uiState.folders.filter { it.projectId == selectedProj.id }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val allCount = uiState.entries.count { it.projectId == selectedProj.id }
                        FilterChip(
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null },
                            label = { Text("All ($allCount)") }
                        )
                    }
                    items(projFolders, key = { it.id }) { folder ->
                        val count = uiState.entries.count { it.folderId == folder.id }
                        FilterChip(
                            selected = selectedFolderId == folder.id,
                            onClick = { selectedFolderId = folder.id },
                            leadingIcon = {
                                Icon(
                                    folderIcon(FolderKind.fromString(folder.kind)),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = IdeasColors.folderTint(FolderKind.fromString(folder.kind))
                                )
                            },
                            label = { Text("${folder.name} ($count)") }
                        )
                    }
                }

                // Edit button for currently selected folder
                val currentFolder = projFolders.firstOrNull { it.id == selectedFolderId }
                if (currentFolder != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (currentFolder.keywordsCsv.isNotBlank()) {
                                "Keywords: ${currentFolder.keywordsCsv.replace(",", ", ")}"
                            } else "Custom folder",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { editingFolder = currentFolder }) {
                            Text("Edit Folder")
                        }
                    }
                }

                val projEntries = uiState.entries.filter {
                    it.projectId == selectedProj.id &&
                        (selectedFolderId == null || it.folderId == selectedFolderId)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (projEntries.isEmpty()) {
                        item {
                            Text(
                                "No entries in this folder yet. Capture an idea, action, to-do, or thought!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(projEntries, key = { it.id }) { entry ->
                            EntryCard(
                                entry = entry,
                                locationLabel = uiState.locationLabel(entry),
                                folderLabel = uiState.folderName(entry.folderId) ?: uiState.folderKind(entry).displayName,
                                folderKind = uiState.folderKind(entry),
                                onToggleDone = { onToggleEntryDone(entry) },
                                onClick = { onEntryClick(entry) },
                                onDateClick = { onDateClick(entry) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDeptDialog) {
        TaxonomyEditDialog(
            title = "New Department",
            initialName = "",
            initialKeywords = "",
            onSave = { name, kw -> onAddDepartment(name, kw, "#4F46E5"); showAddDeptDialog = false },
            onDelete = null,
            onDismiss = { showAddDeptDialog = false }
        )
    }

    editingDept?.let { dept ->
        TaxonomyEditDialog(
            title = "Edit Department",
            initialName = dept.name,
            initialKeywords = dept.keywordsCsv,
            onSave = { name, kw -> onUpdateDepartment(dept.copy(name = name, keywordsCsv = kw)); editingDept = null },
            onDelete = {
                onDeleteDepartment(dept)
                if (selectedDeptId == dept.id) { selectedDeptId = null; selectedProjectId = null }
                editingDept = null
            },
            onDismiss = { editingDept = null }
        )
    }

    if (showAddProjDialog && selectedDept != null) {
        TaxonomyEditDialog(
            title = "New Project in ${selectedDept.name}",
            helperText = "Automatically creates Ideas, Actions, To-Dos & Later folders inside this project.",
            initialName = "",
            initialKeywords = "",
            onSave = { name, kw -> onAddProject(selectedDept.id, name, kw); showAddProjDialog = false },
            onDelete = null,
            onDismiss = { showAddProjDialog = false }
        )
    }

    editingProj?.let { proj ->
        TaxonomyEditDialog(
            title = "Edit Project",
            initialName = proj.name,
            initialKeywords = proj.keywordsCsv,
            onSave = { name, kw -> onUpdateProject(proj.copy(name = name, keywordsCsv = kw)); editingProj = null },
            onDelete = {
                onDeleteProject(proj)
                if (selectedProjectId == proj.id) { selectedProjectId = null; selectedFolderId = null }
                editingProj = null
            },
            onDismiss = { editingProj = null }
        )
    }

    if (showAddFolderDialog && selectedProj != null) {
        TaxonomyEditDialog(
            title = "New Folder in ${selectedProj.name}",
            helperText = "Add a custom label folder (e.g., Thoughts, Research, Meetings).",
            initialName = "",
            initialKeywords = "",
            onSave = { name, kw -> onAddFolder(selectedProj.id, name, kw); showAddFolderDialog = false },
            onDelete = null,
            onDismiss = { showAddFolderDialog = false }
        )
    }

    editingFolder?.let { folder ->
        TaxonomyEditDialog(
            title = "Edit Folder",
            initialName = folder.name,
            initialKeywords = folder.keywordsCsv,
            onSave = { name, kw -> onUpdateFolder(folder.copy(name = name, keywordsCsv = kw)); editingFolder = null },
            onDelete = {
                onDeleteFolder(folder)
                if (selectedFolderId == folder.id) selectedFolderId = null
                editingFolder = null
            },
            onDismiss = { editingFolder = null }
        )
    }
}

@Composable
private fun TaxonomyEditDialog(
    title: String,
    helperText: String? = null,
    initialName: String,
    initialKeywords: String,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var keywords by remember { mutableStateOf(initialKeywords) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (helperText != null) {
                    Text(helperText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Keywords (comma-separated)") },
                    placeholder = { Text("e.g. client,invoice,billing") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), keywords) },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
