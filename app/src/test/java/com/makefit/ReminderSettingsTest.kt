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
        assertTrue(settings.reminders().isEmpty())
        assertEquals(480, settings.weightTime)
        assertEquals(540, settings.breakfastTime)
        assertEquals(720, settings.lunchTime)
        assertEquals(1080, settings.dinnerTime)
    }

    @Test fun `master switch gates all reminders without losing times`() {
        val settings = ReminderSettings(enabled = true, weightEnabled = true, mealsEnabled = true)
        assertEquals(mapOf(1 to 480, 2 to 540, 3 to 720, 4 to 1080), settings.reminders())
        assertTrue(settings.copy(enabled = false).reminders().isEmpty())
        assertEquals(settings.reminders(), settings.copy(enabled = false).copy(enabled = true).reminders())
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
}
