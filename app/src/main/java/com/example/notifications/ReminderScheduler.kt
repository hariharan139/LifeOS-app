package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.LifeOSDatabase
import com.example.data.model.ReminderItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "LifeOSReminders"
const val REMINDER_CHANNEL_ID = "lifeos_smart_reminders"
const val ACTION_FIRE_REMINDER = "com.lifeos.app.ACTION_FIRE_REMINDER"
const val ACTION_SNOOZE_REMINDER = "com.lifeos.app.ACTION_SNOOZE_REMINDER"
const val ACTION_COMPLETE_REMINDER = "com.lifeos.app.ACTION_COMPLETE_REMINDER"
const val EXTRA_REMINDER_ID = "extra_reminder_id"
const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
const val EXTRA_REMINDER_NOTES = "extra_reminder_notes"
const val EXTRA_REMINDER_CATEGORY = "extra_reminder_category"
const val EXTRA_REMINDER_RECURRENCE = "extra_reminder_recurrence"

object ReminderScheduler {
    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
                enableVibration(true)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    fun scheduleReminder(context: Context, reminder: ReminderItem) {
        if (reminder.completed) {
            cancelReminder(context, reminder.id)
            return
        }
        val triggerAt = maxOf(reminder.triggerAtMillis, reminder.snoozedUntilMillis)
        if (triggerAt <= System.currentTimeMillis()) return

        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
            putExtra(EXTRA_REMINDER_NOTES, reminder.notes)
            putExtra(EXTRA_REMINDER_CATEGORY, reminder.category)
            putExtra(EXTRA_REMINDER_RECURRENCE, reminder.recurrence)
        }
        val requestCode = reminder.id.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm restricted; falling back to inexact allow-while-idle", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancelReminder(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        NotificationManagerCompat.from(context).cancel(reminderId.hashCode())
    }

    fun sendTestNotification(context: Context, title: String, body: String): Boolean {
        ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            9991,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()
        NotificationManagerCompat.from(context).notify(9991, notification)
        return true
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val title = intent.getStringExtra(EXTRA_REMINDER_TITLE) ?: "LifeOS Reminder"
        val notes = intent.getStringExtra(EXTRA_REMINDER_NOTES).orEmpty()
        val category = intent.getStringExtra(EXTRA_REMINDER_CATEGORY) ?: "Personal"
        val recurrence = intent.getStringExtra(EXTRA_REMINDER_RECURRENCE) ?: "NONE"
        val notifId = reminderId.hashCode()

        when (intent.action) {
            ACTION_SNOOZE_REMINDER -> {
                NotificationManagerCompat.from(context).cancel(notifId)
                val snoozed = ReminderItem(
                    id = reminderId,
                    title = title,
                    notes = notes,
                    category = category,
                    recurrence = recurrence,
                    triggerAtMillis = System.currentTimeMillis() + 15L * 60_000L
                )
                ReminderScheduler.scheduleReminder(context, snoozed)
                return
            }
            ACTION_COMPLETE_REMINDER -> {
                NotificationManagerCompat.from(context).cancel(notifId)
                ReminderScheduler.cancelReminder(context, reminderId)
                return
            }
        }

        ReminderScheduler.ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping notification display")
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_REMINDER_NOTES, notes)
            putExtra(EXTRA_REMINDER_CATEGORY, category)
            putExtra(EXTRA_REMINDER_RECURRENCE, recurrence)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            notifId + 1,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_COMPLETE_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        val donePi = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (notes.isNotBlank()) "$category • $notes" else "$category reminder"
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(0, "Snooze 15m", snoozePi)
            .addAction(0, "Done", donePi)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)

        // Automatically schedule next occurrence for recurring reminders
        val nextIntervalMs = when (recurrence) {
            "DAILY" -> 24L * 3_600_000L
            "WEEKLY" -> 7L * 24L * 3_600_000L
            "MONTHLY" -> 30L * 24L * 3_600_000L
            else -> 0L
        }
        if (nextIntervalMs > 0L) {
            val nextReminder = ReminderItem(
                id = reminderId,
                title = title,
                notes = notes,
                category = category,
                recurrence = recurrence,
                triggerAtMillis = System.currentTimeMillis() + nextIntervalMs
            )
            ReminderScheduler.scheduleReminder(context, nextReminder)
        }
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = LifeOSDatabase.getInstance(context).cacheDao()
                val active = dao.getAllActiveFutureReminders(System.currentTimeMillis())
                active.forEach { entity ->
                    ReminderScheduler.scheduleReminder(
                        context,
                        ReminderItem(
                            id = entity.id,
                            userId = entity.userId,
                            title = entity.title,
                            notes = entity.notes,
                            category = entity.category,
                            priority = entity.priority,
                            triggerAtMillis = entity.triggerAtMillis,
                            recurrence = entity.recurrence,
                            completed = entity.completed,
                            snoozedUntilMillis = entity.snoozedUntilMillis
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed rescheduling reminders on boot", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
