package com.makefit

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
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
}
