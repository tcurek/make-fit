package com.makefit

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class StorageTest {
    @get:Rule val migration = androidx.room.testing.MigrationTestHelper(
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation(), FitDatabase::class.java
    )
    private lateinit var db: FitDatabase
    private lateinit var repo: Repository
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitDatabase::class.java).build()
        repo = Repository(db)
    }
    @After fun close() { db.close() }
    @Test fun foodDescriptionMigrationPreservesExistingLabels() {
        val name = "food-migration-test"
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(name)
        try {
            migration.createDatabase(name, 1).use { old ->
                old.execSQL("""INSERT INTO foods (id, name, brand, basisUnit, basisQuantity, nutrition, servings, archived)
                    VALUES ('egg', 'Egg', '', 'egg', 1, '{"calories":72,"protein":6,"carbs":0.4,"fat":5}', '[]', 0)""")
            }
            migration.runMigrationsAndValidate(name, 6, true, FitDatabase.MIGRATION_1_2, FitDatabase.MIGRATION_2_3, FitDatabase.MIGRATION_3_4, FitDatabase.MIGRATION_4_5, FitDatabase.MIGRATION_5_6).use { migrated ->
                migrated.query("SELECT name, description, basisQuantity, tags, photos FROM foods WHERE id = 'egg'").use {
                    assertTrue(it.moveToFirst()); assertEquals("Egg", it.getString(0))
                    assertEquals("", it.getString(1)); assertEquals(1.0, it.getDouble(2), 0.0)
                    assertEquals("[]", it.getString(3)); assertEquals("[]", it.getString(4))
                }
            }
        } finally { context.deleteDatabase(name) }
    }
    @Test fun stepMigrationPreservesExistingWeights() {
        val name = "steps-migration-test"
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(name)
        try {
            migration.createDatabase(name, 5).use { old ->
                old.execSQL("INSERT INTO weights (date, kg, note) VALUES ('2026-01-01', 75, 'Keep me')")
            }
            migration.runMigrationsAndValidate(name, 6, true, FitDatabase.MIGRATION_5_6).use { migrated ->
                migrated.query("SELECT kg, note FROM weights").use {
                    assertTrue(it.moveToFirst()); assertEquals(75.0, it.getDouble(0), 0.0); assertEquals("Keep me", it.getString(1))
                }
                migrated.query("SELECT * FROM daily_steps").use { assertEquals(0, it.count) }
            }
        } finally { context.deleteDatabase(name) }
    }
    @Test fun dailyStepsPersistAcrossDaysRestartsAndReboots() = runTest {
        repo.recordSteps(1000, 1, "2026-01-01")
        repo.recordSteps(1120, 1, "2026-01-01")
        Repository(db).recordSteps(1140, 1, "2026-01-02")
        repo.recordSteps(10, 2, "2026-01-02")
        repo.recordSteps(25, 2, "2026-01-02")
        assertEquals(listOf(DailySteps("2026-01-01", 120), DailySteps("2026-01-02", 35)), repo.snapshot().steps.sortedBy { it.date })
        val snapshot = repo.snapshot()
        repo.restore(snapshot)
        assertNull(repo.dao.checkpoint())
        repo.recordSteps(40, 2, "2026-01-02")
        repo.recordSteps(45, 2, "2026-01-02")
        assertEquals(40L, repo.dao.dailySteps("2026-01-02")!!.count)
        repo.restore(Backup())
        assertTrue(repo.snapshot().steps.isEmpty())
        assertNull(repo.dao.checkpoint())
    }
    @Test fun savedMealsAndIngredientSnapshotsPersistThroughRestoreCopyAndDeletion() = runTest {
        val date = LocalDate.of(2026, 1, 1)
        val food = Food(name = "Rice", nutrition = Nutrition(100.0))
        val meal = SavedMeal(name = "Rice bowl", foods = listOf(MealFood(food, 200.0, "g")))
        val original = Backup(savedMeals = listOf(meal), entries = listOf(meal.log(date, "Lunch", 0.5)))
        repo.restore(original)
        assertEquals(original, repo.snapshot())
        repo.copyMeals(date.toString(), date.plusDays(1).toString(), "Lunch")
        repo.dao.deleteSavedMeal(meal.id)
        val snapshot = repo.snapshot()
        assertTrue(snapshot.savedMeals.isEmpty())
        assertEquals(2, snapshot.entries.size)
        snapshot.entries.forEach {
            assertEquals(meal.foods, it.foods)
            assertEquals(100.0, it.nutrition.calories, 0.0)
        }
        repo.restore(Backup())
        assertTrue(repo.snapshot().entries.isEmpty())
        assertTrue(repo.snapshot().savedMeals.isEmpty())
    }
    @Test fun deletingLibraryItemsKeepsHistoricalSnapshots() = runTest {
        val day = LocalDate.of(2026, 1, 1)
        val food = Food(name = "Apple", nutrition = Nutrition(100.0))
        val entry = food.log(day, "Lunch", 0.75, "serving")
        val meal = SavedMeal(name = "Snack", foods = listOf(MealFood(food, 0.75, "serving")))
        val exercise = Exercise(name = "Squat")
        val routine = Routine(name = "Leg day", items = listOf(exercise.planned()))
        val session = Session(date = day.toString(), name = "Leg day", items = routine.items)
        repo.restore(Backup(foods = listOf(food), entries = listOf(entry), savedMeals = listOf(meal),
            exercises = listOf(exercise), routines = listOf(routine), sessions = listOf(session)))
        repo.dao.deleteFood(food.id)
        repo.dao.deleteExercise(exercise.id)
        var snapshot = repo.snapshot()
        assertTrue(snapshot.foods.isEmpty()); assertTrue(snapshot.exercises.isEmpty())
        assertEquals(listOf(entry), snapshot.entries)
        assertEquals(listOf(meal), snapshot.savedMeals)
        assertEquals(listOf(routine), snapshot.routines)
        assertEquals(listOf(session), snapshot.sessions)
        snapshot.validate()
        repo.dao.deleteRoutine(routine.id)
        snapshot = repo.snapshot()
        assertTrue(snapshot.routines.isEmpty())
        assertEquals(listOf(session), snapshot.sessions)
        repo.dao.deleteSession(session.id)
        snapshot = repo.snapshot()
        assertTrue(snapshot.sessions.isEmpty())
        assertEquals(listOf(entry), snapshot.entries)
        snapshot.validate()
    }
    @Test fun copyAppendsAndHistoricalNutritionSurvivesArchive() = runTest {
        val day = LocalDate.of(2026, 1, 1)
        val food = Food(name = "Rice", nutrition = Nutrition(100.0))
        repo.dao.food(food)
        repo.dao.entry(food.log(day, "Lunch", 100.0, "g"))
        repo.dao.entry(food.log(day.plusDays(1), "Dinner", 50.0, "g"))
        repo.dao.food(food.copy(archived = true, nutrition = Nutrition(900.0)))
        repo.copyMeals(day.toString(), day.plusDays(1).toString(), "Lunch")
        val state = repo.snapshot()
        assertEquals(3, state.entries.size)
        assertEquals(150.0, state.entries.filter { it.date == day.plusDays(1).toString() }.totals().calories, 0.0)
        assertTrue(state.foods.single().archived)
        repo.copyMeals(day.toString(), day.toString(), null)
        assertEquals(4, repo.snapshot().entries.size)
    }
    @Test fun overflowingCopyAndLogLeaveEntriesUntouched() = runTest {
        val day = LocalDate.of(2026, 1, 1)
        val entry = Food(name = "Huge", nutrition = Nutrition(1e308)).log(day, "Lunch", 100.0, "g")
        repo.saveEntry(entry)
        try { repo.saveEntry(entry.copy(id = newId())); fail("Expected overflow rejection") } catch (_: IllegalArgumentException) { }
        try { repo.copyMeals(day.toString(), day.toString(), null); fail("Expected overflow rejection") } catch (_: IllegalArgumentException) { }
        assertEquals(listOf(entry), repo.snapshot().entries)
    }
    @Test fun recordingWeightPersistsPreferredUnitWithoutChangingExistingTargets() = runTest {
        repo.dao.profile(Profile(name = "Sam", weightTarget = 70.0))
        repo.saveWeight(Weight("2026-01-01", WeightUnit.Lb.toKg(160.0)), WeightUnit.Lb)
        val state = repo.snapshot()
        assertEquals(WeightUnit.Lb, state.profile.weightUnit)
        assertEquals("Sam", state.profile.name)
        assertEquals(70.0, state.profile.weightTarget!!, 0.0)
        assertEquals(72.5747792, state.weights.single().kg, 0.000001)
    }
    @Test fun oneWeightPerLocalDateAndDelete() = runTest {
        repo.dao.weight(Weight("2026-01-01", 80.0)); repo.dao.weight(Weight("2026-01-01", 79.0, "Updated"))
        assertEquals(1, repo.snapshot().weights.size)
        assertEquals(79.0, repo.snapshot().weights.single().kg, 0.0)
        repo.dao.deleteWeight("2026-01-01"); assertTrue(repo.snapshot().weights.isEmpty())
    }
    @Test fun routineStartAndRepeatResetCompletion() = runTest {
        val exercise = Exercise(name = "Press")
        val routine = Routine(name = "Upper", items = listOf(exercise.planned()))
        repo.dao.routine(routine); repo.startRoutine(routine, LocalDate.of(2026, 1, 1))
        val session = repo.snapshot().sessions.single()
        assertFalse(session.completed)
        repo.dao.session(session.copy(items = session.items.map { it.copy(completed = true) }))
        repo.dao.exercise(exercise.copy(name = "Changed"))
        assertEquals("Press", repo.snapshot().sessions.single().items.single().name)
        val repeated = repo.snapshot().sessions.single().repeated(LocalDate.of(2026, 1, 2))
        repo.dao.session(repeated)
        assertFalse(repo.snapshot().sessions.find { it.id == repeated.id }!!.completed)
    }
    @Test fun restoreRoundTripAndInvalidBackupLeaveDataUntouched() = runTest {
        val original = Backup(foods = listOf(Food(name = "Oats", photos = listOf("photo-data"))), weights = listOf(Weight("2026-01-01", 70.0)), profile = Profile(weightUnit = WeightUnit.Lb))
        repo.restore(original)
        assertEquals(original, repo.snapshot())
        try { repo.restore(original.copy(version = 99)); fail("Expected rejection") } catch (_: IllegalArgumentException) { }
        assertEquals(original, repo.snapshot())
    }
    @Test fun databaseFailureDuringRestoreRollsBackDeletesAndWrites() = runTest {
        val original = Backup(foods = listOf(Food(name = "Original")), profile = Profile(name = "Original profile"))
        repo.restore(original)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_restore BEFORE INSERT ON foods WHEN NEW.name = 'Reject' BEGIN SELECT RAISE(ABORT, 'Injected disk failure'); END")
        try { repo.restore(Backup(foods = listOf(Food(name = "Reject")))); fail("Expected failure") } catch (_: android.database.sqlite.SQLiteException) { }
        assertEquals(original, repo.snapshot())
    }
}
