package com.ideasapp.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ideasapp.IdeasApplication
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.EntryStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? IdeasApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED -> {
                        val active = app.container.repository.getEntriesWithActiveReminders()
                        app.container.reminderScheduler.rescheduleAll(active)
                    }

                    ACTION_FIRE_REMINDER -> {
                        val entryId = intent.getStringExtra(NotificationHelper.EXTRA_ENTRY_ID) ?: return@launch
                        val entry = app.container.repository.getEntryById(entryId) ?: return@launch
                        if (EntryStatus.fromString(entry.status) != EntryStatus.OPEN) return@launch
                        if (!entry.reminderEnabled) return@launch

                        val tax = app.container.repository.getTaxonomySnapshot()
                        val dept = tax.departments.firstOrNull { it.id == entry.departmentId }?.name
                        val proj = tax.projects.firstOrNull { it.id == entry.projectId }?.name
                        val folder = tax.folders.firstOrNull { it.id == entry.folderId }?.name
                        val location = listOfNotNull(dept, proj, folder).joinToString(" › ")

                        NotificationHelper.showDueReminder(context, entry, location)
                    }

                    ACTION_MARK_DONE -> {
                        val entryId = intent.getStringExtra(NotificationHelper.EXTRA_ENTRY_ID) ?: return@launch
                        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
                        app.container.repository.updateStatus(entryId, EntryStatus.DONE)
                        app.container.reminderScheduler.cancelForEntry(notifId)
                    }

                    ACTION_SNOOZE_1D -> {
                        val entryId = intent.getStringExtra(NotificationHelper.EXTRA_ENTRY_ID) ?: return@launch
                        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
                        val entry = app.container.repository.getEntryById(entryId) ?: return@launch
                        val base = maxOf(entry.dueAtMillis ?: System.currentTimeMillis(), System.currentTimeMillis())
                        val nextDue = base + ONE_DAY_MILLIS
                        app.container.repository.updateDueDate(
                            entryId = entryId,
                            bucket = DateBucket.EXACT,
                            dueAtMillis = nextDue,
                            reminderEnabled = true
                        )
                        NotificationHelper.cancel(context, notifId)
                        val updated = app.container.repository.getEntryById(entryId)
                        if (updated != null) {
                            app.container.reminderScheduler.scheduleForEntry(updated)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.ideasapp.action.FIRE_REMINDER"
        const val ACTION_MARK_DONE = "com.ideasapp.action.MARK_DONE"
        const val ACTION_SNOOZE_1D = "com.ideasapp.action.SNOOZE_1D"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        private const val ONE_DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
