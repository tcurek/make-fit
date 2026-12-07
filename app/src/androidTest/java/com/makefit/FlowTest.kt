package com.makefit

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    @Before fun setup() {
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db").addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
        runBlocking { db.clearAllTables() }; db.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10000) { compose.onAllNodesWithText("Your day, at a glance").fetchSemanticsNodes().isNotEmpty() }
    }
    @After fun close() { scenario.close() }
    private fun await(text: String) {
        try {
            compose.waitUntil(10000) { compose.onAllNodesWithText(text, substring = false).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
            roots.fetchSemanticsNodes().indices.forEach { roots[it].printToLog("MAKEFIT_TEST") }
            throw e
        }
    }
    private fun click(text: String) {
        val matcher = hasText(text) and hasClickAction() and !hasSetTextAction()
        val node = compose.onNode(matcher)
        val lazyList = hasScrollToIndexAction()
        if (compose.onAllNodes(matcher and hasAnyAncestor(lazyList)).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNode(lazyList).performScrollToNode(matcher)
        } else if (compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) node.performScrollTo()
        node.performClick()
    }
    private fun openLibrary() { click("Food & meal library") }
    private fun openMeal(meal: String) {
        if (compose.onAllNodesWithContentDescription("Back to meals").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithContentDescription("Back to meals").performClick()
        }
        compose.onNodeWithContentDescription("View $meal details").performScrollTo().performClick()
    }
    private fun closeMeal() { compose.onNodeWithContentDescription("Close meal details").performClick() }
    private fun input(label: String, value: String) { compose.onNodeWithText(label).performScrollTo().performTextInput(value) }
    @Test fun createFoodFromMealSearchContinuesDirectlyToLogging() {
        click("Meals")
        compose.onNodeWithContentDescription("Add food to Breakfast").performScrollTo().performClick()
        click("Create a new food")
        await("New food")
        input("Food title (required)", "Quick oats")
        input("Calories (cal)", "100")
        input("Protein (g)", "3")
        input("Carbs (g)", "15")
        input("Fat (g)", "2")
        click("Save")
        await("Log Quick oats")
        click("Save")
        openMeal("Breakfast")
        compose.onNodeWithText("Quick oats • 100 g").assertExists()
    }

    @Test fun createExerciseWithoutLeavingWorkoutSession() {
        click("Workouts")
        click("New session")
        click("Create a new exercise")
        input("Exercise name", "Quick squat")
        // The exercise editor is stacked above the still-open session editor.
        compose.onAllNodesWithText("Save").onLast().assertIsDisplayed().performClick()
        await("1. Quick squat")
        click("Save")
        await("Daily sessions")
        compose.onNodeWithText("Quick squat").assertExists()
    }

    @Test fun dayAndDashboardHaveSeparateContent() {
        compose.onNodeWithText("Day").assertIsSelected()
        compose.onNodeWithText("Add food").assertExists()
        compose.onNodeWithText("Dashboard").performClick()
        compose.onNodeWithText("Your trends").assertExists()
        compose.onNodeWithText("7 days").assertIsSelected()
        compose.onNodeWithText("Your day, at a glance").assertDoesNotExist()
        compose.onNodeWithText("Add food").assertDoesNotExist()
        compose.onNodeWithText("90 days").performClick().assertIsSelected()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("Your day, at a glance").assertExists()
        compose.onNodeWithText("Record weight").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dashboard").performClick()
        compose.onNodeWithText("90 days").assertIsSelected()
    }

    @Test fun libraryHasItsOwnSearchableScrollableViewAndReturnsToMeals() {
        scenario.close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db")
            .addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
        runBlocking {
            repeat(40) { db.dao().food(Food(name = "Library food ${it.toString().padStart(2, '0')}")) }
        }
        db.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await("Your day, at a glance")
        compose.onNodeWithText("Meals").performClick()
        compose.onNodeWithText("Search food, meal, brand or tag").assertDoesNotExist()
        compose.onNodeWithText("Library food 00").assertDoesNotExist()
        openLibrary()
        compose.onNodeWithText("Manage reusable", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Add food").assertIsDisplayed()
        compose.onNodeWithText("Add meal").assertIsDisplayed()
        compose.onNodeWithText("Meals").assertIsSelected()
        compose.onNodeWithContentDescription("View Breakfast details").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Library food 39"))
        compose.onNodeWithText("Library food 39").assertIsDisplayed()
        compose.onNodeWithText("Search food, meal, brand or tag").performTextInput("food 12")
        compose.onNodeWithText("Library food 12").assertIsDisplayed()
        compose.onNodeWithContentDescription("No photo for Library food 12").assertIsDisplayed()
        compose.onNodeWithText("Library food 39").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back to meals").performClick()
        compose.onNodeWithContentDescription("View Breakfast details").assertExists()
        compose.onNodeWithText("Search food, meal, brand or tag").assertDoesNotExist()
    }

    @Test fun mealPickerShowsPeriodRecentsThenSearchesNamesAndTagsAsYouType() {
        scenario.close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db")
            .addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
        val oats = Food(name = "Oats")
        val rice = Food(name = "Rice", tags = listOf("Quick"))
        runBlocking {
            db.dao().food(oats); db.dao().food(rice)
            db.dao().entry(oats.log(java.time.LocalDate.now().minusDays(1), "Lunch", 100.0, "g"))
            db.dao().entry(rice.log(java.time.LocalDate.now().minusDays(1), "Breakfast", 100.0, "g"))
        }
        db.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await("Your day, at a glance")
        compose.onNodeWithText("Meals").performClick()
        compose.onNodeWithContentDescription("Add food to Lunch").performScrollTo().assertTextContains("Add").performClick()
        await("Recent foods & saved meals")
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithContentDescription("Add Oats to Lunch").assertExists()
        compose.onNodeWithContentDescription("Add Rice to Lunch").assertDoesNotExist()
        val search = compose.onNodeWithText("Search foods and meals")
        search.assertIsDisplayed().performTextInput("q")
        compose.onNodeWithContentDescription("Add Oats to Lunch").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add Rice to Lunch").assertExists()
        search.performTextInput("uick")
        compose.onNodeWithContentDescription("Add Rice to Lunch").assertExists()
        search.performTextInput("z")
        compose.onNodeWithContentDescription("Add Rice to Lunch").assertDoesNotExist()
        compose.onNodeWithText("No matching foods or meals.").assertExists()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithContentDescription("Add Oats to Lunch").assertExists()
        compose.onNodeWithContentDescription("Add Rice to Lunch").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close food search").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithContentDescription("Add food to Dinner").performScrollTo().performClick()
        await("No history yet")
        compose.onNodeWithContentDescription("Close food search").performClick()
        compose.onNodeWithContentDescription("Add food to Lunch").performScrollTo().performClick()
        compose.onNodeWithText("Search foods and meals").performTextInput("ri")
        compose.onNodeWithContentDescription("Add Rice to Lunch").performClick()
        click("Save")
        compose.onNodeWithText("Rice • 100 g").assertDoesNotExist()
        openMeal("Lunch")
        await("Rice • 100 g")
        closeMeal()
        runBlocking {
            val verify = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db")
                .addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
            try {
                Assert.assertEquals("Lunch", verify.dao().allEntries().single { it.date == java.time.LocalDate.now().toString() }.meal)
            } finally { verify.close() }
        }
    }

    @Test fun mealCardsSummarizeEntriesAndOpenLiveDetails() {
        scenario.close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db")
            .addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
        val oats = Food(name = "Summary oats", nutrition = Nutrition(400.0, 10.0, 60.0, 8.0))
        val bowl = SavedMeal(name = "Summary bowl", foods = listOf(MealFood(oats, 50.0, "g")))
        runBlocking {
            db.dao().entry(oats.log(java.time.LocalDate.now(), "Breakfast", 100.0, "g"))
            db.dao().entry(bowl.log(java.time.LocalDate.now(), "Breakfast", 0.5))
        }
        db.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await("Your day, at a glance")
        compose.onNodeWithText("Meals").performClick()
        compose.onNodeWithText("1 food · 1 meal logged").assertExists()
        compose.onNodeWithText("Summary oats • 100 g").assertDoesNotExist()
        compose.onNodeWithText("Summary bowl • 0.5 meal").assertDoesNotExist()
        compose.onNodeWithText("Edit portion").assertDoesNotExist()
        openMeal("Breakfast")
        compose.onNodeWithText("Summary oats • 100 g").assertExists()
        compose.onNodeWithText("Summary bowl • 0.5 meal").assertExists()
        compose.onNodeWithText("Summary oats · 25 g").assertExists()
        compose.onAllNodesWithText("Duplicate")[0].performScrollTo().performClick()
        await("2 foods · 1 meal logged")
        closeMeal()
        compose.onNodeWithText("2 foods · 1 meal logged").assertExists()
        openMeal("Dinner")
        compose.onNodeWithText("Nothing here yet. Add a food or saved meal to get started.").assertExists()
        compose.onNodeWithText("Add food").performClick()
        compose.onNodeWithText("Add to Dinner").assertExists()
        compose.onNodeWithContentDescription("Close food search").performClick()
        compose.onNodeWithContentDescription("Close meal details").assertExists()
        closeMeal()
    }

    @Test fun createMealSearchAndLogHalfWithIngredientAmounts() {
        scenario.close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db")
            .addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
        runBlocking {
            db.dao().food(Food(name = "Oats", nutrition = Nutrition(400.0)))
            db.dao().food(Food(name = "Milk", basisUnit = "ml", nutrition = Nutrition(50.0)))
        }
        db.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await("Your day, at a glance")
        compose.onNodeWithText("Meals").performClick()
        click("Meal")
        input("Meal name", "Morning bowl")
        click("Add Oats")
        await("Food quantity")
        compose.onNodeWithText("Food quantity").performScrollTo().performTextReplacement("50")
        click("Add food")
        click("Add Milk")
        await("Food quantity")
        compose.onNodeWithText("Food quantity").performScrollTo().performTextReplacement("200")
        click("Add food")
        click("Save")
        openLibrary()
        await("Log meal")
        compose.onNodeWithContentDescription("Back to meals").performClick()
        compose.onNodeWithContentDescription("Add food to Lunch").performScrollTo().performClick()
        compose.onNodeWithText("Search foods and meals").performTextInput("morning")
        compose.onNodeWithContentDescription("Add Morning bowl to Lunch").performClick()
        compose.onNodeWithText("Number of meals").performTextReplacement("0.5")
        compose.onNodeWithText("Oats · 25 g").assertExists()
        compose.onNodeWithText("Milk · 100 ml").assertExists()
        click("Save")
        compose.onNodeWithText("Morning bowl • 0.5 meal").assertDoesNotExist()
        openMeal("Lunch")
        await("Morning bowl • 0.5 meal")
        compose.onNodeWithText("Oats · 25 g").assertExists()
        compose.onNodeWithText("Milk · 100 ml").assertExists()
        closeMeal()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("150 cal").assertExists()
    }

    @Test fun foodLoggingAndPortionValidation() {
        compose.onNodeWithText("Meals").performClick()
        click("Food")
        input("Food title (required)", "Test oats"); input("Calories (cal)", "400"); input("Protein (g)", "10"); input("Carbs (g)", "60"); input("Fat (g)", "8")
        click("Save")
        openLibrary()
        await("Log food")
        click("Log food")
        compose.onNodeWithText("Quantity").performTextReplacement("0")
        click("Save")
        await("Portion must be a finite positive number.")
        compose.onNodeWithText("Portion must be a finite positive number.").assertExists()
        compose.onNodeWithText("Quantity").assertTextContains("0")
        compose.onNodeWithText("Quantity").performTextReplacement("50")
        click("Save")
        compose.onNodeWithText("Edit portion").assertDoesNotExist()
        openMeal("Breakfast")
        await("Edit portion")
        closeMeal()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("200 cal").assertExists()
        compose.onNodeWithText("No calorie target").assertExists()
        compose.onNodeWithText("Small steps. A clearer picture.").assertDoesNotExist()
        compose.onNodeWithText("Meals").performClick()
        openMeal("Breakfast")
        click("Delete entry")
        click("Delete")
        closeMeal()
        await("Undo")
        compose.onNodeWithText("Undo").performClick()
        openMeal("Breakfast")
        await("Edit portion")
        closeMeal()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("200 cal").assertExists()
    }
    @Test fun eggLabelSupportsFractionalPortionsAndWeightWithoutVolume() {
        compose.onNodeWithText("Meals").performClick()
        click("Food")
        input("Food title (required)", "Large egg")
        input("Description (optional)", "One large egg")
        compose.onNodeWithText("Serving size (required)").performScrollTo().performTextReplacement("1")
        compose.onNodeWithContentDescription("Serving unit").performScrollTo().performClick(); click("Custom unit")
        compose.onNodeWithText("Serving units (e.g. g, ml, egg, slice)").performScrollTo().performTextReplacement("egg")
        input("Calories (cal)", "72"); input("Protein (g)", "6")
        input("Carbs (g)", "0.4"); input("Fat (g)", "5")
        input("One label serving equals (unit=quantity)", "g=50")
        click("Save"); openLibrary(); await("Log food"); click("Log food")
        compose.onNodeWithText("Portions").assertTextContains("1")
        listOf("1", "5", ".5", "1.5", "1.25").forEach { value ->
            compose.onNodeWithText("Portions").performScrollTo().performTextReplacement(value)
            compose.onNodeWithText("Portions").assertTextContains(value)
        }
        compose.onNodeWithText("Quantity").assertTextContains("1.25")
        compose.onNodeWithText("Portions").performTextReplacement("1.5")
        click("Breakfast"); click("Lunch"); click("Save")
        openMeal("Lunch"); await("Edit portion")
        compose.onNodeWithText("Large egg • 1.5 egg").assertExists()
        click("Edit portion")
        click("egg")
        compose.onNodeWithText("l").assertDoesNotExist()
        click("Grams (g)")
        compose.onNodeWithText("Quantity").performScrollTo().performTextReplacement("100")
        click("Save"); await("Edit portion")
        closeMeal()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("144 cal").assertExists()
    }
    @Test fun standardUnitsFractionalServingsAndConfirmedFoodDeletion() {
        compose.onNodeWithText("Meals").performClick()
        click("Food")
        input("Food title (required)", "Test apple")
        compose.onNodeWithContentDescription("Serving unit").performScrollTo().performClick(); click("medium")
        compose.onNodeWithText("Serving size (required)").performScrollTo().performTextReplacement("1")
        input("Calories (cal)", "100"); input("Protein (g)", "0"); input("Carbs (g)", "25"); input("Fat (g)", "0")
        input("Equivalent quantity for the serving above", "180")
        click("Add equivalent")
        click("Save"); openLibrary(); await("Log food"); click("Log food")
        click("medium"); click("Serving")
        compose.onNodeWithText("Quantity").performScrollTo().performTextReplacement("0.75")
        click("Serving"); click("Grams (g)")
        compose.onNodeWithText("Quantity").assertTextContains("135.0")
        click("Grams (g)"); click("Serving")
        compose.onNodeWithText("Quantity").assertTextContains("0.75")
        click("Save")
        openMeal("Breakfast"); await("Test apple • 0.75 serving"); closeMeal()
        openLibrary()
        click("Delete food")
        compose.onNodeWithText("Delete Test apple?").assertExists()
        click("Cancel")
        compose.onNodeWithText("Log food").assertExists()
        click("Delete food"); click("Delete")
        compose.waitUntil(10000) { compose.onAllNodesWithText("Log food").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Archive").assertDoesNotExist()
        openMeal("Breakfast")
        compose.onNodeWithText("Test apple • 0.75 serving").assertExists()
        closeMeal()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("75 cal").assertExists()
    }

    @Test fun exerciseLibraryHasItsOwnSearchableScrollableView() {
        scenario.close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java, "make-fit.db")
            .addMigrations(*FitDatabase.ALL_MIGRATIONS).build()
        runBlocking {
            repeat(40) { db.dao().exercise(Exercise(name = "Library exercise ${it.toString().padStart(2, '0')}", tags = listOf("Tag$it"))) }
        }
        db.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        await("Your day, at a glance")
        compose.onNodeWithText("Workouts").performClick()
        compose.onNodeWithText("Search exercise or tag").assertDoesNotExist()
        compose.onNodeWithText("Library exercise 00").assertDoesNotExist()
        click("Repeat a previous session")
        compose.onNodeWithText("No previous sessions yet.").assertExists()
        click("Close")
        click("Exercise library")
        compose.onNodeWithText("Workouts").assertIsSelected()
        compose.onNodeWithText("Create exercise").assertIsDisplayed()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Library exercise 39"))
        compose.onNodeWithText("Library exercise 39").assertIsDisplayed()
        compose.onNodeWithText("Search exercise or tag").performTextInput("Tag12")
        compose.onNodeWithText("Library exercise 12").assertIsDisplayed()
        compose.onNodeWithText("Library exercise 39").assertDoesNotExist()
        compose.onNodeWithText("Search exercise or tag").performTextReplacement("missing")
        compose.onNodeWithText("No matching exercises.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to workouts").performClick()
        compose.onNodeWithText("Daily sessions").assertExists()
        compose.onNodeWithText("Search exercise or tag").assertDoesNotExist()
    }

    @Test fun workoutsRequireConfirmationBeforeDeletion() {
        compose.onNodeWithText("Workouts").performClick()
        click("Create exercise"); input("Exercise name", "Squat"); click("Save")
        compose.waitUntil(10000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        click("Create routine"); input("Routine name", "Leg day"); click("Add Squat"); click("Save")
        await("Start Leg day"); click("Start Leg day")
        await("Edit session")
        click("Delete session"); compose.onNodeWithText("Delete Leg day?").assertExists(); click("Cancel")
        compose.onNodeWithText("Edit session").assertExists()
        click("Exercise library")
        click("Delete exercise"); click("Cancel")
        compose.onNodeWithText("Edit Squat").assertExists()
        click("Delete exercise"); click("Delete")
        compose.waitUntil(10000) { compose.onAllNodesWithText("Edit Squat").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Back to workouts").performClick()
        compose.onNodeWithText("Complete Squat").assertExists()
        click("Delete routine"); click("Cancel")
        compose.onNodeWithText("Start Leg day").assertExists()
        click("Delete routine"); click("Delete")
        compose.waitUntil(10000) { compose.onAllNodesWithText("Start Leg day").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Edit session").assertExists()
        click("Delete session"); click("Delete")
        await("No sessions yet. Start a routine or create a session.")
    }

    @Test fun routineLoggingRequiresExplicitCompletion() {
        compose.onNodeWithText("Workouts").performClick()
        click("Create exercise"); input("Exercise name", "Test squat"); click("Save")
        compose.waitUntil(10000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        click("Create routine"); input("Routine name", "Test routine"); click("Add Test squat"); click("Save")
        await("Start Test routine")
        click("Start Test routine")
        await("0 of 1 exercises completed")
        compose.onNodeWithText("0 of 1 exercises completed").assertExists()
        click("Complete Test squat")
        await("Session complete")
        compose.onNodeWithText("Session complete").assertExists()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("1 exercises completed today").assertExists()
        compose.onNodeWithText("1 of 1 sessions completed today").assertExists()
        compose.onNodeWithText("Test squat").assertDoesNotExist()
        compose.onNodeWithText("Test routine").assertDoesNotExist()
        click("Log a workout")
        compose.onNodeWithText("Session complete").assertExists()
    }
    @Test fun addAndEditOneOffFoodWithoutSavingToLibrary() {
        click("Meals")
        compose.onNodeWithContentDescription("Add food to Dinner").performScrollTo().performClick()
        click("Add one-off")
        await("Add one-off")
        input("Protein (g)", "30")
        input("Carbs (g)", "60")
        input("Fat (g)", "25")
        compose.onNodeWithText("585 cal").assertExists()
        click("Save")
        await("1 food logged")
        openMeal("Dinner")
        compose.onNodeWithText("One-off").assertExists()
        compose.onNodeWithText("One-off • 1 one-off").assertDoesNotExist()
        click("Edit")
        await("Edit one-off")
        compose.onNodeWithText("Calories (cal)").performScrollTo().performTextReplacement("650")
        input("Label (optional)", "Curry")
        click("Save")
        await("Curry")
        compose.onNodeWithText("One-off").assertExists()
        closeMeal()
        openLibrary()
        compose.onNodeWithText("Your library is empty. Create a food or meal to get started.").assertExists()
        compose.onNodeWithContentDescription("Back to meals").performClick()
        compose.onNodeWithText("Day").performClick()
        compose.onNodeWithText("650 cal").assertExists()
    }

    @Test fun weightPersistsAfterActivityRestart() {
        click("Record weight"); input("Weight (kg)", "72.5"); input("Note (optional)", "Morning")
        click("Save")
        compose.waitUntil(10000) { compose.onAllNodesWithText("Current: 73 kg").fetchSemanticsNodes().isNotEmpty() }
        scenario.close(); scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10000) { compose.onAllNodesWithText("Current: 73 kg").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Current: 73 kg").assertExists()
    }
}
