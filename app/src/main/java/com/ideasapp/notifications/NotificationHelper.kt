package com.ideasapp.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ideasapp.MainActivity
import com.ideasapp.R
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver

object NotificationHelper {

    const val CHANNEL_REMINDERS = "due_reminders"
    const val CHANNEL_DIGEST = "daily_digest"
    const val EXTRA_ENTRY_ID = "extra_entry_id"
    const val DIGEST_NOTIFICATION_ID = 9001
    const val TEST_NOTIFICATION_ID = 9002

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_reminders_desc)
        }
        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            context.getString(R.string.channel_digest_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_digest_desc)
        }
        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(digestChannel)
    }

    fun showDueReminder(
        context: Context,
        entry: EntryEntity,
        locationLabel: String
    ) {
        createChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ENTRY_ID, entry.id)
        }
        val openPending = PendingIntent.getActivity(
            context,
            entry.notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_MARK_DONE
            putExtra(EXTRA_ENTRY_ID, entry.id)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, entry.notificationId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            entry.notificationId + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_1D
            putExtra(EXTRA_ENTRY_ID, entry.id)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, entry.notificationId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            entry.notificationId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dateText = DateHorizonResolver.formatDateBadge(
            bucket = DateBucket.fromString(entry.dateBucket),
            dueAtMillis = entry.dueAtMillis
        )
        val subtitle = if (locationLabel.isNotBlank()) "$locationLabel · $dateText" else dateText

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(entry.title)
            .setContentText(subtitle)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${entry.body}\n\n$subtitle")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Mark Done", donePending)
            .addAction(0, "Snooze +1d", snoozePending)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(entry.notificationId, notification)
            } catch (_: SecurityException) {
            }
        }
    }

    fun showDailyDigest(
        context: Context,
        overdueCount: Int,
        todayCount: Int,
        thisWeekCount: Int
    ) {
        createChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            DIGEST_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryParts = buildList {
            if (overdueCount > 0) add("Overdue: $overdueCount")
            if (todayCount > 0) add("Today: $todayCount")
            if (thisWeekCount > 0) add("This Week: $thisWeekCount")
        }
        if (summaryParts.isEmpty()) return

        val notification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Your CAPTURE-RK Schedule")
            .setContentText(summaryParts.joinToString(" · "))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(DIGEST_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
            }
        }
    }

    fun showTestNotification(context: Context) {
        createChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("CAPTURE-RK Reminder Ready")
            .setContentText("Local due-date notifications are working on this phone.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
            }
        }
    }

    fun cancel(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}
