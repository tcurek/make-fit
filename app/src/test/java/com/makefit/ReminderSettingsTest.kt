package com.makefit

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReminderSettingsTest {
    @Test fun `notifications and categories are off by default`() {
        val settings = ReminderSettings()
        assertFalse(settings.enabled)
        assertFalse(settings.weightEnabled)
        assertFalse(settings.mealsEnabled)
        assertFalse(settings.movementEnabled)
        assertTrue(settings.reminders().isEmpty())
        assertNull(settings.movementIntervalMinutes())
        assertEquals(480, settings.weightTime)
        assertEquals(540, settings.breakfastTime)
        assertEquals(720, settings.lunchTime)
        assertEquals(1080, settings.dinnerTime)
        assertEquals(60, settings.movementInactivityMinutes)
        assertEquals(540, settings.movementStartTime)
        assertEquals(1260, settings.movementEndTime)
    }

    @Test fun `master switch gates all reminders without losing times`() {
        val settings = ReminderSettings(
            enabled = true,
            weightEnabled = true,
            mealsEnabled = true,
            movementEnabled = true,
            movementInactivityMinutes = 120,
        )
        assertEquals(mapOf(1 to 480, 2 to 540, 3 to 720, 4 to 1080), settings.reminders())
        assertEquals(120, settings.movementIntervalMinutes())
        assertTrue(settings.copy(enabled = false).reminders().isEmpty())
        assertNull(settings.copy(enabled = false).movementIntervalMinutes())
        assertEquals(settings.reminders(), settings.copy(enabled = false).copy(enabled = true).reminders())
        assertEquals(120, settings.copy(enabled = false).copy(enabled = true).movementIntervalMinutes())
    }

    @Test fun `categories and individual meals can be disabled independently`() {
        val settings = ReminderSettings(enabled = true, weightEnabled = true, mealsEnabled = true, lunchTime = null)
        assertEquals(mapOf(1 to 480, 2 to 540, 4 to 1080), settings.reminders())
        assertEquals(mapOf(1 to 480), settings.copy(mealsEnabled = false).reminders())
        assertEquals(mapOf(2 to 540, 4 to 1080), settings.copy(weightEnabled = false).reminders())
        assertTrue(settings.copy(weightEnabled = false, breakfastTime = null, dinnerTime = null).reminders().isEmpty())
    }

    @Test fun `times use US AM PM format`() {
        assertEquals("8:00 AM", reminderTimeLabel(480))
        assertEquals("12:00 PM", reminderTimeLabel(720))
        assertEquals("6:00 PM", reminderTimeLabel(1080))
        assertEquals("12:05 AM", reminderTimeLabel(5))
    }

    @Test fun `schedule uses the current phone timezone`() {
        val now = Instant.parse("2026-01-01T12:00:00Z")
        assertEquals(Instant.parse("2026-01-01T13:00:00Z"), nextReminderInstant(480, now, ZoneId.of("America/New_York")))
        assertEquals(Instant.parse("2026-01-01T16:00:00Z"), nextReminderInstant(480, now, ZoneId.of("America/Los_Angeles")))
    }

    @Test fun `passed or equal times schedule tomorrow`() {
        val now = Instant.parse("2026-01-01T13:00:00Z")
        assertEquals(Instant.parse("2026-01-02T13:00:00Z"), nextReminderInstant(480, now, ZoneId.of("America/New_York")))
    }

    @Test fun `morning reminders keep local time across daylight saving changes`() {
        val zone = ZoneId.of("America/New_York")
        assertEquals(Instant.parse("2026-03-08T12:00:00Z"), nextReminderInstant(480, Instant.parse("2026-03-07T14:00:00Z"), zone))
        assertEquals(Instant.parse("2026-11-01T13:00:00Z"), nextReminderInstant(480, Instant.parse("2026-10-31T13:00:00Z"), zone))
    }

    @Test fun `nonexistent spring clock time advances past the gap`() {
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"), nextReminderInstant(150, Instant.parse("2026-03-08T05:00:00Z"), ZoneId.of("America/New_York")))
    }

    @Test fun `movement interval labels and sanitization cover supported options`() {
        assertEquals(listOf(30, 60, 120, 180), MOVEMENT_REMINDER_INTERVALS_MINUTES)
        assertEquals("30 mins", movementIntervalLabel(30))
        assertEquals("1 hour", movementIntervalLabel(60))
        assertEquals("2 hours", movementIntervalLabel(120))
        assertEquals("3 hours", movementIntervalLabel(180))
        assertEquals(30, sanitizeMovementInterval(30))
        assertEquals(180, sanitizeMovementInterval(180))
        assertEquals(60, sanitizeMovementInterval(0))
        assertEquals(60, sanitizeMovementInterval(-15))
        assertEquals(60, sanitizeMovementInterval(45))
    }

    @Test fun `next movement reminder schedules from last activity or resets from now`() {
        val utc = ZoneId.of("UTC")
        val now = Instant.parse("2026-01-01T12:00:00Z")
        assertEquals(Instant.parse("2026-01-01T13:00:00Z"), nextMovementReminderInstant(null, 60, now, zone = utc))
        assertEquals(Instant.parse("2026-01-01T12:40:00Z"), nextMovementReminderInstant(Instant.parse("2026-01-01T11:40:00Z"), 60, now, zone = utc))
        assertEquals(Instant.parse("2026-01-01T12:30:00Z"), nextMovementReminderInstant(Instant.parse("2026-01-01T11:00:00Z"), 30, now, zone = utc))
        assertEquals(Instant.parse("2026-01-01T14:00:00Z"), nextMovementReminderInstant(Instant.parse("2026-01-01T12:15:00Z"), 120, now, zone = utc))
    }

    @Test fun `movement reminder is due only once inactivity reaches threshold`() {
        val utc = ZoneId.of("UTC")
        val last = Instant.parse("2026-01-01T10:00:00Z")
        assertFalse(isMovementReminderDue(null, 60, Instant.parse("2026-01-01T11:00:00Z"), zone = utc))
        assertFalse(isMovementReminderDue(last, 60, Instant.parse("2026-01-01T09:59:00Z"), zone = utc))
        assertFalse(isMovementReminderDue(last, 60, Instant.parse("2026-01-01T10:59:59Z"), zone = utc))
        assertTrue(isMovementReminderDue(last, 60, Instant.parse("2026-01-01T11:00:00Z"), zone = utc))
        assertTrue(isMovementReminderDue(last, 60, Instant.parse("2026-01-01T11:05:00Z"), zone = utc))
        assertTrue(isMovementReminderDue(last, 30, Instant.parse("2026-01-01T10:30:00Z"), zone = utc))
    }

    @Test fun `movement reminder respects sleeping hours and starts counting at active start`() {
        val utc = ZoneId.of("UTC")
        val lastNight = Instant.parse("2026-01-01T20:00:00Z")

        // Before 9:00 AM: not due, schedules for 9:00 AM + interval.
        assertFalse(isMovementReminderDue(lastNight, 60, Instant.parse("2026-01-02T03:00:00Z"), zone = utc))
        assertFalse(isMovementReminderDue(lastNight, 60, Instant.parse("2026-01-02T08:59:59Z"), zone = utc))
        assertEquals(
            Instant.parse("2026-01-02T10:00:00Z"),
            nextMovementReminderInstant(lastNight, 60, Instant.parse("2026-01-02T08:30:00Z"), zone = utc),
        )
        assertEquals(
            Instant.parse("2026-01-02T09:30:00Z"),
            nextMovementReminderInstant(lastNight, 30, Instant.parse("2026-01-02T08:30:00Z"), zone = utc),
        )

        // At 9:00 AM and 9:30 AM: overnight inactivity starts counting at 9:00 AM, so first due is 10:00 AM.
        assertFalse(isMovementReminderDue(lastNight, 60, Instant.parse("2026-01-02T09:00:00Z"), zone = utc))
        assertFalse(isMovementReminderDue(lastNight, 60, Instant.parse("2026-01-02T09:59:59Z"), zone = utc))
        assertEquals(
            Instant.parse("2026-01-02T10:00:00Z"),
            nextMovementReminderInstant(lastNight, 60, Instant.parse("2026-01-02T09:30:00Z"), zone = utc),
        )
        assertTrue(isMovementReminderDue(lastNight, 60, Instant.parse("2026-01-02T10:00:00Z"), zone = utc))

        // Pre-window activity (8:30 AM) still starts counting at 9:00 AM -> due at 10:00 AM.
        val earlyMorning = Instant.parse("2026-01-02T08:30:00Z")
        assertFalse(isMovementReminderDue(earlyMorning, 60, Instant.parse("2026-01-02T09:30:00Z"), zone = utc))
        assertTrue(isMovementReminderDue(earlyMorning, 60, Instant.parse("2026-01-02T10:00:00Z"), zone = utc))

        // End of window (9:00 PM inclusive): 8:00 PM + 1h fires at 9:00 PM; 8:01 PM + 1h rolls to next day 10:00 AM.
        assertEquals(
            Instant.parse("2026-01-02T21:00:00Z"),
            nextMovementReminderInstant(Instant.parse("2026-01-02T20:00:00Z"), 60, Instant.parse("2026-01-02T20:00:00Z"), zone = utc),
        )
        assertTrue(isMovementReminderDue(Instant.parse("2026-01-02T20:00:00Z"), 60, Instant.parse("2026-01-02T21:00:00Z"), zone = utc))
        assertFalse(isMovementReminderDue(Instant.parse("2026-01-02T20:00:00Z"), 60, Instant.parse("2026-01-02T21:00:01Z"), zone = utc))
        assertEquals(
            Instant.parse("2026-01-03T10:00:00Z"),
            nextMovementReminderInstant(Instant.parse("2026-01-02T20:01:00Z"), 60, Instant.parse("2026-01-02T20:01:00Z"), zone = utc),
        )
        assertEquals(
            Instant.parse("2026-01-03T10:00:00Z"),
            nextMovementReminderInstant(Instant.parse("2026-01-02T21:00:00Z"), 60, Instant.parse("2026-01-02T21:00:00Z"), zone = utc),
        )
        assertEquals(
            Instant.parse("2026-01-03T10:00:00Z"),
            nextMovementReminderInstant(Instant.parse("2026-01-02T20:00:00Z"), 60, Instant.parse("2026-01-02T22:30:00Z"), zone = utc),
        )
    }

    @Test fun `movement reminder handles custom, overnight, 24h, and too-short windows`() {
        val utc = ZoneId.of("UTC")
        // Custom daytime window 8:00 AM - 6:00 PM
        assertEquals(
            Instant.parse("2026-01-02T09:00:00Z"),
            nextMovementReminderInstant(
                Instant.parse("2026-01-01T17:30:00Z"), 60, Instant.parse("2026-01-01T17:30:00Z"),
                startMinutes = 8 * 60, endMinutes = 18 * 60, zone = utc,
            ),
        )

        // Overnight window 9:00 PM - 9:00 AM
        assertTrue(
            isMovementReminderDue(
                Instant.parse("2026-01-01T23:30:00Z"), 60, Instant.parse("2026-01-02T00:30:00Z"),
                startMinutes = 21 * 60, endMinutes = 9 * 60, zone = utc,
            ),
        )
        assertFalse(
            isMovementReminderDue(
                Instant.parse("2026-01-02T08:30:00Z"), 60, Instant.parse("2026-01-02T12:00:00Z"),
                startMinutes = 21 * 60, endMinutes = 9 * 60, zone = utc,
            ),
        )
        assertEquals(
            Instant.parse("2026-01-02T22:00:00Z"),
            nextMovementReminderInstant(
                Instant.parse("2026-01-02T08:30:00Z"), 60, Instant.parse("2026-01-02T08:30:00Z"),
                startMinutes = 21 * 60, endMinutes = 9 * 60, zone = utc,
            ),
        )

        // Equal start and end means active 24 hours
        assertTrue(movementWindowFitsInterval(9 * 60, 9 * 60, 180))
        assertEquals(
            Instant.parse("2026-01-02T03:00:00Z"),
            nextMovementReminderInstant(
                Instant.parse("2026-01-02T02:00:00Z"), 60, Instant.parse("2026-01-02T02:00:00Z"),
                startMinutes = 9 * 60, endMinutes = 9 * 60, zone = utc,
            ),
        )

        // Window shorter than interval cannot schedule
        assertFalse(movementWindowFitsInterval(9 * 60, 9 * 60 + 30, 60))
        assertNull(
            nextMovementReminderInstant(
                Instant.parse("2026-01-02T09:00:00Z"), 60, Instant.parse("2026-01-02T09:00:00Z"),
                startMinutes = 9 * 60, endMinutes = 9 * 60 + 30, zone = utc,
            ),
        )
    }

    @Test fun `movement active window keeps local time across DST changes`() {
        val ny = ZoneId.of("America/New_York")
        // Spring forward: 2026-03-07 8:30 PM EST (2026-03-08T01:30:00Z) -> next day 10:00 AM EDT (2026-03-08T14:00:00Z)
        assertEquals(
            Instant.parse("2026-03-08T14:00:00Z"),
            nextMovementReminderInstant(
                Instant.parse("2026-03-08T01:30:00Z"), 60, Instant.parse("2026-03-08T01:30:00Z"),
                zone = ny,
            ),
        )
        // Fall back: 2026-10-31 8:30 PM EDT (2026-11-01T00:30:00Z) -> next day 10:00 AM EST (2026-11-01T15:00:00Z)
        assertEquals(
            Instant.parse("2026-11-01T15:00:00Z"),
            nextMovementReminderInstant(
                Instant.parse("2026-11-01T00:30:00Z"), 60, Instant.parse("2026-11-01T00:30:00Z"),
                zone = ny,
            ),
        )
    }
}
