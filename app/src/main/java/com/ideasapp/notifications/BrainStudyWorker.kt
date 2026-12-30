package com.ideasapp.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ideasapp.IdeasApplication
import com.ideasapp.domain.brain.BrainStudyInput
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Periodically investigates the user's accumulated notes, projects, and tone in the background
 * (default: once a day when connected and battery is not low, only when new notes exist).
 */
class BrainStudyWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? IdeasApplication ?: return Result.success()
        val settings = app.container.settingsStore.getCurrent()
        if (!settings.autoBrainStudyEnabled || settings.offlineOnly) return Result.success()

        val apiKey = app.container.apiKeyCipher.getApiKey()
        if (apiKey.isNullOrBlank()) return Result.success()

        val entries = app.container.repository.getAllEntries()
        if (entries.size < 2) return Result.success()

        val latestReport = app.container.repository.getLatestReport()
        val hasNewNotes = latestReport == null || entries.any { it.updatedAt > latestReport.createdAt }
        if (!hasNewNotes) return Result.success()

        val tax = app.container.repository.getTaxonomySnapshot()
        val input = BrainStudyInput(
            departments = tax.departments,
            projects = tax.projects,
            folders = tax.folders,
            entries = entries,
            existingMemories = tax.memories,
            existingFacts = tax.learnedFacts,
            latestReport = latestReport
        )

        val result = app.container.brainAnalyzer.study(input, apiKey, settings.geminiModel)
        result.onSuccess { study ->
            app.container.repository.saveBrainStudyResult(study.memoryUpdates, study.newFacts, study.report)
            app.container.settingsStore.incrementApiCalls()
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "ideasapp_daily_brain_study"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }

            val now = LocalDateTime.now()
            var target = now.withHour(21).withMinute(0).withSecond(0).withNano(0)
            if (!target.isAfter(now)) target = target.plusDays(1)
            val delayMin = Duration.between(now, target).toMinutes().coerceAtLeast(15)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<BrainStudyWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMin, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
