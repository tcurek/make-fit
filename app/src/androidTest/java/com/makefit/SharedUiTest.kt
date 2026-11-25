package com.makefit

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class SharedUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun editorActionsStayVisibleForLongFormsAndErrorsRetainInput() {
        compose.setContent {
            MaterialTheme {
                var value by remember { mutableStateOf("Keep this value") }
                Editor("Long form", {}, { error("Check your details.") }) {
                    Field("Name", value, { value = it })
                    repeat(25) { Field("Detail $it", "", {}) }
                }
            }
        }
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsDisplayed().performClick()
        compose.onNodeWithText("Check your details.").assertIsDisplayed()
        compose.onNodeWithText("Name").performScrollTo()
        compose.onNodeWithText("Keep this value").assertExists()
        compose.onNodeWithText("Save").assertIsDisplayed()
    }

    @Test fun numericFieldsExplainInvalidInputOnBlur() {
        compose.setContent {
            MaterialTheme {
                var amount by remember { mutableStateOf("") }
                Column {
                    NumberField("Amount", amount, { amount = it })
                    Field("Note", "", {})
                }
            }
        }
        compose.onNodeWithText("Amount").performTextInput("invalid")
        compose.onNodeWithText("Note").performClick()
        compose.onNodeWithText("Enter a valid number.").assertIsDisplayed()
        compose.onNodeWithText("Amount").performTextReplacement("1.5")
        compose.onNodeWithText("Note").performClick()
        compose.onNodeWithText("Enter a valid number.").assertDoesNotExist()
    }

    @Test fun dateFieldUsesCalendarAndCancelLeavesDateUnchanged() {
        val initial = LocalDate.of(2026, 1, 15)
        var selected = initial
        compose.setContent {
            MaterialTheme { DateField("Record date", initial, { selected = it }) }
        }
        compose.onNodeWithText("Record date: $initial").performClick()
        compose.onNodeWithText("OK").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(initial, selected)
        compose.onNodeWithText("Record date: $initial").performClick()
        compose.onNodeWithText("OK").performClick()
        assertEquals(initial, selected)
    }
}
