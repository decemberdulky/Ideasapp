package com.ideasapp.data

import android.content.Context
import com.ideasapp.data.local.IdeasDatabase
import com.ideasapp.data.preferences.ApiKeyCipher
import com.ideasapp.data.preferences.SettingsStore
import com.ideasapp.data.repository.BackupManager
import com.ideasapp.data.repository.IdeasRepository
import com.ideasapp.domain.brain.BrainAnalyzer
import com.ideasapp.domain.classifier.ClassifierOrchestrator
import com.ideasapp.domain.classifier.GeminiApiClassifier
import com.ideasapp.domain.classifier.LocalRuleClassifier
import com.ideasapp.notifications.ReminderScheduler
import com.ideasapp.speech.VoiceCaptureManager

class AppContainer(context: Context) {
    val database: IdeasDatabase = IdeasDatabase.create(context)
    val repository: IdeasRepository = IdeasRepository(database)
    val backupManager: BackupManager = BackupManager(database)
    val settingsStore: SettingsStore = SettingsStore(context)
    val apiKeyCipher: ApiKeyCipher = ApiKeyCipher(context)
    val localClassifier: LocalRuleClassifier = LocalRuleClassifier()
    val geminiClassifier: GeminiApiClassifier = GeminiApiClassifier()
    val brainAnalyzer: BrainAnalyzer = BrainAnalyzer()
    val orchestrator: ClassifierOrchestrator = ClassifierOrchestrator(
        localClassifier = localClassifier,
        geminiClassifier = geminiClassifier,
        settingsStore = settingsStore,
        apiKeyCipher = apiKeyCipher
    )
    val reminderScheduler: ReminderScheduler = ReminderScheduler(context)
    val voiceCaptureManager: VoiceCaptureManager = VoiceCaptureManager(context)
}
