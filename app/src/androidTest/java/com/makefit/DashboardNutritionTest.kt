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

    @Test fun historyRoundsSummaryAndAccessibleValues() {
        compose.setContent {
            MaterialTheme {
                HistoryChart("Weight trend", listOf("2024-02-26" to 72.2, "2024-02-27" to null, "2024-02-28" to 72.8), "kg")
            }
        }
        compose.onNodeWithText("2 recorded points. Range 72–73 kg. Latest 73 kg.").assertExists()
        compose.onNodeWithContentDescription("Range 72–73 kg. Latest 73 kg.", substring = true).assertExists()
        compose.onNodeWithText("Show accessible data list").performClick()
        compose.onNodeWithText("2024-02-26: 72 kg").assertExists()
        compose.onNodeWithText("2024-02-27: Not recorded").assertExists()
        compose.onNodeWithText("2024-02-28: 73 kg").assertExists()
    }

    @Test fun dashboardRoundsSmallWeightChangeToZero() {
        val state = Backup(weights = listOf(Weight("2024-02-26", 72.6), Weight("2024-02-28", 72.4)))
        compose.setContent {
            MaterialTheme { Column { DashboardScreen(state, LocalDate.of(2024, 2, 28)) } }
        }
        compose.onNodeWithText("0 kg between first and last recorded weights in this range.").assertExists()
    }

    @Test fun dashboardRoundsWeightChangeAfterConvertingToPounds() {
        val state = Backup(
            weights = listOf(Weight("2024-02-26", 72.6), Weight("2024-02-28", 71.8)),
            profile = Profile(weightUnit = WeightUnit.Lb)
        )
        compose.setContent {
            MaterialTheme { Column { DashboardScreen(state, LocalDate.of(2024, 2, 28)) } }
        }
        compose.onNodeWithText("-2 lb between first and last recorded weights in this range.").assertExists()
    }

    @Test fun caloriesShowTargetAndUnderAmount() {
        compose.setContent { MaterialTheme { CalorieSummary(1500.0, 2000.0) } }
        compose.onNodeWithText("1500 / 2000 cal").assertExists()
        compose.onNodeWithText("500 cal under").assertExists()
    }

    @Test fun caloriesShowOverAmountWithZeroTarget() {
        compose.setContent { MaterialTheme { CalorieSummary(200.0, 0.0) } }
        compose.onNodeWithText("200 cal over").assertExists()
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

    @Test fun macroPercentagesRoundToWholeNumbers() {
        compose.setContent { MaterialTheme { MacroSummary(Nutrition(carbs = 1.0, fat = 1.0, protein = 1.0)) } }
        compose.onAllNodesWithText("24%").assertCountEquals(2)
        compose.onNodeWithText("53%").assertExists()
        compose.onNodeWithContentDescription("Carbs 24%, Fat 53%, Protein 24%").assertExists()
    }

    @Test fun bodyWeightShowsOnlyRoundedCurrentAndTarget() {
        val state = Backup(
            weights = listOf(Weight("2024-02-27", 72.6), Weight("2024-03-01", 74.0)),
            profile = Profile(weightTarget = 65.4)
        )
        compose.setContent {
            MaterialTheme { Column { DayScreen(state, LocalDate.of(2024, 2, 28), {}, {}, {}) } }
        }
        compose.onNodeWithText("Current: 73 kg").assertExists()
        compose.onNodeWithText("Target: 65 kg").assertExists()
        compose.onNodeWithText("Latest recorded:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("from target", substring = true).assertDoesNotExist()
    }

    @Test fun bodyWeightRoundsAfterConvertingToPounds() {
        val state = Backup(weights = listOf(Weight("2024-02-28", 72.6)), profile = Profile(weightTarget = 65.4, weightUnit = WeightUnit.Lb))
        compose.setContent {
            MaterialTheme { Column { DayScreen(state, LocalDate.of(2024, 2, 28), {}, {}, {}) } }
        }
        compose.onNodeWithText("Current: 160 lb").assertExists()
        compose.onNodeWithText("Target: 144 lb").assertExists()
    }

    @Test fun bodyWeightHandlesMissingCurrentAndTarget() {
        compose.setContent {
            MaterialTheme { Column { DayScreen(Backup(), LocalDate.of(2024, 2, 28), {}, {}, {}) } }
        }
        compose.onNodeWithText("Current: Not recorded").assertExists()
        compose.onNodeWithText("Target: Not set").assertExists()
    }

    @Test fun emptyNutritionHasNoTargetOrInventedMacroSplit() {
        compose.setContent {
            MaterialTheme {
                Column { CalorieSummary(0.0, null); MacroSummary(Nutrition()) }
            }
        }
        compose.onNodeWithText("No calorie target").assertExists()
        compose.onNodeWithText("Log food to see your macro split.").assertDoesNotExist()
        compose.onAllNodesWithText("0%").assertCountEquals(3)
    }

    @Test fun daySectionsShowIcons() {
        compose.setContent {
            MaterialTheme { ScreenColumn { DayScreen(Backup(), LocalDate.of(2024, 2, 28), {}, {}, {}) } }
        }
        listOf("Quick log", "Calories", "Macros", "Steps", "Exercises", "Body weight").forEach { title ->
            compose.onNodeWithTag("section-icon-$title", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun nutritionDisplaysRoundCaloriesAndMacrosToOneDecimalPlace() {
        val nutrition = Nutrition(calories = 123.46, protein = 10.66, carbs = 20.04, fat = 4.95)
        compose.setContent {
            MaterialTheme {
                ScreenColumn {
                    CalorieSummary(123.46, 200.0)
                    MacroSummary(nutrition)
                    NutritionText(nutrition)
                }
            }
        }
        compose.onNodeWithText("123.5 / 200 cal").assertExists()
        compose.onNodeWithText("76.5 cal under").assertExists()
        compose.onNodeWithText("20 g").assertExists()
        compose.onNodeWithText("5 g").assertExists()
        compose.onNodeWithText("10.7 g").assertExists()
        compose.onNodeWithText("123.5 cal").assertExists()
        compose.onNodeWithText("P 10.7 g • C 20 g • F 5 g").assertExists()
    }

    @Test fun csvExportSectionOmitsRemovedHelperTexts() {
        compose.setContent {
            MaterialTheme { ScreenColumn { CsvExportSection(onExport = {}) } }
        }
        compose.onNodeWithText("Export CSV").assertExists()
        compose.onNodeWithText("Save weight, meals", substring = true).assertDoesNotExist()
        compose.onNodeWithText("CSV files contain personal data", substring = true).assertDoesNotExist()
    }

    @Test fun settingsHidesLoggedWeightListAndShowsSectionIcons() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, FitDatabase::class.java).build()
        val repo = Repository(db)
        val date = LocalDate.of(2026, 2, 15)
        val state = Backup(
            weights = listOf(
                Weight("2026-02-14", 72.0, "Yesterday"),
                Weight("2026-02-15", 71.5, "Today")
            )
        )
        try {
            compose.setContent {
                MaterialTheme {
                    ScreenColumn {
                        ProfileScreen(state, date, repo, {}, {}, {}, {}, {})
                    }
                }
            }
            compose.onNodeWithText("2026-02-14 · 72 kg · Yesterday").assertDoesNotExist()
            compose.onNodeWithText("2026-02-15 · 72 kg · Today").assertDoesNotExist()
            compose.onNodeWithText("Delete weight for 2026-02-15").performScrollTo().assertIsDisplayed()
            listOf("Personal goals", "Step tracking", "Notifications", "Weight records", "Import foods", "Export CSV", "Your data stays with you").forEach { title ->
                compose.onNodeWithTag("section-icon-$title", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            }
        } finally {
            db.close()
        }
    }
}
