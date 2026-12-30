package com.ideasapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.EnglishLocale
import com.ideasapp.domain.model.GeminiModel
import com.ideasapp.domain.model.WeekEndDay
import com.ideasapp.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    geminiTestStatus: String?,
    backupExportText: String?,
    onSetLocale: (EnglishLocale) -> Unit,
    onSetOfflineOnly: (Boolean) -> Unit,
    onSetGeminiModel: (GeminiModel) -> Unit,
    onSetConfidenceThreshold: (Float) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestGemini: () -> Unit,
    onSetReminderHour: (Int) -> Unit,
    onSetWeekEndDay: (WeekEndDay) -> Unit,
    onSetLaterDefaultBucket: (DateBucket) -> Unit,
    onSetDailyDigestEnabled: (Boolean) -> Unit,
    onSetAutoBrainStudyEnabled: (Boolean) -> Unit = {},
    onSendTestNotification: () -> Unit,
    onExportBackup: () -> Unit,
    onClearBackupExport: () -> Unit,
    onImportBackup: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    var apiKeyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Personal offline-first setup with optional Gemini API",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // English Voice Locale
        item {
            SettingsCard(title = "English Voice Input", icon = Icons.Rounded.RecordVoiceOver) {
                Text(
                    "Ideasapp processes instructions in English only. Choose your preferred accent:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EnglishLocale.entries.forEach { loc ->
                        FilterChip(
                            selected = settings.englishLocale == loc,
                            onClick = { onSetLocale(loc) },
                            label = { Text(loc.displayName) }
                        )
                    }
                }
            }
        }

        // Optional Gemini API
        item {
            SettingsCard(title = "Optional Gemini API (BYO Key)", icon = Icons.Rounded.AutoAwesome) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline-Only Mode", fontWeight = FontWeight.Medium)
                        Text(
                            if (settings.offlineOnly) "ON — never calls Gemini API" else "OFF (default) — direct Gemini AI audio & auto-sorting",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.offlineOnly, onCheckedChange = onSetOfflineOnly)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        if (uiState.hasGeminiKey) "API key saved encrypted on this device" else "No API key stored (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.hasGeminiKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text(if (uiState.hasGeminiKey) "Replace Gemini API Key" else "Paste Gemini API Key") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveApiKey(apiKeyDraft)
                            apiKeyDraft = ""
                        },
                        enabled = apiKeyDraft.isNotBlank()
                    ) { Text("Save Key") }
                    OutlinedButton(
                        onClick = onTestGemini,
                        enabled = uiState.hasGeminiKey
                    ) { Text("Test") }
                    if (uiState.hasGeminiKey) {
                        TextButton(onClick = onClearApiKey) { Text("Remove") }
                    }
                }
                if (geminiTestStatus != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(geminiTestStatus, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Gemini Model", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GeminiModel.entries.forEach { model ->
                        FilterChip(
                            selected = settings.geminiModel == model,
                            onClick = { onSetGeminiModel(model) },
                            label = { Text(model.displayName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Fallback Threshold: ${(settings.confidenceThreshold * 100).roundToInt()}% (call AI only below this)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = settings.confidenceThreshold,
                    onValueChange = onSetConfidenceThreshold,
                    valueRange = 0.45f..0.90f
                )
                Text(
                    "API calls this month (${settings.apiUsageMonthKey}): ${settings.apiCallsThisMonth}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily AI Brain Study", fontWeight = FontWeight.Medium)
                        Text(
                            "Automatically studies new notes every evening (1 request/day)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.autoBrainStudyEnabled, onCheckedChange = onSetAutoBrainStudyEnabled)
                }
            }
        }

        // Due Dates & Local Notifications
        item {
            SettingsCard(title = "Due Dates & Local Notifications", icon = Icons.Rounded.NotificationsActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Morning Digest", fontWeight = FontWeight.Medium)
                        Text(
                            "One morning summary of Overdue, Today & This Week items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.dailyDigestEnabled, onCheckedChange = onSetDailyDigestEnabled)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Default Reminder Time", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 8, 9, 10, 12, 18).forEach { hr ->
                        val label = if (hr < 12) "$hr AM" else if (hr == 12) "12 PM" else "${hr - 12} PM"
                        FilterChip(
                            selected = settings.defaultReminderHour == hr,
                            onClick = { onSetReminderHour(hr) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("\"This Week\" Ends On", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeekEndDay.entries.forEach { day ->
                        FilterChip(
                            selected = settings.weekEndDay == day,
                            onClick = { onSetWeekEndDay(day) },
                            label = { Text(day.displayName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Default Horizon for \"Later\" Items", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(DateBucket.NONE, DateBucket.NEXT_QUARTER, DateBucket.AFTER_NEXT_QUARTER).forEach { b ->
                        FilterChip(
                            selected = settings.laterDefaultBucket == b,
                            onClick = { onSetLaterDefaultBucket(b) },
                            label = { Text(b.displayName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(onClick = onSendTestNotification, modifier = Modifier.fillMaxWidth()) {
                    Text("Send Test Notification")
                }
            }
        }

        // Local Backup
        item {
            SettingsCard(title = "Local Backup (JSON)", icon = Icons.Rounded.Backup) {
                Text(
                    "Export or restore all Departments, Projects, Folders, and Entries locally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onExportBackup, modifier = Modifier.weight(1f)) { Text("Export JSON") }
                    OutlinedButton(onClick = { showImportDialog = true }, modifier = Modifier.weight(1f)) { Text("Import JSON") }
                }
            }
        }

        // Security & Privacy Posture Card
        item {
            SettingsCard(title = "Security & Privacy (OWASP MASVS)", icon = Icons.Rounded.Security) {
                SecurityCheckRow("HTTPS / TLS only (cleartext HTTP blocked)")
                SecurityCheckRow("Private receivers isolated (no spoofing)")
                SecurityCheckRow("Gemini API key encrypted (Android Keystore)")
                SecurityCheckRow("Cloud auto-backup disabled (local-only DB)")
                SecurityCheckRow("Mic auto-stops when app moves to background")
                SecurityCheckRow("Zero tracking, ads, or third-party servers")
            }
        }

        item {
            Text(
                "CAPTURE-RK v1.3.0 · Personal Hardened Build",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }

    if (backupExportText != null) {
        AlertDialog(
            onDismissRequest = onClearBackupExport,
            title = { Text("Exported Backup JSON") },
            text = {
                OutlinedTextField(
                    value = backupExportText,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(backupExportText))
                    onClearBackupExport()
                }) { Text("Copy & Close") }
            },
            dismissButton = {
                TextButton(onClick = onClearBackupExport) { Text("Close") }
            }
        )
    }

    if (showImportDialog) {
        var jsonDraft by remember { mutableStateOf("") }
        var replaceAll by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Backup JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonDraft,
                        onValueChange = { jsonDraft = it },
                        placeholder = { Text("Paste exported JSON here…") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = replaceAll, onCheckedChange = { replaceAll = it })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Replace existing data", style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportBackup(jsonDraft, replaceAll)
                        showImportDialog = false
                    },
                    enabled = jsonDraft.isNotBlank()
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SecurityCheckRow(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "✓",
            color = com.ideasapp.ui.theme.IdeasColors.ActionsEmerald,
            fontWeight = FontWeight.Bold
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
