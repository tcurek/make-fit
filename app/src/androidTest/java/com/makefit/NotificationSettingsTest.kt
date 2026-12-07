package com.makefit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before fun reset() { Reminders.save(context, ReminderSettings()) }
    @After fun cleanup() { Reminders.save(context, ReminderSettings()) }

    private fun showSettings() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) { NotificationSettingsSection() }
            }
        }
    }

    @Test fun remindersAreHiddenUntilMasterEnabled() {
        showSettings()
        compose.onNodeWithText("Enable notifications").assertIsOff()
        compose.onNodeWithText("Weight reminder").assertDoesNotExist()
        compose.onNodeWithText("Meal logging reminders").assertDoesNotExist()
        compose.onNodeWithText("Movement reminders").assertDoesNotExist()
    }

    @Test fun categoriesRevealDefaultsAndMealsCanBeSkipped() {
        Reminders.save(context, ReminderSettings(enabled = true))
        showSettings()
        compose.onNodeWithText("Weight reminder").performScrollTo().performClick()
        compose.onNodeWithText("8:00 AM").assertExists()
        compose.onNodeWithText("Meal logging reminders").performScrollTo().performClick()
        compose.onNodeWithText("9:00 AM").assertExists()
        compose.onNodeWithText("12:00 PM").assertExists()
        compose.onNodeWithText("6:00 PM").assertExists()
        compose.onAllNodesWithText("None")[0].performScrollTo().performClick()
        compose.runOnIdle {
            assertNull(Reminders.load(context).breakfastTime)
            assertEquals(720, Reminders.load(context).lunchTime)
        }
        compose.onNodeWithText("Enable notifications").performScrollTo().performClick()
        compose.onNodeWithText("Weight reminder").assertDoesNotExist()
        compose.runOnIdle {
            val saved = Reminders.load(context)
            assertFalse(saved.enabled)
            assertTrue(saved.weightEnabled)
            assertTrue(saved.mealsEnabled)
            assertNull(saved.breakfastTime)
        }
    }

    @Test fun reminderLabelsSitBesideTimeButtonsWithoutHelperText() {
        Reminders.save(context, ReminderSettings(enabled = true, weightEnabled = true, mealsEnabled = true))
        showSettings()
        compose.onNodeWithText("Daily reminders", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Choose one daily time", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Weight reminder time").assertDoesNotExist()
        listOf(
            "Remind me at" to "8:00 AM",
            "Breakfast remind me at" to "9:00 AM",
            "Lunch remind me at" to "12:00 PM",
            "Dinner remind me at" to "6:00 PM"
        ).forEach { (label, time) ->
            compose.onNodeWithText(label).performScrollTo()
            val labelBounds = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            val timeBounds = compose.onNodeWithText(time).fetchSemanticsNode().boundsInRoot
            assertTrue("$label should be left of its time button", labelBounds.right <= timeBounds.left)
            assertEquals(labelBounds.center.y, timeBounds.center.y, 1f)
        }
    }
    @Test fun settingsPersistIncludingNoneAndCustomTimes() {
        val settings = ReminderSettings(true, true, 487, true, null, 750, 1110, true, 120, 510, 1230)
        Reminders.save(context, settings)
        assertEquals(settings, Reminders.load(context))
        Reminders.save(context, settings.copy(enabled = false))
        assertTrue(Reminders.load(context).reminders().isEmpty())
        assertNull(Reminders.load(context).movementIntervalMinutes())
    }

    @Test fun movementReminderDefaultsOffAndDropdownSelectsInactivityInterval() {
        Reminders.save(context, ReminderSettings(enabled = true))
        showSettings()
        compose.onNodeWithText("Movement reminders").performScrollTo().assertIsOff()
        compose.onNodeWithText("Remind if inactive for").assertDoesNotExist()
        compose.onNodeWithText("Active from").assertDoesNotExist()
        compose.onNodeWithText("Active until").assertDoesNotExist()

        compose.onNodeWithText("Movement reminders").performClick()
        compose.onNodeWithText("Remind if inactive for").performScrollTo().assertExists()
        compose.onNodeWithText("1 hour").assertExists()
        compose.onNodeWithText("Active from").performScrollTo().assertExists()
        compose.onNodeWithText("9:00 AM").assertExists()
        compose.onNodeWithText("Active until").performScrollTo().assertExists()
        compose.onNodeWithText("9:00 PM").assertExists()
        compose.onNodeWithText("Active hours are shorter", substring = true).assertDoesNotExist()
        compose.runOnIdle {
            val saved = Reminders.load(context)
            assertTrue(saved.movementEnabled)
            assertEquals(60, saved.movementInactivityMinutes)
            assertEquals(540, saved.movementStartTime)
            assertEquals(1260, saved.movementEndTime)
        }

        compose.onNodeWithContentDescription("Remind if inactive for").performScrollTo().performClick()
        compose.onNodeWithText("30 mins").assertExists()
        compose.onNodeWithText("2 hours").assertExists()
        compose.onNodeWithText("3 hours").assertExists()
        compose.onNodeWithText("30 mins").performClick()
        compose.onNodeWithText("30 mins").assertExists()
        compose.runOnIdle {
            assertEquals(30, Reminders.load(context).movementInactivityMinutes)
        }

        compose.onNodeWithContentDescription("Remind if inactive for").performScrollTo().performClick()
        compose.onNodeWithText("3 hours").performClick()
        compose.onNodeWithText("3 hours").assertExists()
        compose.runOnIdle {
            assertEquals(180, Reminders.load(context).movementInactivityMinutes)
        }

        compose.onNodeWithText("Movement reminders").performScrollTo().performClick()
        compose.onNodeWithText("Remind if inactive for").assertDoesNotExist()
        compose.onNodeWithText("Active from").assertDoesNotExist()
        compose.onNodeWithText("Active until").assertDoesNotExist()
        compose.runOnIdle {
            val saved = Reminders.load(context)
            assertFalse(saved.movementEnabled)
            assertEquals(180, saved.movementInactivityMinutes)
            assertEquals(540, saved.movementStartTime)
            assertEquals(1260, saved.movementEndTime)
        }
    }

    @Test fun movementActiveHoursShowsWarningWhenShorterThanInterval() {
        Reminders.save(
            context,
            ReminderSettings(
                enabled = true,
                movementEnabled = true,
                movementInactivityMinutes = 120,
                movementStartTime = 9 * 60,
                movementEndTime = 10 * 60,
            ),
        )
        showSettings()
        compose.onNodeWithText("Active from").performScrollTo().assertExists()
        compose.onNodeWithText("9:00 AM").assertExists()
        compose.onNodeWithText("Active until").performScrollTo().assertExists()
        compose.onNodeWithText("10:00 AM").assertExists()
        compose.onNodeWithText("Active hours are shorter than the inactivity interval.")
            .performScrollTo()
            .assertExists()
    }
}
