package com.makefit

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PhotosAndWeightUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptyPhotoSquareOffersPhotosAndCamera() {
        compose.setContent { MaterialTheme { FoodPhotos(emptyList(), {}) } }
        compose.onNodeWithContentDescription("Add food photo").performClick()
        compose.onNodeWithText("Choose from photos").assertIsDisplayed()
        compose.onNodeWithText("Take photo").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Photos (0/5)").assertExists()
    }

    @Test fun fivePhotosHideAddButtonAndRemovalRestoresIt() {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        bitmap.recycle()
        val photo = Base64.encodeToString(bytes, Base64.NO_WRAP)
        compose.setContent {
            var photos by remember { mutableStateOf(List(5) { photo }) }
            MaterialTheme { FoodPhotos(photos, { photos = it }) }
        }
        compose.onNodeWithContentDescription("Add food photo").assertDoesNotExist()
        compose.onNodeWithContentDescription("Remove photo 1").performClick()
        compose.onNodeWithText("Photos (4/5)").assertExists()
        compose.onNodeWithContentDescription("Add food photo").assertExists()
    }

    @Test fun libraryCardLoadsSnapshotAndUpdatesWhenPhotoChanges() {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        bitmap.recycle()
        val photo = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val food = mutableStateOf(Food(name = "Snapshot oats", brand = "Pantry", photos = listOf(photo)))
        compose.setContent { MaterialTheme { LibraryFoodCard(food.value) {} } }
        compose.waitUntil(5000) { compose.onAllNodesWithContentDescription("Photo of Snapshot oats").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Photo of Snapshot oats").assertIsDisplayed()
        compose.onNodeWithText("Snapshot oats").assertIsDisplayed()
        compose.onNodeWithText("Pantry").assertIsDisplayed()
        compose.runOnIdle { food.value = food.value.copy(photos = emptyList()) }
        compose.onNodeWithContentDescription("No photo for Snapshot oats").assertIsDisplayed()
        compose.onNodeWithContentDescription("Photo of Snapshot oats").assertDoesNotExist()
    }

    @Test fun libraryCardUsesDefaultForUnreadablePhoto() {
        compose.setContent { MaterialTheme { LibraryFoodCard(Food(name = "Unreadable oats", photos = listOf("invalid image"))) {} } }
        compose.onNodeWithContentDescription("No photo for Unreadable oats").assertIsDisplayed()
    }

    @Test fun poundsEntrySavesKilogramsAndUnitPreference() {
        var saved: Weight? = null
        var selected: WeightUnit? = null
        compose.setContent {
            MaterialTheme {
                WeightEditor(null, LocalDate.of(2026, 1, 1), {}, { weight, unit -> saved = weight; selected = unit })
            }
        }
        compose.onNodeWithText("kg").performClick()
        compose.onNodeWithText("lb").performClick()
        compose.onNodeWithText("Weight (lb)").performTextInput("100")
        compose.onNodeWithText("Save").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(45.359237, saved!!.kg, 0.000001)
            assertEquals(WeightUnit.Lb, selected)
        }
    }
}
