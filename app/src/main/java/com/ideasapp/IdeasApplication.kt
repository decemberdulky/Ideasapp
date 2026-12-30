package com.ideasapp

import android.app.Application
import com.ideasapp.data.AppContainer
import com.ideasapp.data.local.IdeasDatabase
import com.ideasapp.notifications.BrainStudyWorker
import com.ideasapp.notifications.DailyDigestWorker
import com.ideasapp.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class IdeasApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)

        appScope.launch {
            container.voiceCaptureManager.cleanupOrphanedAudioFiles()
            IdeasDatabase.seedIfEmpty(container.database)
            val settings = container.settingsStore.getCurrent()
            DailyDigestWorker.schedule(
                context = this@IdeasApplication,
                enabled = settings.dailyDigestEnabled,
                hourOfDay = settings.dailyDigestHour
            )
            BrainStudyWorker.schedule(
                context = this@IdeasApplication,
                enabled = settings.autoBrainStudyEnabled
            )
            val active = container.repository.getEntriesWithActiveReminders()
            container.reminderScheduler.rescheduleAll(active)
        }
    }
}
