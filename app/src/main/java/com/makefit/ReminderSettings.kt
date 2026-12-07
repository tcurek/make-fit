package com.makefit

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val MOVEMENT_REMINDER_INTERVALS_MINUTES = listOf(30, 60, 120, 180)
const val DEFAULT_MOVEMENT_REMINDER_MINUTES = 60
const val DEFAULT_MOVEMENT_START_TIME = 9 * 60
const val DEFAULT_MOVEMENT_END_TIME = 21 * 60

data class ReminderSettings(
    val enabled: Boolean = false,
    val weightEnabled: Boolean = false,
    val weightTime: Int = 8 * 60,
    val mealsEnabled: Boolean = false,
    val breakfastTime: Int? = 9 * 60,
    val lunchTime: Int? = 12 * 60,
    val dinnerTime: Int? = 18 * 60,
    val movementEnabled: Boolean = false,
    val movementInactivityMinutes: Int = DEFAULT_MOVEMENT_REMINDER_MINUTES,
    val movementStartTime: Int = DEFAULT_MOVEMENT_START_TIME,
    val movementEndTime: Int = DEFAULT_MOVEMENT_END_TIME,
) {
    fun reminders(): Map<Int, Int> = if (!enabled) emptyMap() else buildMap {
        if (weightEnabled) put(1, weightTime)
        if (mealsEnabled) {
            breakfastTime?.let { put(2, it) }
            lunchTime?.let { put(3, it) }
            dinnerTime?.let { put(4, it) }
        }
    }

    fun movementIntervalMinutes(): Int? =
        if (enabled && movementEnabled) sanitizeMovementInterval(movementInactivityMinutes) else null
}

fun sanitizeMovementInterval(minutes: Int): Int =
    minutes.takeIf { it in MOVEMENT_REMINDER_INTERVALS_MINUTES } ?: DEFAULT_MOVEMENT_REMINDER_MINUTES

fun sanitizeReminderTime(minutes: Int, default: Int): Int =
    minutes.takeIf { it in 0..1439 } ?: default

fun movementWindowDurationMinutes(startMinutes: Int, endMinutes: Int): Int {
    val start = sanitizeReminderTime(startMinutes, DEFAULT_MOVEMENT_START_TIME)
    val end = sanitizeReminderTime(endMinutes, DEFAULT_MOVEMENT_END_TIME)
    return when {
        start == end -> 24 * 60
        end > start -> end - start
        else -> (24 * 60 - start) + end
    }
}

fun movementWindowFitsInterval(startMinutes: Int, endMinutes: Int, intervalMinutes: Int): Boolean =
    movementWindowDurationMinutes(startMinutes, endMinutes) >= sanitizeMovementInterval(intervalMinutes)

fun movementIntervalLabel(minutes: Int): String = when {
    minutes < 60 -> if (minutes == 1) "1 min" else "$minutes mins"
    minutes % 60 == 0 -> {
        val hours = minutes / 60
        if (hours == 1) "1 hour" else "$hours hours"
    }
    else -> "$minutes mins"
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

private data class MovementWindow(val start: Instant, val end: Instant)

private fun movementWindowForDate(
    date: LocalDate,
    startMinutes: Int,
    endMinutes: Int,
    zone: ZoneId,
): MovementWindow {
    val startTime = LocalTime.of(startMinutes / 60, startMinutes % 60)
    val endTime = LocalTime.of(endMinutes / 60, endMinutes % 60)
    val endDate = if (endMinutes > startMinutes) date else date.plusDays(1)
    return MovementWindow(
        start = date.atTime(startTime).atZone(zone).toInstant(),
        end = endDate.atTime(endTime).atZone(zone).toInstant(),
    )
}

private fun activeMovementWindow(
    now: Instant,
    startMinutes: Int,
    endMinutes: Int,
    zone: ZoneId,
): MovementWindow? {
    val today = now.atZone(zone).toLocalDate()
    for (offset in -1L..0L) {
        val window = movementWindowForDate(today.plusDays(offset), startMinutes, endMinutes, zone)
        if (!now.isBefore(window.start) && !now.isAfter(window.end)) return window
    }
    return null
}

fun nextMovementReminderInstant(
    lastActivity: Instant?,
    intervalMinutes: Int,
    now: Instant,
    startMinutes: Int = DEFAULT_MOVEMENT_START_TIME,
    endMinutes: Int = DEFAULT_MOVEMENT_END_TIME,
    zone: ZoneId = ZoneId.systemDefault(),
): Instant? {
    val interval = Duration.ofMinutes(sanitizeMovementInterval(intervalMinutes).toLong())
    val start = sanitizeReminderTime(startMinutes, DEFAULT_MOVEMENT_START_TIME)
    val end = sanitizeReminderTime(endMinutes, DEFAULT_MOVEMENT_END_TIME)
    if (start == end) {
        if (lastActivity == null || lastActivity.isAfter(now)) return now.plus(interval)
        val due = lastActivity.plus(interval)
        return if (due.isAfter(now)) due else now.plus(interval)
    }
    activeMovementWindow(now, start, end, zone)?.let { current ->
        val due = if (lastActivity == null || lastActivity.isAfter(now)) {
            now.plus(interval)
        } else {
            val effectiveAnchor = if (lastActivity.isBefore(current.start)) current.start else lastActivity
            val fromAnchor = effectiveAnchor.plus(interval)
            if (fromAnchor.isAfter(now)) fromAnchor else now.plus(interval)
        }
        if (!due.isAfter(current.end)) return due
    }
    val today = now.atZone(zone).toLocalDate()
    for (offset in 0L..3L) {
        val window = movementWindowForDate(today.plusDays(offset), start, end, zone)
        if (!window.start.isAfter(now)) continue
        val candidate = window.start.plus(interval)
        if (!candidate.isAfter(window.end)) return candidate
    }
    return null
}

fun isMovementReminderDue(
    lastActivity: Instant?,
    intervalMinutes: Int,
    now: Instant,
    startMinutes: Int = DEFAULT_MOVEMENT_START_TIME,
    endMinutes: Int = DEFAULT_MOVEMENT_END_TIME,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean {
    if (lastActivity == null || lastActivity.isAfter(now)) return false
    val interval = Duration.ofMinutes(sanitizeMovementInterval(intervalMinutes).toLong())
    val start = sanitizeReminderTime(startMinutes, DEFAULT_MOVEMENT_START_TIME)
    val end = sanitizeReminderTime(endMinutes, DEFAULT_MOVEMENT_END_TIME)
    if (start == end) return !now.isBefore(lastActivity.plus(interval))
    val window = activeMovementWindow(now, start, end, zone) ?: return false
    val effectiveAnchor = if (lastActivity.isBefore(window.start)) window.start else lastActivity
    return !now.isBefore(effectiveAnchor.plus(interval))
}
