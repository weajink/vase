package com.vase.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.vase.app.ReminderReceiver

/** Schedules reminder notifications for items that have a due time. */
object Reminders {
    const val CHANNEL_ID = "reminders"
    const val EXTRA_ITEM_ID = "item_id"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Reminders for your Vase action items"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun schedule(context: Context, item: Item) {
        val due = item.dueAt ?: return
        if (item.done || due <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context, item.id)
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending)
            } else {
                // Without the exact-alarm permission Android may deliver this a few minutes late.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending)
        }
    }

    fun cancel(context: Context, itemId: String) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context, itemId))
    }

    /** Alarms don't survive a reboot, so they're re-created at boot and at app start. */
    fun rescheduleAll(context: Context) {
        Store.data.value.items.filter { !it.done && it.dueAt != null }.forEach { schedule(context, it) }
    }

    private fun pendingIntent(context: Context, itemId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_ITEM_ID, itemId)
        return PendingIntent.getBroadcast(
            context,
            itemId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
