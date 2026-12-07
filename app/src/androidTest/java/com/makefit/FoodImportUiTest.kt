package com.makefit

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoodImportUiTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun promptInstructionsLinkSitsAboveInputAndCopiesToClipboardWithNotification() {
        val messages = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ImportFoodsSection(onImport = {}, onMessage = { messages += it })
                }
            }
        }

        val linkBounds = compose.onNodeWithText("Prompt instructions").fetchSemanticsNode().boundsInRoot
        val inputBounds = compose.onNodeWithText("Foods JSON").fetchSemanticsNode().boundsInRoot
        assertTrue("Prompt instructions link should sit above the input box", linkBounds.bottom <= inputBounds.top)

        compose.onNodeWithText("Prompt instructions").performClick()
        compose.runOnIdle {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            val copied = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
            assertEquals(FOOD_IMPORT_PROMPT_INSTRUCTIONS, copied)
            assertEquals(listOf("Prompt instructions copied to clipboard."), messages)
        }
    }

    @Test fun invalidJsonIsRejectedWithoutImportingAndRetainsInput() {
        var importCalls = 0
        val messages = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ImportFoodsSection(
                        onImport = { importCalls++ },
                        onMessage = { messages += it }
                    )
                }
            }
        }

        val invalidJson = """[{"name":"Oats","basisUnit":"g","basisQuantity":100,"photos":["abc"],"nutrition":{"calories":100,"protein":3,"carbs":20,"fat":2}}]"""
        compose.onNodeWithText("Foods JSON").performTextInput(invalidJson)
        compose.onNodeWithText("Import to library").performScrollTo().performClick()

        compose.onNodeWithText("Photos cannot be imported", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Foods JSON").assertTextContains("photos", substring = true)
        assertEquals(0, importCalls)
        assertTrue(messages.isEmpty())
    }

    @Test fun validJsonImportsFoodsClearsInputAndNotifiesUser() {
        val imported = mutableListOf<Food>()
        val messages = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ImportFoodsSection(
                        onImport = { imported += it },
                        onMessage = { messages += it }
                    )
                }
            }
        }

        val validJson = """[{"name":"Greek Yogurt","brand":"Fage","description":"0% fat","tags":["dairy","protein"],"basisUnit":"g","basisQuantity":100,"nutrition":{"calories":54,"protein":10.3,"carbs":3.0,"fat":0},"servings":[{"name":"cup","basisAmount":227}]}]"""
        compose.onNodeWithText("Foods JSON").performTextInput(validJson)
        compose.onNodeWithText("Import to library").performScrollTo().performClick()

        compose.waitUntil(5000) { messages.isNotEmpty() }
        assertEquals(1, imported.size)
        assertEquals("Greek Yogurt", imported.single().name)
        assertEquals("Fage", imported.single().brand)
        assertEquals(listOf("dairy", "protein"), imported.single().tags)
        assertTrue(imported.single().photos.isEmpty())
        assertEquals(listOf("Imported 1 food."), messages)
        compose.onNodeWithText("Foods JSON").assertTextEquals("Foods JSON", "")
    }
}
