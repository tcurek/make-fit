package com.makefit

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SavedMealTest {
    private val oats = Food(name = "Oats", nutrition = Nutrition(400.0, 10.0, 60.0, 8.0))
    private val milk = Food(name = "Milk", basisUnit = "ml", nutrition = Nutrition(50.0, 3.0, 5.0, 2.0))
    private val meal = SavedMeal(name = "Morning bowl", foods = listOf(MealFood(oats, 50.0, "g"), MealFood(milk, 200.0, "ml")))
    private val date = LocalDate.of(2026, 1, 1)

    @Test fun countsLoggedFoodsAndMealsWithoutCountingIngredientsOrPortions() {
        val food = oats.log(date, "Breakfast", 100.0, "g")
        val saved = meal.log(date, "Breakfast", 0.5)
        assertEquals("0 foods logged", mealEntryCount(emptyList()))
        assertEquals("1 food logged", mealEntryCount(listOf(food)))
        assertEquals("1 meal logged", mealEntryCount(listOf(saved)))
        assertEquals("1 food · 1 meal logged", mealEntryCount(listOf(food, saved)))
        assertEquals("2 foods · 2 meals logged", mealEntryCount(listOf(food, food, saved, saved)))
        assertEquals(Nutrition(550.0, 15.5, 80.0, 12.0), listOf(food, saved).totals())
    }

    @Test fun sumsNutritionAndScalesEveryIngredient() {
        assertEquals(Nutrition(300.0, 11.0, 40.0, 8.0), meal.nutrition())
        val entry = meal.log(date, "Breakfast", 0.5)
        assertEquals(Nutrition(150.0, 5.5, 20.0, 4.0), entry.nutrition)
        assertEquals(listOf(25.0, 100.0), entry.foods.map { it.quantity * entry.quantity })
        val resized = entry.resized(2.0, "meal")
        assertEquals(meal.nutrition() * 2.0, resized.nutrition)
        assertEquals(listOf(100.0, 400.0), resized.foods.map { it.quantity * resized.quantity })
        assertEquals(entry.foods, resized.foods)
        Backup(entries = listOf(resized)).validate()
    }
    @Test fun snapshotsSurviveLibraryEditsAndBackupRoundTrips() {
        val entry = meal.log(date, "Lunch", 1.0)
        val backup = Backup(foods = listOf(oats.copy(nutrition = Nutrition(999.0))), savedMeals = listOf(meal.copy(name = "Changed")), entries = listOf(entry))
        assertEquals(backup, decodeBackup(backupJson.encodeToString(backup)))
        assertEquals("Morning bowl", entry.foodName)
        assertEquals(300.0, entry.nutrition.calories, 0.0)
        assertEquals(emptyList<SavedMeal>(), decodeBackup(backupJson.encodeToString(Backup()).replace(",\"savedMeals\":[]", "")).savedMeals)
    }
    @Test fun searchMatchesMealAndIngredientNames() {
        assertTrue(meal.matches("morning"))
        assertTrue(meal.matches(" MILK "))
        assertFalse(meal.matches("rice"))
    }
    @Test fun rejectsInvalidMealsPortionsAndInconsistentSnapshots() {
        assertThrows(IllegalArgumentException::class.java) { meal.copy(foods = emptyList()).validate() }
        assertThrows(IllegalArgumentException::class.java) { meal.copy(foods = listOf(MealFood(oats, 0.0, "g"))).validate() }
        assertThrows(IllegalArgumentException::class.java) { meal.log(date, "Lunch", 0.0) }
        assertThrows(IllegalArgumentException::class.java) { meal.log(date, "Lunch", Double.NaN) }
        val entry = meal.log(date, "Lunch", 1.0)
        assertThrows(IllegalArgumentException::class.java) { Backup(entries = listOf(entry.copy(foods = listOf(MealFood(oats, 1.0, "g"))))).validate() }
    }
}
