package com.makefit

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.NumberFormat
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class StepsUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun dayPageUsesSelectedDatesSteps() {
        val state = Backup(steps = listOf(DailySteps("2026-01-02", 1234), DailySteps("2026-01-03", 4567)))
        compose.setContent { MaterialTheme { ScreenColumn {
            DayScreen(state, LocalDate.parse("2026-01-02"), {}, {}, {})
        } } }
        compose.onNodeWithText("${NumberFormat.getIntegerInstance().format(1234)} steps").assertExists()
        compose.onNodeWithText("${NumberFormat.getIntegerInstance().format(4567)} steps").assertDoesNotExist()
    }
    @Test fun missingDayDoesNotInventZeroSteps() {
        compose.setContent { MaterialTheme { DailyStepsCard(emptyList(), LocalDate.parse("2026-01-02")) } }
        compose.onNodeWithText("No steps recorded").assertExists()
    }
    @Test fun dashboardIncludesAccessibleDailyStepGraph() {
        compose.setContent { MaterialTheme { Column {
            DashboardScreen(Backup(steps = listOf(DailySteps("2026-01-03", 1234))), LocalDate.parse("2026-01-03"))
        } } }
        compose.onNodeWithText("Daily steps").assertExists()
        compose.onNodeWithContentDescription("Daily steps bar chart.", substring = true).assertExists()
    }
    @Test fun stepGraphListsMissingZeroAndPositiveDays() {
        compose.setContent { MaterialTheme {
            HistoryChart("Daily steps", stepHistory(listOf(DailySteps("2026-01-02"), DailySteps("2026-01-03", 1234)), LocalDate.parse("2026-01-03"), 3), "steps", bars = true)
        } }
        compose.onNodeWithText("Show accessible data list").performClick()
        compose.onNodeWithText("2026-01-01: Not recorded").assertExists()
        compose.onNodeWithText("2026-01-02: 0 steps").assertExists()
        compose.onNodeWithText("2026-01-03: 1234 steps").assertExists()
    }
    @Test fun clickingStepsCardOnDayOpensHourlyBreakdown() {
        var opened = 0
        val state = Backup(steps = listOf(DailySteps("2026-01-03", 1234, mapOf(9 to 1234))))
        compose.setContent { MaterialTheme { ScreenColumn {
            DayScreen(state, LocalDate.parse("2026-01-03"), {}, {}, {}, onSteps = { opened++ })
        } } }
        compose.onNodeWithText("View by hour →").assertDoesNotExist()
        compose.onNodeWithText("Steps").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }
    @Test fun hourlyBreakdownShowsCurvedGraphSummaryAndDataList() {
        val date = LocalDate.parse("2026-01-03")
        val steps = listOf(DailySteps("2026-01-03", 1500, mapOf(8 to 500, 17 to 1000)))
        var backed = false
        compose.setContent { MaterialTheme { ScreenColumn {
            StepsBreakdownScreen(steps, date, back = { backed = true })
        } } }
        val fmt = NumberFormat.getIntegerInstance()
        compose.onNodeWithText("Steps by hour").assertExists()
        compose.onNodeWithText("${fmt.format(1500)} steps").assertExists()
        compose.onNodeWithText("5 PM").assertExists()
        compose.onNodeWithContentDescription("Steps by hour curved line graph.", substring = true).assertExists()
        compose.onNodeWithText("Show hourly data").performScrollTo().performClick()
        compose.onNodeWithText("8 AM – 9 AM").performScrollTo().assertExists()
        compose.onNodeWithText("${fmt.format(500)} steps").assertExists()
        compose.onNodeWithText("Back to Day").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, backed) }
    }
    @Test fun hourlyBreakdownHandlesEmptyAndLegacyDaysGracefully() {
        val date = LocalDate.parse("2026-01-03")
        compose.setContent { MaterialTheme { ScreenColumn {
            StepsBreakdownScreen(listOf(DailySteps("2026-01-03", 800)), date, back = {})
        } } }
        compose.onNodeWithText("Hourly breakdown was not recorded for this day.").assertExists()
    }
    @Test fun dayStepsCardShowsTargetProgressAndHasNoPauseButton() {
        val fmt = NumberFormat.getIntegerInstance()
        val date = LocalDate.parse("2026-01-03")
        compose.setContent { MaterialTheme { ScreenColumn {
            DailyStepsCard(listOf(DailySteps("2026-01-03", 3500)), date, target = 10000)
        } } }
        compose.onNodeWithText("${fmt.format(3500)} steps").assertExists()
        compose.onNodeWithText("${fmt.format(6500)} to ${fmt.format(10000)} step target").assertExists()
        compose.onNodeWithText("Pause step tracking").assertDoesNotExist()
        compose.onNodeWithText("Enable step tracking").assertDoesNotExist()
    }
    @Test fun dayStepsCardShowsTargetReachedWhenMet() {
        val fmt = NumberFormat.getIntegerInstance()
        val date = LocalDate.parse("2026-01-03")
        compose.setContent { MaterialTheme { ScreenColumn {
            DailyStepsCard(listOf(DailySteps("2026-01-03", 10500)), date, target = 10000)
        } } }
        compose.onNodeWithText("${fmt.format(10500)} steps").assertExists()
        compose.onNodeWithText("Target reached · ${fmt.format(10000)} steps").assertExists()
    }
    @Test fun profileEditorSavesOptionalDailyTargetSteps() {
        var saved: Profile? = null
        compose.setContent { MaterialTheme {
            ProfileEditor(Profile(name = "Sam"), dismiss = {}, save = { saved = it })
        } }
        compose.onNodeWithText("Daily target steps").performScrollTo().performTextInput("8000")
        compose.onNodeWithText("Daily target steps").assertTextContains("8000")
        compose.onNodeWithText("Save").assertIsDisplayed().performClick()
        compose.waitUntil(5000) { saved != null }
        assertEquals(8000, saved!!.stepTarget)
    }
    @Test fun profileSettingsRendersStepTrackingSection() {
        compose.setContent { MaterialTheme { ScreenColumn { StepTrackingSettingsSection() } } }
        compose.onNodeWithText("Step tracking").assertExists()
    }
    @Test fun dayStepsCardShowsKmTraveledAndMinsMoving() {
        val date = LocalDate.parse("2026-01-03")
        val daily = DailySteps("2026-01-03", 1500, mapOf(8 to 500, 17 to 1000), mapOf(8 to 6, 17 to 12))
        compose.setContent { MaterialTheme { ScreenColumn {
            DailyStepsCard(listOf(daily), date)
        } } }
        compose.onNodeWithText("Km traveled").assertExists()
        compose.onNodeWithText("1.14 km").assertExists()
        compose.onNodeWithText("Est. from steps").assertDoesNotExist()
        compose.onNodeWithText("Mins moving").assertExists()
        compose.onNodeWithText("18 mins").assertExists()
        compose.onNodeWithText("Active step time").assertDoesNotExist()
        compose.onNodeWithText("phone steps", substring = true).assertDoesNotExist()
    }
    @Test fun hourlyBreakdownShowsKmTraveledAndMinsMovingWithoutHourlyMovingGraph() {
        val date = LocalDate.parse("2026-01-03")
        val steps = listOf(DailySteps("2026-01-03", 1500, mapOf(8 to 500, 17 to 1000), mapOf(8 to 6, 17 to 12)))
        compose.setContent { MaterialTheme { ScreenColumn {
            StepsBreakdownScreen(steps, date, back = {})
        } } }
        compose.onNodeWithText("Km traveled").assertExists()
        compose.onNodeWithText("1.14 km").assertExists()
        compose.onNodeWithText("Est. from steps").assertDoesNotExist()
        compose.onNodeWithText("Mins moving").assertExists()
        compose.onNodeWithText("18 mins").assertExists()
        compose.onNodeWithText("Active step time").assertDoesNotExist()
        compose.onNodeWithText("phone steps", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Mins moving by hour").assertDoesNotExist()
        compose.onNodeWithContentDescription("Mins moving by hour bar graph.", substring = true).assertDoesNotExist()
    }
}
