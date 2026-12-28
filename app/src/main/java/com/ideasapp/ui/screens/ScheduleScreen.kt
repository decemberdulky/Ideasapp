package com.ideasapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.ScheduleFilter
import com.ideasapp.ui.components.EntryCard
import com.ideasapp.ui.viewmodel.MainUiState

@Composable
fun ScheduleScreen(
    uiState: MainUiState,
    onEntryClick: (EntryEntity) -> Unit,
    onToggleEntryDone: (EntryEntity) -> Unit,
    onDateClick: (EntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(ScheduleFilter.ALL) }
    var showCompleted by remember { mutableStateOf(false) }

    val baseEntries = uiState.entries.filter {
        val status = EntryStatus.fromString(it.status)
        status != EntryStatus.ARCHIVED && (showCompleted || status == EntryStatus.OPEN)
    }

    val filtered = baseEntries
        .filter { entry ->
            DateHorizonResolver.matchesScheduleFilter(
                filter = activeFilter,
                status = EntryStatus.fromString(entry.status),
                bucket = DateBucket.fromString(entry.dateBucket),
                dueAtMillis = entry.dueAtMillis
            )
        }
        .sortedWith(
            compareBy<EntryEntity>(
                { EntryStatus.fromString(it.status) == EntryStatus.DONE },
                { it.dueAtMillis ?: Long.MAX_VALUE },
                { -it.createdAt }
            )
        )

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Schedule", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "All Ideas, Actions, To-Dos & Later with Due Dates",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = showCompleted,
                    onClick = { showCompleted = !showCompleted },
                    label = { Text(if (showCompleted) "Hide Done" else "Show Done") }
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ScheduleFilter.entries) { filter ->
                val count = baseEntries.count { entry ->
                    DateHorizonResolver.matchesScheduleFilter(
                        filter = filter,
                        status = EntryStatus.fromString(entry.status),
                        bucket = DateBucket.fromString(entry.dateBucket),
                        dueAtMillis = entry.dueAtMillis
                    )
                }
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = {
                        Text("${filter.displayName} ($count)")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Column headers emphasizing the Date Column
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "ITEM & LOCATION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Text(
                "DUE DATE / HORIZON",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Nothing in ${activeFilter.displayName}", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Capture an Idea, Action, or To-Do with a date or horizon like \"this week\", \"next quarter\", or \"after next quarter\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    EntryCard(
                        entry = entry,
                        locationLabel = uiState.locationLabel(entry),
                        folderLabel = uiState.folderName(entry.folderId) ?: uiState.folderKind(entry).displayName,
                        folderKind = uiState.folderKind(entry),
                        onToggleDone = { onToggleEntryDone(entry) },
                        onClick = { onEntryClick(entry) },
                        onDateClick = { onDateClick(entry) },
                        showDateColumnStyle = true
                    )
                }
            }
        }
    }
}
