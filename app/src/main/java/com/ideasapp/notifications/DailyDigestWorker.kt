package com.ideasapp.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ideasapp.IdeasApplication
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.ScheduleFilter
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class DailyDigestWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? IdeasApplication ?: return Result.success()
        val settings = app.container.settingsStore.getCurrent()
        if (!settings.dailyDigestEnabled) return Result.success()

        val entries = app.container.repository.getOpenEntriesWithDueDate()
        val now = LocalDateTime.now()

        val overdue = entries.count {
            DateHorizonResolver.matchesScheduleFilter(
                ScheduleFilter.OVERDUE, EntryStatus.OPEN,
                DateBucket.fromString(it.dateBucket), it.dueAtMillis, now
            )
        }
        val today = entries.count {
            DateHorizonResolver.matchesScheduleFilter(
                ScheduleFilter.TODAY, EntryStatus.OPEN,
                DateBucket.fromString(it.dateBucket), it.dueAtMillis, now
            )
        }
        val thisWeek = entries.count {
            DateHorizonResolver.matchesScheduleFilter(
                ScheduleFilter.THIS_WEEK, EntryStatus.OPEN,
                DateBucket.fromString(it.dateBucket), it.dueAtMillis, now
            )
        }

        if (overdue + today + thisWeek > 0) {
            NotificationHelper.showDailyDigest(applicationContext, overdue, today, thisWeek)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "ideasapp_daily_digest"

        fun schedule(context: Context, enabled: Boolean, hourOfDay: Int = 9) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }

            val now = LocalDateTime.now()
            var target = now.withHour(hourOfDay.coerceIn(5, 22)).withMinute(0).withSecond(0).withNano(0)
            if (!target.isAfter(now)) {
                target = target.plusDays(1)
            }
            val initialDelayMinutes = Duration.between(now, target).toMinutes().coerceAtLeast(1)

            val request = PeriodicWorkRequestBuilder<DailyDigestWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
