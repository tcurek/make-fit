package com.makefit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlinx.serialization.encodeToString

class DomainTest {
    private val day = LocalDate.of(2026, 3, 1)
    private val oats = Food(name = "Oats", nutrition = Nutrition(400.0, 10.0, 60.0, 8.0), servings = listOf(Serving("cup", 80.0)))
    private fun invalid(action: () -> Unit) { assertThrows(Exception::class.java, action) }

    @Test fun mealPickerDefaultsToDistinctRecentFoodsForThatPeriod() {
        val rice = Food(name = "Rice")
        val archived = Food(name = "Old food", archived = true)
        val state = Backup(foods = listOf(oats, rice, archived), entries = listOf(
            oats.log(day, "Lunch", 100.0, "g"),
            rice.log(day.minusDays(1), "Lunch", 100.0, "g"),
            oats.log(day, "Breakfast", 100.0, "g"),
            rice.log(day, "Lunch", 100.0, "g"),
            archived.log(day, "Lunch", 100.0, "g"),
            Food(name = "Deleted").log(day, "Lunch", 100.0, "g")
        ))
        assertEquals(listOf(rice, oats), state.foodsForMeal("Lunch", ""))
        assertEquals(listOf(oats), state.foodsForMeal("Breakfast", " "))
        assertTrue(state.foodsForMeal("Dinner", "").isEmpty())
    }
    @Test fun typingReplacesRecentsWithLiveNameOrTagMatchesFromAllFoods() {
        val rice = Food(name = "Rice", tags = listOf("Quick lunch"))
        val archived = Food(name = "Quick oats", archived = true)
        val state = Backup(foods = listOf(oats, rice, archived), entries = listOf(oats.log(day, "Lunch", 100.0, "g")))
        assertEquals(listOf(rice), state.foodsForMeal("Lunch", "q"))
        assertEquals(listOf(rice), state.foodsForMeal("Lunch", "QUICK"))
        assertEquals(listOf(rice), state.foodsForMeal("Lunch", " ri "))
        assertTrue(state.foodsForMeal("Lunch", "xyz").isEmpty())
        assertEquals(listOf(oats), state.foodsForMeal("Lunch", ""))
        assertEquals(rice, backupJson.decodeFromString<Food>(backupJson.encodeToString(rice)))
        assertEquals(emptyList<String>(), backupJson.decodeFromString<Food>("""{"name":"Old backup"}""").tags)
    }

