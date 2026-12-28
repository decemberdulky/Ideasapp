package com.ideasapp.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ideasapp.data.AppContainer
import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.data.preferences.AppSettings
import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EnglishLocale
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.GeminiModel
import com.ideasapp.domain.model.ParsedDraftItem
import com.ideasapp.domain.model.TaxonomySnapshot
import com.ideasapp.domain.model.WeekEndDay
import com.ideasapp.notifications.DailyDigestWorker
import com.ideasapp.notifications.NotificationHelper
import com.ideasapp.speech.VoiceState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime

data class UiEvent(
    val message: String,
    val undoEntryId: String? = null
)

data class ReviewState(
    val entryIds: List<String> = emptyList(),
    val currentIndex: Int = 0
) {
    val isActive: Boolean get() = entryIds.isNotEmpty() && currentIndex in entryIds.indices
    val currentEntryId: String? get() = entryIds.getOrNull(currentIndex)
    val total: Int get() = entryIds.size
}

data class MainUiState(
    val departments: List<DepartmentEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val entries: List<EntryEntity> = emptyList(),
    val inboxEntries: List<EntryEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val hasGeminiKey: Boolean = false
) {
    fun departmentById(id: String?): DepartmentEntity? = departments.firstOrNull { it.id == id }
    fun departmentName(id: String?): String? = departmentById(id)?.name
    fun projectName(id: String?): String? = projects.firstOrNull { it.id == id }?.name
    fun folderById(id: String?): FolderEntity? = folders.firstOrNull { it.id == id }
    fun folderName(id: String?): String? = folderById(id)?.name
    fun folderKind(entry: EntryEntity): FolderKind {
        val f = folderById(entry.folderId)
        return if (f != null) FolderKind.fromString(f.kind) else FolderKind.fromString(entry.preferredFolderKind)
    }

    fun locationLabel(entry: EntryEntity): String {
        val parts = listOfNotNull(
            departmentName(entry.departmentId),
            projectName(entry.projectId),
            folderName(entry.folderId) ?: FolderKind.fromString(entry.preferredFolderKind).displayName
        )
        return if (parts.isEmpty()) "Unassigned" else parts.joinToString(" › ")
    }

    fun snapshot(): TaxonomySnapshot = TaxonomySnapshot(departments, projects, folders)
}

class MainViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val _hasGeminiKey = MutableStateFlow(container.apiKeyCipher.hasApiKey())
    val hasGeminiKey: StateFlow<Boolean> = _hasGeminiKey.asStateFlow()

    val voiceState: StateFlow<VoiceState> = container.voiceCaptureManager.state

    private val _captureInput = MutableStateFlow("")
    val captureInput: StateFlow<String> = _captureInput.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _processingMessage = MutableStateFlow("Processing with Gemini AI…")
    val processingMessage: StateFlow<String> = _processingMessage.asStateFlow()

    private val _reviewState = MutableStateFlow(ReviewState())
    val reviewState: StateFlow<ReviewState> = _reviewState.asStateFlow()

    private val _selectedEntryId = MutableStateFlow<String?>(null)
    val selectedEntryId: StateFlow<String?> = _selectedEntryId.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _geminiTestStatus = MutableStateFlow<String?>(null)
    val geminiTestStatus: StateFlow<String?> = _geminiTestStatus.asStateFlow()

    private val _backupExportText = MutableStateFlow<String?>(null)
    val backupExportText: StateFlow<String?> = _backupExportText.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        container.repository.observeDepartments(),
        container.repository.observeProjects(),
        container.repository.observeFolders(),
        container.repository.observeEntries(),
        combine(
            container.repository.observeInbox(),
            container.settingsStore.settingsFlow,
            _hasGeminiKey
        ) { inbox, settings, hasKey -> Triple(inbox, settings, hasKey) }
    ) { depts, projs, folders, entries, extra ->
        MainUiState(
            departments = depts,
            projects = projs,
            folders = folders,
            entries = entries,
            inboxEntries = extra.first,
            settings = extra.second,
            hasGeminiKey = extra.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(hasGeminiKey = container.apiKeyCipher.hasApiKey())
    )

    fun updateCaptureInput(text: String) {
        _captureInput.value = text
    }

    fun startVoiceCapture() {
        val current = uiState.value
        if (!current.hasGeminiKey) {
            _events.tryEmit(UiEvent("Paste your Google Gemini API key first to start AI voice capture."))
            return
        }
        if (current.settings.offlineOnly) {
            _events.tryEmit(UiEvent("Turn off Offline-Only Mode in Settings to use direct Gemini voice capture."))
            return
        }
        container.voiceCaptureManager.startRecording { audioFile ->
            processRecordedAudio(audioFile)
        }
    }

    fun finishVoiceCaptureAndProcess() {
        container.voiceCaptureManager.finishAndProcess()
    }

    fun cancelVoiceCapture() {
        container.voiceCaptureManager.cancelRecording()
    }

    fun clearVoiceError() {
        container.voiceCaptureManager.clearError()
    }

    private fun processRecordedAudio(audioFile: File) {
        viewModelScope.launch {
            _isProcessing.value = true
            _processingMessage.value = "Gemini AI is listening, sorting into Projects & Folders…"
            try {
                val taxonomy = container.repository.getTaxonomySnapshot()
                val result = container.orchestrator.classifyAudio(
                    audioFile = audioFile,
                    taxonomy = taxonomy
                )
                if (result.items.isEmpty()) {
                    _events.tryEmit(UiEvent(result.errorNote ?: "Could not understand the voice note. Please try again."))
                    return@launch
                }
                val savedIds = autoFileItems(result.items)
                if (savedIds.isNotEmpty()) {
                    _reviewState.value = ReviewState(entryIds = savedIds, currentIndex = 0)
                }
            } finally {
                runCatching { audioFile.delete() }
                _isProcessing.value = false
            }
        }
    }

    fun processTextAndAutoFile(text: String = _captureInput.value) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            _events.tryEmit(UiEvent("Speak a voice note or type something in English first."))
            return
        }
        viewModelScope.launch {
            _isProcessing.value = true
            _processingMessage.value = if (uiState.value.hasGeminiKey && !uiState.value.settings.offlineOnly) {
                "Gemini AI is categorizing your note…"
            } else {
                "Sorting locally…"
            }
            try {
                val taxonomy = container.repository.getTaxonomySnapshot()
                val result = container.orchestrator.classify(
                    rawInput = cleaned,
                    taxonomy = taxonomy,
                    forceGemini = false
                )
                if (result.errorNote != null) {
                    _events.tryEmit(UiEvent(result.errorNote))
                }
                val savedIds = autoFileItems(result.items, fallbackRawText = cleaned)
                _captureInput.value = ""
                if (savedIds.isNotEmpty()) {
                    _reviewState.value = ReviewState(entryIds = savedIds, currentIndex = 0)
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    /**
     * Automatically files each parsed item straight into its matched Department -> Project -> Folder
     * (creating any clearly named new Department / Project / Folder when Gemini suggests one),
     * schedules local due-date notifications, and returns the saved entry IDs for visual review.
     */
    private suspend fun autoFileItems(
        items: List<ParsedDraftItem>,
        fallbackRawText: String = ""
    ): List<String> {
        val savedIds = mutableListOf<String>()

        for (item in items) {
            val tax = container.repository.getTaxonomySnapshot()

            // 1. Resolve or create Department
            var deptId = item.departmentId
            if (deptId == null && !item.suggestedDepartmentName.isNullOrBlank()) {
                val existing = tax.departments.firstOrNull {
                    it.name.equals(item.suggestedDepartmentName.trim(), ignoreCase = true)
                }
                deptId = existing?.id ?: container.repository.addDepartment(
                    name = item.suggestedDepartmentName.trim(),
                    keywordsCsv = item.suggestedDepartmentName.trim().lowercase()
                ).id
            }

            // 2. Resolve or create Project under Department (auto-creates Ideas, Actions, To-Dos, Later folders!)
            var projId = item.projectId
            val desiredProjName = item.suggestedProjectName?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (deptId != null && projId == null) "General" else null
            if (projId == null && desiredProjName != null && deptId != null) {
                val refreshedForProj = container.repository.getTaxonomySnapshot()
                val existing = refreshedForProj.projects.firstOrNull {
                    it.departmentId == deptId && it.name.equals(desiredProjName, ignoreCase = true)
                }
                projId = existing?.id ?: container.repository.addProjectWithDefaultFolders(
                    departmentId = deptId,
                    name = desiredProjName,
                    keywordsCsv = desiredProjName.lowercase()
                ).id
            }

            // 3. Resolve or ensure Folder under Project
            var folderId = item.folderId
            if (folderId == null && projId != null) {
                folderId = if (!item.suggestedFolderName.isNullOrBlank()) {
                    val refreshed = container.repository.getTaxonomySnapshot()
                    refreshed.folders.firstOrNull {
                        it.projectId == projId && it.name.equals(item.suggestedFolderName.trim(), ignoreCase = true)
                    }?.id ?: container.repository.addFolder(
                        projectId = projId,
                        name = item.suggestedFolderName.trim(),
                        kind = FolderKind.CUSTOM,
                        keywordsCsv = item.suggestedFolderName.trim().lowercase()
                    ).id
                } else {
                    container.repository.ensureFolderForProject(projId, item.preferredFolderKind).id
                }
            }

            val completelyFiled = deptId != null && projId != null && folderId != null
            val raw = item.transcript.ifBlank { fallbackRawText.ifBlank { item.body } }
            val saved = container.repository.saveEntry(
                rawText = raw,
                title = item.title,
                body = item.body,
                departmentId = deptId,
                projectId = projId,
                folderId = folderId,
                preferredFolderKind = item.preferredFolderKind,
                dateBucket = item.dateBucket,
                dueAtMillis = item.dueAtMillis,
                reminderEnabled = item.dueAtMillis != null,
                classifierTier = item.classifierTier,
                confidence = item.confidence,
                reason = item.reason,
                // File straight into Department -> Project -> Folder; only truly unassigned items go to Inbox!
                needsReview = !completelyFiled
            )

            if (saved.reminderEnabled) {
                container.reminderScheduler.scheduleForEntry(saved)
            }
            savedIds.add(saved.id)
        }

        return savedIds
    }

    // Visual Review Wizard controls
    fun confirmCurrentReviewItem(entry: EntryEntity, updatedTitle: String) {
        viewModelScope.launch {
            val cleaned = entry.copy(
                title = updatedTitle.ifBlank { entry.title },
                needsReview = false
            )
            container.repository.updateEntry(cleaned)
            if (cleaned.departmentId != null && cleaned.projectId != null && cleaned.folderId != null) {
                container.repository.recordFeedback(
                    cleaned.rawText,
                    cleaned.departmentId,
                    cleaned.projectId,
                    cleaned.folderId
                )
            }
            advanceReviewOrClose()
        }
    }

    fun reviewPrevious() {
        val state = _reviewState.value
        if (state.currentIndex > 0) {
            _reviewState.value = state.copy(currentIndex = state.currentIndex - 1)
        }
    }

    fun advanceReviewOrClose() {
        val state = _reviewState.value
        if (state.currentIndex + 1 < state.entryIds.size) {
            _reviewState.value = state.copy(currentIndex = state.currentIndex + 1)
        } else {
            _reviewState.value = ReviewState()
            _events.tryEmit(UiEvent("Review complete! All items filed."))
        }
    }

    fun dismissReview() {
        _reviewState.value = ReviewState()
    }

    fun deleteEntryFromReview(entryId: String) {
        viewModelScope.launch {
            val existing = container.repository.getEntryById(entryId)
            if (existing != null) {
                container.reminderScheduler.cancelForEntry(existing.notificationId)
            }
            container.repository.deleteEntry(entryId)
            val state = _reviewState.value
            val remaining = state.entryIds.filterNot { it == entryId }
            if (remaining.isEmpty()) {
                _reviewState.value = ReviewState()
            } else {
                _reviewState.value = ReviewState(
                    entryIds = remaining,
                    currentIndex = state.currentIndex.coerceAtMost(remaining.lastIndex)
                )
            }
            _events.tryEmit(UiEvent("Entry removed"))
        }
    }

    fun openEntry(entryId: String?) {
        _selectedEntryId.value = entryId
    }

    fun toggleEntryDone(entry: EntryEntity) {
        viewModelScope.launch {
            val next = if (EntryStatus.fromString(entry.status) == EntryStatus.DONE) EntryStatus.OPEN else EntryStatus.DONE
            container.repository.updateStatus(entry.id, next)
            val updated = container.repository.getEntryById(entry.id) ?: return@launch
            if (next == EntryStatus.DONE) {
                container.reminderScheduler.cancelForEntry(entry.notificationId)
            } else if (updated.reminderEnabled && updated.dueAtMillis != null) {
                container.reminderScheduler.scheduleForEntry(updated)
            }
        }
    }

    fun updateEntryLocationAndConfirm(
        entry: EntryEntity,
        departmentId: String?,
        projectId: String?,
        folderId: String?,
        keepInReview: Boolean = false
    ) {
        viewModelScope.launch {
            val folderKind = uiState.value.folderById(folderId)?.kind ?: entry.preferredFolderKind
            val updated = entry.copy(
                departmentId = departmentId,
                projectId = projectId,
                folderId = folderId,
                preferredFolderKind = folderKind,
                needsReview = keepInReview,
                classifierTier = ClassifierTier.MANUAL.name
            )
            container.repository.updateEntry(updated)
            container.repository.recordFeedback(entry.rawText, departmentId, projectId, folderId)
            if (!keepInReview) {
                _events.tryEmit(UiEvent("Filed to ${uiState.value.locationLabel(updated)}"))
            }
        }
    }

    fun updateEntryDueDate(
        entry: EntryEntity,
        bucket: DateBucket,
        exactDateTime: LocalDateTime? = null,
        reminderEnabled: Boolean = bucket != DateBucket.NONE
    ) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val dueMillis = DateHorizonResolver.resolveDueAtMillis(
                bucket = bucket,
                exactDateTime = exactDateTime,
                defaultReminderHour = settings.defaultReminderHour,
                weekEndDay = settings.weekEndDay
            )
            container.repository.updateDueDate(
                entryId = entry.id,
                bucket = bucket,
                dueAtMillis = dueMillis,
                reminderEnabled = reminderEnabled && dueMillis != null
            )
            val updated = container.repository.getEntryById(entry.id) ?: return@launch
            if (updated.reminderEnabled && updated.dueAtMillis != null && EntryStatus.fromString(updated.status) == EntryStatus.OPEN) {
                container.reminderScheduler.scheduleForEntry(updated)
            } else {
                container.reminderScheduler.cancelForEntry(entry.notificationId)
            }
        }
    }

    fun saveEntryEdits(updated: EntryEntity, previousLocationChanged: Boolean) {
        viewModelScope.launch {
            container.repository.updateEntry(updated)
            if (updated.reminderEnabled && updated.dueAtMillis != null && EntryStatus.fromString(updated.status) == EntryStatus.OPEN) {
                container.reminderScheduler.scheduleForEntry(updated)
            } else {
                container.reminderScheduler.cancelForEntry(updated.notificationId)
            }
            if (previousLocationChanged) {
                container.repository.recordFeedback(updated.rawText, updated.departmentId, updated.projectId, updated.folderId)
            }
            _events.tryEmit(UiEvent("Updated \"${updated.title}\""))
        }
    }

    fun deleteEntry(entryId: String) {
        viewModelScope.launch {
            val existing = container.repository.getEntryById(entryId)
            if (existing != null) {
                container.reminderScheduler.cancelForEntry(existing.notificationId)
            }
            container.repository.deleteEntry(entryId)
            if (_selectedEntryId.value == entryId) _selectedEntryId.value = null
            _events.tryEmit(UiEvent("Entry deleted"))
        }
    }

    fun resortEntryWithGemini(entry: EntryEntity) {
        viewModelScope.launch {
            _isProcessing.value = true
            _processingMessage.value = "Re-sorting with Gemini AI…"
            try {
                val taxonomy = container.repository.getTaxonomySnapshot()
                val res = container.orchestrator.classify(entry.rawText, taxonomy, forceGemini = true)
                if (res.errorNote != null && !res.usedGemini) {
                    _events.tryEmit(UiEvent(res.errorNote))
                    return@launch
                }
                val first = res.items.firstOrNull() ?: return@launch
                val updated = entry.copy(
                    title = first.title,
                    body = first.body,
                    departmentId = first.departmentId ?: entry.departmentId,
                    projectId = first.projectId ?: entry.projectId,
                    folderId = first.folderId ?: entry.folderId,
                    preferredFolderKind = first.preferredFolderKind.name,
                    dateBucket = if (first.dateBucket != DateBucket.NONE) first.dateBucket.name else entry.dateBucket,
                    dueAtMillis = first.dueAtMillis ?: entry.dueAtMillis,
                    reminderEnabled = (first.dueAtMillis ?: entry.dueAtMillis) != null,
                    classifierTier = first.classifierTier.name,
                    confidence = first.confidence,
                    reason = first.reason,
                    needsReview = true
                )
                container.repository.updateEntry(updated)
                if (updated.reminderEnabled) container.reminderScheduler.scheduleForEntry(updated)

                val reviewIds = mutableListOf(updated.id)
                if (res.items.size > 1) {
                    val extras = autoFileItems(res.items.drop(1), fallbackRawText = entry.rawText)
                    reviewIds.addAll(extras)
                }
                _selectedEntryId.value = null
                _reviewState.value = ReviewState(entryIds = reviewIds, currentIndex = 0)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    // Taxonomy CRUD
    fun addDepartment(name: String, keywords: String, colorHex: String = "#4F46E5") {
        if (name.isBlank()) return
        viewModelScope.launch {
            container.repository.addDepartment(name, keywords, colorHex)
            _events.tryEmit(UiEvent("Added department \"$name\""))
        }
    }

    fun updateDepartment(dept: DepartmentEntity) {
        viewModelScope.launch {
            container.repository.updateDepartment(dept)
            _events.tryEmit(UiEvent("Updated department \"${dept.name}\""))
        }
    }

    fun deleteDepartment(dept: DepartmentEntity) {
        viewModelScope.launch {
            container.repository.deleteDepartment(dept)
            _events.tryEmit(UiEvent("Removed department \"${dept.name}\""))
        }
    }

    fun addProject(departmentId: String, name: String, keywords: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            container.repository.addProjectWithDefaultFolders(departmentId, name, keywords)
            _events.tryEmit(UiEvent("Added \"$name\" with Ideas, Actions, To-Dos & Later folders"))
        }
    }

    fun updateProject(project: ProjectEntity) {
        viewModelScope.launch {
            container.repository.updateProject(project)
            _events.tryEmit(UiEvent("Updated project \"${project.name}\""))
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            container.repository.deleteProject(project)
            _events.tryEmit(UiEvent("Removed project \"${project.name}\""))
        }
    }

    fun addFolder(projectId: String, name: String, keywords: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            container.repository.addFolder(projectId, name, FolderKind.CUSTOM, keywords)
            _events.tryEmit(UiEvent("Added folder \"$name\""))
        }
    }

    fun updateFolder(folder: FolderEntity) {
        viewModelScope.launch {
            container.repository.updateFolder(folder)
            _events.tryEmit(UiEvent("Updated folder \"${folder.name}\""))
        }
    }

    fun deleteFolder(folder: FolderEntity) {
        viewModelScope.launch {
            container.repository.deleteFolder(folder)
            _events.tryEmit(UiEvent("Removed folder \"${folder.name}\""))
        }
    }

    // Settings
    fun setEnglishLocale(locale: EnglishLocale) {
        viewModelScope.launch { container.settingsStore.setEnglishLocale(locale) }
    }

    fun setOfflineOnly(offlineOnly: Boolean) {
        viewModelScope.launch { container.settingsStore.setOfflineOnly(offlineOnly) }
    }

    fun setGeminiModel(model: GeminiModel) {
        viewModelScope.launch { container.settingsStore.setGeminiModel(model) }
    }

    fun setConfidenceThreshold(value: Float) {
        viewModelScope.launch { container.settingsStore.setConfidenceThreshold(value) }
    }

    fun setDefaultReminderHour(hour: Int) {
        viewModelScope.launch { container.settingsStore.setDefaultReminderHour(hour) }
    }

    fun setWeekEndDay(day: WeekEndDay) {
        viewModelScope.launch { container.settingsStore.setWeekEndDay(day) }
    }

    fun setLaterDefaultBucket(bucket: DateBucket) {
        viewModelScope.launch { container.settingsStore.setLaterDefaultBucket(bucket) }
    }

    fun setDailyDigestEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setDailyDigestEnabled(enabled)
            DailyDigestWorker.schedule(appContext, enabled, uiState.value.settings.dailyDigestHour)
        }
    }

    fun saveGeminiApiKey(rawKey: String) {
        container.apiKeyCipher.saveApiKey(rawKey)
        val hasKey = container.apiKeyCipher.hasApiKey()
        _hasGeminiKey.value = hasKey
        _geminiTestStatus.value = null
        if (hasKey) {
            viewModelScope.launch {
                // Ensure direct Gemini mode is active immediately when user pastes a key
                container.settingsStore.setOfflineOnly(false)
            }
        }
        _events.tryEmit(UiEvent(if (hasKey) "Gemini API key saved! Ready for 1-min voice capture." else "API key cleared"))
    }

    fun clearGeminiApiKey() {
        container.apiKeyCipher.clearApiKey()
        _hasGeminiKey.value = false
        _geminiTestStatus.value = null
        _events.tryEmit(UiEvent("Gemini API key removed"))
    }

    fun testGeminiConnection() {
        val key = container.apiKeyCipher.getApiKey()
        if (key.isNullOrBlank()) {
            _geminiTestStatus.value = "Save an API key first."
            return
        }
        viewModelScope.launch {
            _geminiTestStatus.value = "Testing connection…"
            val res = container.geminiClassifier.testConnection(key, uiState.value.settings.geminiModel)
            _geminiTestStatus.value = res.fold(
                onSuccess = { it },
                onFailure = { "Failed: ${it.message?.take(140)}" }
            )
        }
    }

    fun sendTestNotification() {
        NotificationHelper.showTestNotification(appContext)
        _events.tryEmit(UiEvent("Test notification sent"))
    }

    fun exportBackup() {
        viewModelScope.launch {
            _backupExportText.value = container.backupManager.exportJson()
        }
    }

    fun clearBackupExport() {
        _backupExportText.value = null
    }

    fun importBackup(rawJson: String, replace: Boolean) {
        viewModelScope.launch {
            val result = container.backupManager.importJson(rawJson, replace)
            result.fold(
                onSuccess = { count ->
                    val active = container.repository.getEntriesWithActiveReminders()
                    container.reminderScheduler.rescheduleAll(active)
                    _events.tryEmit(UiEvent("Imported backup ($count entries)"))
                },
                onFailure = { err ->
                    _events.tryEmit(UiEvent("Import failed: ${err.message?.take(80)}"))
                }
            )
        }
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(context.applicationContext, container) as T
        }
    }
}
