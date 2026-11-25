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
        val settings = ReminderSettings(true, true, 487, true, null, 750, 1110)
        Reminders.save(context, settings)
        assertEquals(settings, Reminders.load(context))
        Reminders.save(context, settings.copy(enabled = false))
        assertTrue(Reminders.load(context).reminders().isEmpty())
    }
}
