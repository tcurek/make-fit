package com.makefit

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NutritionBreakdownUiTest {
    @get:Rule val compose = createComposeRule()
    private val date = LocalDate.of(2024, 2, 28)

    @Test fun bothDayNutritionCardsOpenBreakdown() {
        var opened = 0
        compose.setContent {
            MaterialTheme {
                ScreenColumn { DayScreen(Backup(), date, {}, {}, {}, onNutrition = { opened++ }) }
            }
        }
        compose.onNodeWithText("View by meal time →").assertDoesNotExist()
        compose.onNodeWithText("Calories").performScrollTo().performClick()
        compose.onNodeWithText("Macros").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, opened) }
    }

    @Test fun breakdownShowsMealTotalsForSelectedDateAndBackAction() {
        val food = Food(name = "Example", nutrition = Nutrition(calories = 200.0, protein = 10.0, carbs = 30.0, fat = 4.0))
        val state = Backup(entries = listOf(
            food.log(date, "Breakfast", 100.0, "g"),
            food.log(date, "Dinner", 300.0, "g"),
            food.log(date.minusDays(1), "Lunch", 500.0, "g")
        ))
        var backed = false
        compose.setContent { MaterialTheme { ScreenColumn { NutritionBreakdownScreen(state, date) { backed = true } } } }
        compose.onNodeWithText("800 cal").assertExists()
        compose.onNodeWithText("200 cal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("25% of daily calories").assertExists()
        compose.onNodeWithText("P 10 g • C 30 g • F 4 g").assertExists()
        compose.onNodeWithText("600 cal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("75% of daily calories").assertExists()
        compose.onNodeWithText("Back to Day").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, backed) }
    }

    @Test fun emptyBreakdownShowsZeroTotalsWithoutEmptyBanner() {
        compose.setContent { MaterialTheme { ScreenColumn { NutritionBreakdownScreen(Backup(), date) {} } } }
        compose.onNodeWithText("No food logged for this day yet.", substring = true).assertDoesNotExist()
        compose.onAllNodesWithText("0 cal").assertCountEquals(5)
        compose.onNodeWithText("Snack").performScrollTo().assertIsDisplayed()
    }
}
