package com.ideasapp.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.EntryStatus

/**
 * Schedules and cancels local due-date alarms using AlarmManager.
 * Uses exact alarms when allowed on Android 12+, with graceful inexact fallback.
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleForEntry(entry: EntryEntity) {
        cancelForEntry(entry.notificationId)

        val dueMillis = entry.dueAtMillis ?: return
        if (!entry.reminderEnabled) return
        if (EntryStatus.fromString(entry.status) != EntryStatus.OPEN) return
        if (dueMillis <= System.currentTimeMillis() - 60_000L) return

        val triggerAt = maxOf(dueMillis, System.currentTimeMillis() + 5_000L)
        val pendingIntent = buildPendingIntent(entry.id, entry.notificationId) ?: return
        val manager = alarmManager ?: return

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (manager.canScheduleExactAlarms()) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                } else {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            } else {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    fun cancelForEntry(notificationId: Int) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        NotificationHelper.cancel(context, notificationId)
    }

    fun rescheduleAll(entries: List<EntryEntity>) {
        entries.forEach { scheduleForEntry(it) }
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else {
            true
        }
    }

    private fun buildPendingIntent(entryId: String, notificationId: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE_REMINDER
            putExtra(NotificationHelper.EXTRA_ENTRY_ID, entryId)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
