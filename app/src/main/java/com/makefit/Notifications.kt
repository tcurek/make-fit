package com.makefit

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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.ZoneId

object Reminders {
    private const val CHANNEL = "daily_reminders"
    private const val ACTION = "com.makefit.REMINDER"
    private fun preferences(context: Context) = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun load(context: Context): ReminderSettings {
        val prefs = preferences(context)
        fun time(key: String, default: Int): Int? = prefs.getInt(key, default).takeIf { it in 0..1439 }
        return ReminderSettings(
            enabled = prefs.getBoolean("enabled", false),
            weightEnabled = prefs.getBoolean("weightEnabled", false),
            weightTime = time("weightTime", 480) ?: 480,
            mealsEnabled = prefs.getBoolean("mealsEnabled", false),
            breakfastTime = time("breakfastTime", 540),
            lunchTime = time("lunchTime", 720),
            dinnerTime = time("dinnerTime", 1080),
        )
    }

    fun save(context: Context, settings: ReminderSettings) {
        preferences(context).edit()
            .putBoolean("enabled", settings.enabled)
            .putBoolean("weightEnabled", settings.weightEnabled)
            .putInt("weightTime", settings.weightTime)
            .putBoolean("mealsEnabled", settings.mealsEnabled)
            .putInt("breakfastTime", settings.breakfastTime ?: -1)
            .putInt("lunchTime", settings.lunchTime ?: -1)
            .putInt("dinnerTime", settings.dinnerTime ?: -1).apply()
        reconcile(context)
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun alarmIntent(context: Context, id: Int): PendingIntent = PendingIntent.getBroadcast(
        context, id, Intent(context, ReminderReceiver::class.java).setAction(ACTION).putExtra("reminderId", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun reconcile(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val alarms = context.getSystemService(AlarmManager::class.java)
        val active = load(context).reminders().takeIf { allowed(context) }.orEmpty()
        for (id in 1..4) {
            val intent = alarmIntent(context, id)
            alarms.cancel(intent)
            val minutes = active[id]
            if (minutes == null) manager.cancel(id)
            else {
                // No special exact-alarm access required. Android may delay delivery to save battery.
                val next = nextReminderInstant(minutes, Instant.now(), ZoneId.systemDefault())
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), intent)
            }
        }
    }

    fun receive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("reminderId", -1)
        if (intent.action == ACTION && id in load(context).reminders() && allowed(context)) {
            val title = when (id) {
                1 -> "Time to record your weight"
                2 -> "Time to log breakfast"
                3 -> "Time to log lunch"
                else -> "Time to log dinner"
            }
            val open = PendingIntent.getActivity(context, id,
                Intent(context, MainActivity::class.java).putExtra("reminderDestination", if (id == 1) "Profile" else "Meals")
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(if (id == 1) "Take a moment to update your weight in Make Fit." else "Keep your food diary up to date in Make Fit.")
                .setContentIntent(open).setAutoCancel(true).build()
            try {
                context.getSystemService(NotificationManager::class.java).notify(id, notification)
            } catch (_: SecurityException) {
                // Notification permission can be revoked between checking and posting.
            }
        }
        if (intent.action == ACTION) {
            // Only re-arm the delivered reminder: other alarms may be due at the same time.
            load(context).reminders()[id]?.takeIf { allowed(context) }?.let { minutes ->
                val next = nextReminderInstant(minutes, Instant.now(), ZoneId.systemDefault())
                context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, next.toEpochMilli(), alarmIntent(context, id),
                )
            }
        } else reconcile(context)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            "com.makefit.REMINDER", Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> Reminders.receive(context, intent)
        }
    }
}
