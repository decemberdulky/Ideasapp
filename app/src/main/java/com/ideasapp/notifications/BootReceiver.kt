package com.ideasapp.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ideasapp.IdeasApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles ONLY protected Android system broadcasts (boot completed / time / timezone change)
 * to reschedule local due-date reminders after a reboot.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val app = context.applicationContext as? IdeasApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val active = app.container.repository.getEntriesWithActiveReminders()
                app.container.reminderScheduler.rescheduleAll(active)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
