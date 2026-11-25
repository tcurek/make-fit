package com.makefit

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReminderSettings(
    val enabled: Boolean = false,
    val weightEnabled: Boolean = false,
    val weightTime: Int = 8 * 60,
    val mealsEnabled: Boolean = false,
    val breakfastTime: Int? = 9 * 60,
    val lunchTime: Int? = 12 * 60,
    val dinnerTime: Int? = 18 * 60,
) {
    fun reminders(): Map<Int, Int> = if (!enabled) emptyMap() else buildMap {
        if (weightEnabled) put(1, weightTime)
        if (mealsEnabled) {
            breakfastTime?.let { put(2, it) }
            lunchTime?.let { put(3, it) }
            dinnerTime?.let { put(4, it) }
        }
    }
}

fun reminderTimeLabel(minutes: Int): String = LocalTime.of(minutes / 60, minutes % 60)
    .format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

// Recompute from the local date each day rather than adding 24 hours across DST.
fun nextReminderInstant(minutes: Int, now: Instant, zone: ZoneId): Instant {
    val localNow = now.atZone(zone)
    val time = LocalTime.of(minutes / 60, minutes % 60)
    val today = localNow.toLocalDate().atTime(time).atZone(zone).toInstant()
    return if (today > now) today else localNow.toLocalDate().plusDays(1).atTime(time).atZone(zone).toInstant()
}
