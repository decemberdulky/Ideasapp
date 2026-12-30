package com.ideasapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.brain.BrainResponseParser
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.notifications.NotificationHelper
import com.ideasapp.ui.components.DateHorizonPickerSheet
import com.ideasapp.ui.screens.AIBrainScreen
import com.ideasapp.ui.screens.BrowseScreen
import com.ideasapp.ui.screens.CaptureScreen
import com.ideasapp.ui.screens.EntryDetailSheet
import com.ideasapp.ui.screens.ReviewWizardSheet
import com.ideasapp.ui.screens.ScheduleScreen
import com.ideasapp.ui.screens.SettingsScreen
import com.ideasapp.ui.theme.IdeasappTheme
import com.ideasapp.ui.viewmodel.MainViewModel

enum class AppTab(val label: String, val icon: ImageVector) {
    CAPTURE("Capture", Icons.Rounded.Mic),
    SCHEDULE("Schedule", Icons.Rounded.CalendarMonth),
    BROWSE("Browse", Icons.Rounded.FolderCopy),
    BRAIN("AI Brain", Icons.Rounded.Psychology),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as IdeasApplication
        MainViewModel.Factory(this, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        setContent {
            IdeasappTheme {
                val context = LocalContext.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
                val captureInput by viewModel.captureInput.collectAsStateWithLifecycle()
                val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
                val isStudying by viewModel.isStudying.collectAsStateWithLifecycle()
                val processingMessage by viewModel.processingMessage.collectAsStateWithLifecycle()
                val reviewState by viewModel.reviewState.collectAsStateWithLifecycle()
                val selectedEntryId by viewModel.selectedEntryId.collectAsStateWithLifecycle()
                val geminiTestStatus by viewModel.geminiTestStatus.collectAsStateWithLifecycle()
                val backupExportText by viewModel.backupExportText.collectAsStateWithLifecycle()

                var activeTab by remember { mutableStateOf(AppTab.CAPTURE) }
                var quickDateEntry by remember { mutableStateOf<EntryEntity?>(null) }
                val snackbarHostState = remember { SnackbarHostState() }

                val audioPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        viewModel.startVoiceCapture()
                    }
                }

                val notifPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        val result = snackbarHostState.showSnackbar(
                            message = event.message,
                            actionLabel = if (event.undoEntryId != null) "Undo" else null,
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed && event.undoEntryId != null) {
                            viewModel.deleteEntry(event.undoEntryId)
                        }
                    }
                }

                val unansweredCount = uiState.insightReports.firstOrNull()?.let { report ->
                    BrainResponseParser.decodeQuestions(report.questionsJson).count { !it.answered }
                } ?: 0

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            AppTab.entries.forEach { tab ->
                                val showBadge = tab == AppTab.BRAIN && unansweredCount > 0
                                NavigationBarItem(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        if (showBadge) {
                                            BadgedBox(badge = { Badge { Text("$unansweredCount") } }) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (activeTab) {
                            AppTab.CAPTURE -> CaptureScreen(
                                uiState = uiState,
                                voiceState = voiceState,
                                inputText = captureInput,
                                isProcessing = isProcessing,
                                processingMessage = processingMessage,
                                onInputChange = viewModel::updateCaptureInput,
                                onStartRecording = {
                                    val hasAudio = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasAudio) viewModel.startVoiceCapture()
                                    else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onFinishRecording = viewModel::finishVoiceCaptureAndProcess,
                                onCancelRecording = viewModel::cancelVoiceCapture,
                                onProcessText = { viewModel.processTextAndAutoFile() },
                                onSaveApiKeyInline = viewModel::saveGeminiApiKey,
                                onOpenSettings = { activeTab = AppTab.SETTINGS },
                                onOpenBrain = { activeTab = AppTab.BRAIN },
                                onEntryClick = { viewModel.openEntry(it.id) },
                                onToggleEntryDone = viewModel::toggleEntryDone,
                                onQuickDateChange = { quickDateEntry = it }
                            )

                            AppTab.SCHEDULE -> ScheduleScreen(
                                uiState = uiState,
                                onEntryClick = { viewModel.openEntry(it.id) },
                                onToggleEntryDone = viewModel::toggleEntryDone,
                                onDateClick = { quickDateEntry = it }
                            )

                            AppTab.BROWSE -> BrowseScreen(
                                uiState = uiState,
                                onEntryClick = { viewModel.openEntry(it.id) },
                                onToggleEntryDone = viewModel::toggleEntryDone,
                                onDateClick = { quickDateEntry = it },
                                onAddDepartment = viewModel::addDepartment,
                                onUpdateDepartment = viewModel::updateDepartment,
                                onDeleteDepartment = viewModel::deleteDepartment,
                                onAddProject = viewModel::addProject,
                                onUpdateProject = viewModel::updateProject,
                                onDeleteProject = viewModel::deleteProject,
                                onAddFolder = viewModel::addFolder,
                                onUpdateFolder = viewModel::updateFolder,
                                onDeleteFolder = viewModel::deleteFolder
                            )

                            AppTab.BRAIN -> AIBrainScreen(
                                uiState = uiState,
                                isStudying = isStudying,
                                onRunStudyNow = viewModel::runBrainStudyNow,
                                onAnswerQuestion = viewModel::answerBrainQuestion,
                                onApplySuggestion = viewModel::applyBrainSuggestion,
                                onAddManualRule = viewModel::addManualRule,
                                onDeleteFact = viewModel::deleteMemoryFact
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                geminiTestStatus = geminiTestStatus,
                                backupExportText = backupExportText,
                                onSetLocale = viewModel::setEnglishLocale,
                                onSetOfflineOnly = viewModel::setOfflineOnly,
                                onSetGeminiModel = viewModel::setGeminiModel,
                                onSetConfidenceThreshold = viewModel::setConfidenceThreshold,
                                onSaveApiKey = viewModel::saveGeminiApiKey,
                                onClearApiKey = viewModel::clearGeminiApiKey,
                                onTestGemini = viewModel::testGeminiConnection,
                                onSetReminderHour = viewModel::setDefaultReminderHour,
                                onSetWeekEndDay = viewModel::setWeekEndDay,
                                onSetLaterDefaultBucket = viewModel::setLaterDefaultBucket,
                                onSetDailyDigestEnabled = viewModel::setDailyDigestEnabled,
                                onSetAutoBrainStudyEnabled = viewModel::setAutoBrainStudyEnabled,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onExportBackup = viewModel::exportBackup,
                                onClearBackupExport = viewModel::clearBackupExport,
                                onImportBackup = viewModel::importBackup
                            )
                        }
                    }
                }

                // Step-by-step Visual Review Wizard (pops up right after auto-filing!)
                if (reviewState.isActive) {
                    val reviewEntry = uiState.entries.firstOrNull { it.id == reviewState.currentEntryId }
                    if (reviewEntry != null) {
                        ReviewWizardSheet(
                            reviewState = reviewState,
                            entry = reviewEntry,
                            uiState = uiState,
                            onConfirmAndNext = viewModel::confirmCurrentReviewItem,
                            onPrevious = viewModel::reviewPrevious,
                            onChangeLocation = { entry, d, p, f ->
                                viewModel.updateEntryLocationAndConfirm(entry, d, p, f, keepInReview = true)
                            },
                            onChangeDueDate = { entry, bucket, dt ->
                                viewModel.updateEntryDueDate(entry, bucket, dt, reminderEnabled = bucket != DateBucket.NONE)
                            },
                            onDelete = viewModel::deleteEntryFromReview,
                            onDismiss = viewModel::dismissReview
                        )
                    }
                }

                // Entry editor sheet
                val activeEntry = uiState.entries.firstOrNull { it.id == selectedEntryId }
                if (activeEntry != null) {
                    EntryDetailSheet(
                        entry = activeEntry,
                        uiState = uiState,
                        isAnalyzing = isProcessing,
                        onSave = viewModel::saveEntryEdits,
                        onDelete = viewModel::deleteEntry,
                        onResortWithGemini = viewModel::resortEntryWithGemini,
                        onDismiss = { viewModel.openEntry(null) }
                    )
                }

                // Quick Date Horizon picker sheet from any card
                quickDateEntry?.let { entry ->
                    DateHorizonPickerSheet(
                        currentBucket = DateBucket.fromString(entry.dateBucket),
                        currentDueMillis = entry.dueAtMillis,
                        defaultReminderHour = uiState.settings.defaultReminderHour,
                        weekEndDay = uiState.settings.weekEndDay,
                        onSelect = { bucket, exactDt ->
                            viewModel.updateEntryDueDate(
                                entry = entry,
                                bucket = bucket,
                                exactDateTime = exactDt,
                                reminderEnabled = bucket != DateBucket.NONE
                            )
                        },
                        onDismiss = { quickDateEntry = null }
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (viewModel.voiceState.value.isListening) {
            viewModel.cancelVoiceCapture()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val entryId = intent?.getStringExtra(NotificationHelper.EXTRA_ENTRY_ID)
        if (!entryId.isNullOrBlank()) {
            viewModel.openEntry(entryId)
        }
    }
}
