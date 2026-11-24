package com.makefit

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import org.junit.Rule
import org.junit.Test

class FieldCapitalizationTest {
    @get:Rule val compose = createComposeRule()

    private fun field(initial: String = "", capitalize: Boolean = true) {
        compose.setContent {
            var text by rememberSaveable { mutableStateOf(initial) }
            MaterialTheme { Field("Name", text, { text = it }, capitalizeFirst = capitalize) }
        }
    }

    @Test fun capitalizesOnlyTheFirstCharacter() {
        field()
        compose.onNodeWithText("Name").performTextInput("apple pie")
        compose.onNodeWithText("Name").assertTextEquals("Name", "Apple pie")
    }

    @Test fun deletingAndRetypingAllowsLowercase() {
        field()
        val input = compose.onNodeWithText("Name")
        input.performTextInput("a")
        input.assertTextEquals("Name", "A")
        input.performTextClearance()
        input.performTextInput("apple")
        input.assertTextEquals("Name", "apple")
    }

    @Test fun replacingFirstCharacterAllowsLowercase() {
        field()
        val input = compose.onNodeWithText("Name")
        input.performTextInput("apple")
        input.performTextReplacement("pple")
        input.performTextReplacement("apple")
        input.assertTextEquals("Name", "apple")
    }

    @Test fun existingLowercaseValuesStayUnchanged() {
        field(initial = "apple")
        val input = compose.onNodeWithText("Name")
        input.assertTextEquals("Name", "apple")
        input.performTextReplacement("apples")
        input.assertTextEquals("Name", "apples")
    }

    @Test fun ordinaryFieldsAreNotCapitalized() {
        field(capitalize = false)
        compose.onNodeWithText("Name").performTextInput("apple")
        compose.onNodeWithText("Name").assertTextEquals("Name", "apple")
    }

    @Test fun lowercaseOverrideSurvivesStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            var text by rememberSaveable { mutableStateOf("") }
            MaterialTheme { Field("Name", text, { text = it }, capitalizeFirst = true) }
        }
        compose.onNodeWithText("Name").performTextInput("a")
        compose.onNodeWithText("Name").performTextClearance()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Name").performTextInput("apple")
        compose.onNodeWithText("Name").assertTextEquals("Name", "apple")
    }
}
