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
import kotlin.math.abs

object Reminders {
    private const val CHANNEL = "daily_reminders"
    private const val MOVEMENT_CHANNEL = "movement_reminders"
    private const val ACTION = "com.makefit.REMINDER"
    private const val MOVEMENT_REMINDER_ID = 5
    private const val MOVEMENT_ANCHOR_KEY = "movementAnchorMillis"
    private const val MOVEMENT_SCHEDULED_KEY = "movementScheduledMillis"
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
            movementEnabled = prefs.getBoolean("movementEnabled", false),
            movementInactivityMinutes = sanitizeMovementInterval(
                prefs.getInt("movementInactivityMinutes", DEFAULT_MOVEMENT_REMINDER_MINUTES)
            ),
            movementStartTime = time("movementStartTime", DEFAULT_MOVEMENT_START_TIME) ?: DEFAULT_MOVEMENT_START_TIME,
            movementEndTime = time("movementEndTime", DEFAULT_MOVEMENT_END_TIME) ?: DEFAULT_MOVEMENT_END_TIME,
        )
    }

    fun save(context: Context, settings: ReminderSettings) {
        val wasMovementActive = load(context).movementIntervalMinutes() != null
        val sanitizedInterval = sanitizeMovementInterval(settings.movementInactivityMinutes)
        val sanitizedStart = sanitizeReminderTime(settings.movementStartTime, DEFAULT_MOVEMENT_START_TIME)
        val sanitizedEnd = sanitizeReminderTime(settings.movementEndTime, DEFAULT_MOVEMENT_END_TIME)
        val isMovementActive = settings.movementIntervalMinutes() != null
        val editor = preferences(context).edit()
            .putBoolean("enabled", settings.enabled)
            .putBoolean("weightEnabled", settings.weightEnabled)
            .putInt("weightTime", settings.weightTime)
            .putBoolean("mealsEnabled", settings.mealsEnabled)
            .putInt("breakfastTime", settings.breakfastTime ?: -1)
            .putInt("lunchTime", settings.lunchTime ?: -1)
            .putInt("dinnerTime", settings.dinnerTime ?: -1)
            .putBoolean("movementEnabled", settings.movementEnabled)
            .putInt("movementInactivityMinutes", sanitizedInterval)
            .putInt("movementStartTime", sanitizedStart)
            .putInt("movementEndTime", sanitizedEnd)
            .remove(MOVEMENT_SCHEDULED_KEY)
        if (!isMovementActive) {
            editor.remove(MOVEMENT_ANCHOR_KEY)
        } else if (!wasMovementActive) {
            editor.putLong(MOVEMENT_ANCHOR_KEY, Instant.now().toEpochMilli())
        }
        editor.apply()
        reconcile(context)
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun alarmIntent(context: Context, id: Int): PendingIntent = PendingIntent.getBroadcast(
        context, id, Intent(context, ReminderReceiver::class.java).setAction(ACTION).putExtra("reminderId", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleMovementAlarm(
        context: Context,
        alarms: AlarmManager,
        settings: ReminderSettings,
        intervalMinutes: Int,
        now: Instant,
        force: Boolean,
    ) {
        val prefs = preferences(context)
        val zone = ZoneId.systemDefault()
        val anchor = prefs.getLong(MOVEMENT_ANCHOR_KEY, -1L).takeIf { it > 0L }?.let(Instant::ofEpochMilli)
        val effectiveAnchor = if (
            anchor == null ||
            anchor.isAfter(now) ||
            isMovementReminderDue(anchor, intervalMinutes, now, settings.movementStartTime, settings.movementEndTime, zone)
        ) {
            now
        } else anchor
        val next = nextMovementReminderInstant(
            effectiveAnchor,
            intervalMinutes,
            now,
            settings.movementStartTime,
            settings.movementEndTime,
            zone,
        )
        val intent = alarmIntent(context, MOVEMENT_REMINDER_ID)
        if (next == null) {
            alarms.cancel(intent)
            prefs.edit()
                .putLong(MOVEMENT_ANCHOR_KEY, effectiveAnchor.toEpochMilli())
                .remove(MOVEMENT_SCHEDULED_KEY)
                .apply()
            return
        }
        val scheduled = prefs.getLong(MOVEMENT_SCHEDULED_KEY, -1L)
        if (!force && scheduled > 0L && abs(next.toEpochMilli() - scheduled) < 60_000L) return
        prefs.edit()
            .putLong(MOVEMENT_ANCHOR_KEY, effectiveAnchor.toEpochMilli())
            .putLong(MOVEMENT_SCHEDULED_KEY, next.toEpochMilli())
            .apply()
        alarms.cancel(intent)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), intent)
    }

    fun recordMovement(context: Context, atMillis: Long) {
        val settings = load(context)
        val interval = settings.movementIntervalMinutes() ?: return
        val now = Instant.now()
        val clamped = minOf(atMillis, now.toEpochMilli())
        if (clamped <= 0L) return
        val prefs = preferences(context)
        val existing = prefs.getLong(MOVEMENT_ANCHOR_KEY, -1L)
        if (clamped > existing) {
            prefs.edit().putLong(MOVEMENT_ANCHOR_KEY, clamped).apply()
        }
        if (!allowed(context)) return
        context.getSystemService(NotificationManager::class.java).cancel(MOVEMENT_REMINDER_ID)
        scheduleMovementAlarm(context, context.getSystemService(AlarmManager::class.java), settings, interval, now, force = false)
    }

    fun reconcile(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT))
        manager.createNotificationChannel(NotificationChannel(MOVEMENT_CHANNEL, "Movement reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val alarms = context.getSystemService(AlarmManager::class.java)
        val settings = load(context)
        val canNotify = allowed(context)
        val active = settings.reminders().takeIf { canNotify }.orEmpty()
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
        val movementInterval = settings.movementIntervalMinutes()?.takeIf { canNotify }
        if (movementInterval == null) {
            alarms.cancel(alarmIntent(context, MOVEMENT_REMINDER_ID))
            manager.cancel(MOVEMENT_REMINDER_ID)
            preferences(context).edit().remove(MOVEMENT_SCHEDULED_KEY).apply()
        } else {
            scheduleMovementAlarm(context, alarms, settings, movementInterval, Instant.now(), force = true)
        }
    }

    fun receive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("reminderId", -1)
        if (intent.action == ACTION && id == MOVEMENT_REMINDER_ID) {
            val settings = load(context)
            val interval = settings.movementIntervalMinutes()?.takeIf { allowed(context) }
            if (interval != null) {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val prefs = preferences(context)
                val anchor = prefs.getLong(MOVEMENT_ANCHOR_KEY, -1L).takeIf { it > 0L }?.let(Instant::ofEpochMilli)
                if (isMovementReminderDue(anchor, interval, now, settings.movementStartTime, settings.movementEndTime, zone)) {
                    val manager = context.getSystemService(NotificationManager::class.java)
                    manager.createNotificationChannel(NotificationChannel(MOVEMENT_CHANNEL, "Movement reminders", NotificationManager.IMPORTANCE_DEFAULT))
                    val open = PendingIntent.getActivity(
                        context, id,
                        Intent(context, MainActivity::class.java).putExtra("reminderDestination", "Day")
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val notification = NotificationCompat.Builder(context, MOVEMENT_CHANNEL)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle("Time to move")
                        .setContentText("You’ve been inactive for ${movementIntervalLabel(interval)}. Take a quick walk or stretch.")
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build()
                    try {
                        manager.notify(id, notification)
                    } catch (_: SecurityException) {
                        // Notification permission can be revoked between checking and posting.
                    }
                    prefs.edit().putLong(MOVEMENT_ANCHOR_KEY, now.toEpochMilli()).apply()
                }
                scheduleMovementAlarm(context, context.getSystemService(AlarmManager::class.java), settings, interval, now, force = true)
            }
            return
        }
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