    @Test fun macroSharesUseCaloriesRatherThanGramsOrLoggedCalories() {
        val shares = Nutrition(calories = 999.0, carbs = 50.0, fat = 20.0, protein = 30.0).macroShares()
        assertEquals(0.40, shares[0], 0.000001)
        assertEquals(0.36, shares[1], 0.000001)
        assertEquals(0.24, shares[2], 0.000001)
        assertEquals(1.0, shares.sum(), 0.000001)
        assertEquals(listOf(0.0, 0.0, 0.0), Nutrition().macroShares())
        assertEquals(listOf(0.0, 1.0, 0.0), Nutrition(fat = 10.0).macroShares())
    }
    @Test fun portionScalesAllMacros() {
        assertEquals(Nutrition(200.0, 5.0, 30.0, 4.0), oats.portion(50.0, "g"))
        assertEquals(oats.portion(1000.0, "g"), oats.portion(1.0, "kg"))
        assertEquals(28.349523125, converted(1.0, "oz", "g"), 0.0000001)
        assertEquals(453.59237, converted(1.0, "lb", "g"), 0.0000001)
        assertEquals(1000.0, converted(1.0, "l", "ml"), 0.0)
    }
    @Test fun customUnitsNeverInferDensity() {
        assertEquals(oats.portion(80.0, "g"), oats.portion(1.0, "cup"))
        assertEquals(oats.portion(80.0, "g").calories, oats.portion(236.5882365, "ml").calories, 0.000001)
        assertEquals(oats.portion(5.0, "g").calories, oats.portion(1.0, "tablespoon").calories, 0.000001)
        invalid { converted(1.0, "ml", "g") }
        val bread = Food(name = "Bread", basisUnit = "slice", basisQuantity = 1.0, nutrition = Nutrition(80.0), servings = listOf(Serving("loaf", 20.0)))
        assertEquals(1600.0, bread.portion(1.0, "loaf").calories, 0.0)
        invalid { bread.portion(1.0, "g") }
    }
    @Test fun labelPortionsAndFoodSpecificWeightEquivalents() {
        val egg = Food(name = "Egg", description = "One large egg", basisUnit = "egg", basisQuantity = 1.0,
            nutrition = Nutrition(72.0, 6.0, 0.4, 5.0), servings = listOf(Serving("g", 1.0 / 50)))
        egg.validate()
        listOf(0.5, 1.0, 1.5, 2.0).forEach { count ->
            assertEquals(egg.nutrition * count, egg.portion(count * egg.basisQuantity, egg.basisUnit))
            assertEquals(egg.portion(count, "egg"), egg.portion(count * 50, "g"))
        }
        assertEquals(egg.portion(28.349523125, "g"), egg.portion(1.0, "oz"))
        assertTrue(egg.units().containsAll(listOf("egg", "g", "oz")))
        assertFalse("l" in egg.units()); invalid { egg.portion(1.0, "l") }
        assertEquals(oats.nutrition * 1.5, oats.portion(1.5 * oats.basisQuantity, oats.basisUnit))
        val entry = egg.log(day, "Lunch", 1.5, "egg")
        Backup(foods = listOf(egg), entries = listOf(entry)).validate()
        assertEquals(egg.nutrition * 2.0, entry.resized(100.0, "g").nutrition)
        assertEquals(egg, backupJson.decodeFromString<Food>(backupJson.encodeToString(egg)))
    }
    @Test fun volumeConversionsRequireAnExplicitFoodEquivalent() {
        val milk = Food(name = "Milk", basisUnit = "ml", basisQuantity = 100.0, nutrition = Nutrition(60.0),
            servings = listOf(Serving("cup", 240.0), Serving("g", 1.0 / 1.03)))
        milk.validate()
        assertEquals(6.0, milk.portion(10.0, "ml").calories, 0.000001)
        assertEquals(144.0, milk.portion(1.0, "cup").calories, 0.000001)
        assertEquals(60.0, milk.portion(103.0, "g").calories, 0.000001)
        val apple = Food(name = "Apple", servings = listOf(Serving("apple", 180.0)))
        assertFalse("l" in apple.units()); invalid { apple.portion(1.0, "l") }
        invalid { milk.copy(servings = listOf(Serving("g", 1.0), Serving("oz", 30.0))).validate() }
    }
    @Test fun oldFoodBackupsDefaultToEmptyDescription() {
        val json = backupJson.encodeToString(oats).replace(",\"description\":\"\"", "")
        assertEquals("", backupJson.decodeFromString<Food>(json).description)
    }
    @Test fun zeroCaloriesAreAllowed() { Food(name = "Water").validate(); assertEquals(Nutrition(), Food(name = "Water").portion(50.0, "g")) }
    @Test fun invalidNumericInputRejected() {
        listOf("NaN", "Infinity", "-1", "", "not a number", "1e999").forEach { input -> invalid { number(input, "Value") } }
        invalid { number("0", "Portion", true) }; invalid { reps("1.5") }; invalid { reps("0") }; invalid { reps("999999999999") }
        invalid { oats.portion(Double.NaN, "g") }; invalid { oats.portion(-2.0, "cup") }
        invalid { Nutrition(Double.POSITIVE_INFINITY).validate() }; invalid { Nutrition(protein = -1.0).validate() }
        assertEquals(0.0, number("0", "Calories"), 0.0)
    }
    @Test fun snapshotsSurviveLibraryEditsAndArchival() {
        val entry = oats.log(day, "Breakfast", 50.0, "g")
        val edited = oats.copy(name = "Changed", nutrition = Nutrition(900.0), archived = true)
        assertEquals(200.0, entry.nutrition.calories, 0.0)
        assertEquals("Oats", entry.foodName)
        assertEquals(400.0, entry.resized(100.0, "g").nutrition.calories, 0.0)
        assertTrue(edited.archived)
        Backup(foods = listOf(edited), entries = listOf(entry)).validate()
    }
    @Test fun totalsAddMealsWithoutDuplicateCounters() {
        val entries = listOf(oats.log(day, "Breakfast", 50.0, "g"), oats.log(day, "Snack", 25.0, "g"))
        assertEquals(Nutrition(300.0, 7.5, 45.0, 6.0), entries.totals())
        assertEquals(Nutrition(), emptyList<MealEntry>().totals())
    }
    @Test fun overflowingDailyTotalsRejected() {
        val food = Food(name = "Huge", nutrition = Nutrition(1e308))
        val entry = food.log(day, "Lunch", 100.0, "g")
        invalid { Backup(entries = listOf(entry, entry.copy(id = newId()))).validate() }
    }
    @Test fun servingMappingsAreValidated() {
        invalid { oats.copy(servings = listOf(Serving("cup", 0.0))).validate() }
        invalid { oats.copy(servings = listOf(Serving("g", 10.0))).validate() }
        invalid { oats.copy(servings = listOf(Serving("cup", 1.0), Serving("cup", 2.0))).validate() }
        invalid { oats.copy(name = " ").validate() }
    }
    @Test fun strengthSetsAreIndependentAndUnweighted() {
        val item = Exercise(name = "Squat").planned().copy(sets = listOf(StrengthSet(5, 40.0), StrengthSet(12)))
        item.validate()
        val updated = item.copy(sets = item.sets.mapIndexed { i, s -> if (i == 0) s.copy(reps = 6) else s })
        assertEquals(12, updated.sets[1].reps); assertNull(updated.sets[1].load)
        invalid { StrengthSet(0).validate() }; invalid { StrengthSet(8, -1.0).validate() }
    }
    @Test fun cardioPaceDerivedWhenDistancePresent() {
        val c = Cardio(30.0, 5.0, 9.0, 2.0); c.validate(); assertEquals(6.0, c.pace!!, 0.0)
        assertEquals(8.0, Cardio(30.0, manualPace = 8.0).pace!!, 0.0)
        invalid { Cardio(0.0).validate() }; invalid { Cardio(10.0, 0.0).validate() }; invalid { Cardio(10.0, incline = Double.NaN).validate() }
    }
    @Test fun sessionRequiresExplicitCompletionOfEveryExercise() {
        val item = Exercise(name = "Walk", type = ExerciseType.Cardio).planned()
        val session = Session(date = day.toString(), name = "Morning", items = listOf(item))
        assertFalse(session.completed)
        val completed = session.copy(items = listOf(item.copy(completed = true)))
        assertTrue(completed.completed)
        val repeat = completed.repeated(day.plusDays(1))
        assertFalse(repeat.completed); assertNotEquals(completed.id, repeat.id)
        assertNotEquals(item.id, repeat.items.first().id)
        assertEquals(item.cardio, repeat.items.first().cardio)
        assertFalse(session.copy(items = emptyList()).completed)
    }
    @Test fun exerciseChangesDoNotChangeSnapshots() {
        val exercise = Exercise(name = "Press", tags = listOf("Chest", "Day 3"))
        val item = exercise.planned(); val changed = exercise.copy(name = "New press", tags = listOf("Arms"))
        assertEquals("Press", item.name); assertEquals(listOf("Chest", "Day 3"), item.tags)
        assertNotEquals(changed.name, item.name)
    }
    @Test fun mondayStartWeeksAndCalendarBoundaries() {
        fun completed(date: String) = Session(date = date, name = "Test", items = listOf(Exercise(name = "Walk").planned().copy(completed = true)))
        val list = listOf(completed("2026-03-01"), completed("2026-03-02"), completed("2026-03-08"), completed("2026-03-09"))
        assertEquals(1, weeklyCount(list, LocalDate.parse("2026-03-01")))
        assertEquals(2, weeklyCount(list, LocalDate.parse("2026-03-05")))
        assertEquals(listOf(LocalDate.parse("2024-02-28"), LocalDate.parse("2024-02-29"), LocalDate.parse("2024-03-01")), historyDates(LocalDate.parse("2024-03-01"), 3))
    }
    @Test fun weightGapsAreNotZero() {
        val history = weightHistory(listOf(Weight(day.toString(), 70.0)), day.plusDays(1), 3)
        assertNull(history[0].second); assertEquals(70.0, history[1].second!!, 0.0); assertNull(history[2].second)
    }
    @Test fun backupRoundTripIncludesAllData() {
        val exercise = Exercise(name = "Run", type = ExerciseType.Cardio, tags = listOf("Day 3"))
        val item = exercise.planned()
        val backup = Backup(foods = listOf(oats), entries = listOf(oats.log(day, "Lunch", 2.0, "cup")), exercises = listOf(exercise), routines = listOf(Routine(name = "Morning", items = listOf(item))), sessions = listOf(Session(date = day.toString(), name = "Morning", items = listOf(item.copy(completed = true)))), weights = listOf(Weight(day.toString(), 75.0, "Note")), profile = Profile(name = "Sam", weightTarget = 70.0, weeklySessions = 3))
        assertEquals(backup, decodeBackup(backupJson.encodeToString(backup)))
    }
    @Test fun oneOffEntriesEstimateCaloriesValidateAndStayOutOfFoodRecents() {
        assertEquals(Nutrition(585.0, 30.0, 60.0, 25.0), oneOffNutrition("", "30", "60", "25"))
        assertEquals(Nutrition(650.0, 0.0, 0.0, 0.0), oneOffNutrition("650", "", "", ""))
        assertEquals(Nutrition(700.0, 30.0, 60.0, 25.0), oneOffNutrition("700", "30", "60", "25"))
        assertEquals(Nutrition(0.0, 0.0, 0.0, 0.0), oneOffNutrition("0", "", "", ""))
        invalid { oneOffNutrition("", "", "", "") }
        invalid { oneOffNutrition("-10", "", "", "") }
        invalid { oneOffNutrition("", "1e308", "1e308", "1e308") }

        val unnamed = oneOffEntry(day, "Dinner", oneOffNutrition("", "30", "60", "25"))
        assertTrue(unnamed.isOneOff)
        assertEquals("One-off", unnamed.foodName)
        assertEquals("one-off", unnamed.unit)

        val curry = oneOffEntry(day, "Dinner", Nutrition(650.0, 30.0, 60.0, 25.0), "  Curry  ")
        assertEquals("Curry", curry.foodName)

        val backup = Backup(foods = listOf(oats), entries = listOf(unnamed, curry))
        backup.validate()
        assertEquals(backup, decodeBackup(backupJson.encodeToString(backup)))
        assertTrue(backup.foodsForMeal("Dinner", "").isEmpty())

        invalid { oneOffEntry(day, "Brunch", Nutrition(200.0)) }
        invalid { Backup(entries = listOf(unnamed.copy(quantity = 2.0, nutrition = unnamed.nutrition * 2.0))).validate() }
    }

    @Test fun invalidBackupsRejectedBeforeRestore() {
        invalid { decodeBackup("not JSON") }
        invalid { decodeBackup("{}") }
        invalid { decodeBackup(backupJson.encodeToString(Backup(version = 2))) }
        invalid { Backup(foods = listOf(oats, oats)).validate() }
        invalid { Backup(weights = listOf(Weight("2026-02-30", 70.0))).validate() }
        invalid { Backup(weights = listOf(Weight(day.toString(), -1.0))).validate() }
        invalid { Backup(entries = listOf(oats.log(day, "Lunch", 50.0, "g").copy(nutrition = Nutrition(99.0)))).validate() }
    }
}
