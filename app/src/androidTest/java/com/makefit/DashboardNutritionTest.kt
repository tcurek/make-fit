package com.makefit

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import java.time.LocalDate
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardNutritionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun historyRangeSelectsOneOption() {
        compose.setContent {
            var days by remember { mutableStateOf(7) }
            MaterialTheme { HistoryRangePicker(LocalDate.of(2024, 2, 28), days) { days = it } }
        }
        compose.onNodeWithText("7 days").assertIsSelected()
        compose.onNodeWithText("30 days").performClick().assertIsSelected()
        compose.onNodeWithText("7 days").assertIsNotSelected()
        compose.onNodeWithText("90 days").performClick().assertIsSelected()
        compose.onNodeWithText("30 days").assertIsNotSelected()
    }

    @Test fun historyBarsExposeZeroAndMissingValues() {
        compose.setContent {
            MaterialTheme {
                HistoryChart("Protein", listOf("2024-02-26" to 0.0, "2024-02-27" to null, "2024-02-28" to 30.0), "g", bars = true)
            }
        }
        compose.onNodeWithContentDescription("Protein bar chart.", substring = true).assertExists()
        compose.onNodeWithText("Show accessible data list").performClick()
        compose.onNodeWithText("2024-02-26: 0 g").assertExists()
        compose.onNodeWithText("2024-02-27: Not recorded").assertExists()
        compose.onNodeWithText("2024-02-28: 30 g").assertExists()
    }

    @Test fun caloriesShowTargetAndUnderAmount() {
        compose.setContent { MaterialTheme { CalorieSummary(1500.0, 2000.0) } }
        compose.onNodeWithText("1500 kcal").assertExists()
        compose.onNodeWithText("/ 2000 kcal target").assertExists()
        compose.onNodeWithText("500 kcal under").assertExists()
    }

    @Test fun caloriesShowOverAmountWithZeroTarget() {
        compose.setContent { MaterialTheme { CalorieSummary(200.0, 0.0) } }
        compose.onNodeWithText("200 kcal over").assertExists()
    }

    @Test fun caloriesShowOnTarget() {
        compose.setContent { MaterialTheme { CalorieSummary(2000.0, 2000.0) } }
        compose.onNodeWithText("On target").assertExists()
    }

    @Test fun macrosShowLabeledEnergyPercentagesAndSharedBar() {
        compose.setContent { MaterialTheme { MacroSummary(Nutrition(carbs = 50.0, fat = 20.0, protein = 30.0)) } }
        compose.onNodeWithText("40%").assertExists()
        compose.onNodeWithText("36%").assertExists()
        compose.onNodeWithText("24%").assertExists()
        compose.onNodeWithContentDescription("Carbs 40%, Fat 36%, Protein 24%").assertExists()
    }

    @Test fun emptyNutritionHasNoTargetOrInventedMacroSplit() {
        compose.setContent {
            MaterialTheme {
                Column { CalorieSummary(0.0, null); MacroSummary(Nutrition()) }
            }
        }
        compose.onNodeWithText("No calorie target").assertExists()
        compose.onNodeWithText("Log food to see your macro split.").assertExists()
        compose.onAllNodesWithText("0%").assertCountEquals(3)
    }
}
