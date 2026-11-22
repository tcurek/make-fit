package com.makefit

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@RunWith(AndroidJUnit4::class)
class DateNavigationUiTest {
    @get:Rule val compose = createComposeRule()
    private val initial = LocalDate.of(2024, 2, 28)
    private fun label(date: LocalDate) = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))

    private fun show() {
        compose.setContent {
            var date by remember { mutableStateOf(initial) }
            MaterialTheme { DateNavigation(date) { date = it } }
        }
    }

    @Test fun weekSelectionUpdatesHeaderAndSelectedCircle() {
        show()
        val next = initial.minusDays(1)
        compose.onNodeWithContentDescription(label(initial)).assertIsSelected()
        compose.onNodeWithContentDescription(label(next)).performClick().assertIsSelected()
        compose.onNodeWithContentDescription(label(initial)).assertIsNotSelected()
        compose.onNodeWithText(next.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))).assertExists()
    }

    @Test fun todayThenCancelKeepsOriginalDate() {
        show()
        compose.onNodeWithContentDescription("Choose date", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription(label(initial)).assertIsSelected()
    }

    @Test fun todayThenOkSynchronizesWeekAndHeader() {
        show()
        compose.onNodeWithContentDescription("Choose date", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Today").assertExists()
        compose.onNodeWithContentDescription(label(LocalDate.now())).assertIsSelected()
        compose.onNodeWithContentDescription("Choose date", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription(label(LocalDate.now())).assertIsSelected()
    }
}
