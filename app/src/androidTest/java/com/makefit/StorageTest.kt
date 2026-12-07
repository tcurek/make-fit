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
            migration.runMigrationsAndValidate(name, 9, true, *FitDatabase.ALL_MIGRATIONS).use { migrated ->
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
            migration.runMigrationsAndValidate(name, 9, true, FitDatabase.MIGRATION_5_6, FitDatabase.MIGRATION_6_7, FitDatabase.MIGRATION_7_8, FitDatabase.MIGRATION_8_9).use { migrated ->
                migrated.query("SELECT kg, note FROM weights").use {
                    assertTrue(it.moveToFirst()); assertEquals(75.0, it.getDouble(0), 0.0); assertEquals("Keep me", it.getString(1))
                }
                migrated.query("SELECT * FROM daily_steps").use { assertEquals(0, it.count) }
            }
        } finally { context.deleteDatabase(name) }
    }
    @Test fun hourlyStepMigrationPreservesExistingDailySteps() {
        val name = "hourly-steps-migration-test"
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(name)
        try {
            migration.createDatabase(name, 6).use { old ->
                old.execSQL("INSERT INTO daily_steps (date, count) VALUES ('2026-01-01', 1234)")
            }
            migration.runMigrationsAndValidate(name, 9, true, FitDatabase.MIGRATION_6_7, FitDatabase.MIGRATION_7_8, FitDatabase.MIGRATION_8_9).use { migrated ->
                migrated.query("SELECT date, count, hourly, hourlyMovingMinutes FROM daily_steps WHERE date = '2026-01-01'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("2026-01-01", it.getString(0))
                    assertEquals(1234L, it.getLong(1))
                    assertEquals("{}", it.getString(2))
                    assertEquals("{}", it.getString(3))
                }
            }
        } finally { context.deleteDatabase(name) }
    }
    @Test fun profileStepTargetMigrationPreservesExistingProfile() {
        val name = "profile-step-target-migration-test"
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(name)
        try {
            migration.createDatabase(name, 7).use { old ->
                old.execSQL("INSERT INTO profile (id, name, weightTarget, calories, protein, carbs, fat, weeklySessions, weightUnit) VALUES (1, 'Sam', 70.0, 2000.0, 150.0, 200.0, 60.0, 4, 'Kg')")
            }
            migration.runMigrationsAndValidate(name, 9, true, FitDatabase.MIGRATION_7_8, FitDatabase.MIGRATION_8_9).use { migrated ->
                migrated.query("SELECT name, calories, stepTarget FROM profile WHERE id = 1").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("Sam", it.getString(0))
                    assertEquals(2000.0, it.getDouble(1), 0.0)
                    assertTrue(it.isNull(2))
                }
            }
        } finally { context.deleteDatabase(name) }
    }
    @Test fun movingMinutesMigrationPreservesExistingStepsAndCheckpoint() {
        val name = "moving-minutes-migration-test"
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.deleteDatabase(name)
        try {
            migration.createDatabase(name, 8).use { old ->
                old.execSQL("INSERT INTO daily_steps (date, count, hourly) VALUES ('2026-01-01', 1500, '{\"8\":1500}')")
                old.execSQL("INSERT INTO step_checkpoint (id, counter, boot) VALUES (1, 5000, 2)")
            }
            migration.runMigrationsAndValidate(name, 9, true, FitDatabase.MIGRATION_8_9).use { migrated ->
                migrated.query("SELECT date, count, hourly, hourlyMovingMinutes FROM daily_steps WHERE date = '2026-01-01'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("2026-01-01", it.getString(0))
                    assertEquals(1500L, it.getLong(1))
                    assertEquals("{\"8\":1500}", it.getString(2))
                    assertEquals("{}", it.getString(3))
                }
                migrated.query("SELECT counter, boot, lastActiveMinute FROM step_checkpoint WHERE id = 1").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(5000L, it.getLong(0))
                    assertEquals(2, it.getInt(1))
                    assertTrue(it.isNull(2))
                }
            }
        } finally { context.deleteDatabase(name) }
    }
    @Test fun movingMinutesAccumulateByHourDeduplicateSameMinuteAndPersistThroughRestore() = runTest {
        // Baseline at minute 1000
        repo.recordSteps(1000, 1, "2026-01-01", hour = 8, epochMinute = 1000L)
        // Walk in minute 1000 right after baseline -> 1 min in hour 8
        repo.recordSteps(1015, 1, "2026-01-01", hour = 8, epochMinute = 1000L)
        // Second reading in same minute 1000 -> still 1 min
        repo.recordSteps(1040, 1, "2026-01-01", hour = 8, epochMinute = 1000L)
        // Next minute 1001 -> 2 mins in hour 8
        repo.recordSteps(1090, 1, "2026-01-01", hour = 8, epochMinute = 1001L)
        // Batched walk arriving at hour 9 (10 mins elapsed, 600 steps -> 6 mins in hour 9)
        repo.recordSteps(1690, 1, "2026-01-01", hour = 9, epochMinute = 1011L)

        val expected = DailySteps("2026-01-01", 690, mapOf(8 to 90L, 9 to 600L), mapOf(8 to 2, 9 to 6))
        val snapshot = repo.snapshot()
        assertEquals(listOf(expected), snapshot.steps)
        assertEquals(8, snapshot.steps.single().movingMinutes)

        repo.restore(snapshot)
        assertEquals(listOf(expected), repo.snapshot().steps)
    }
    @Test fun hourlyStepsAccumulateByHourAndPersistThroughRestore() = runTest {
        repo.recordSteps(1000, 1, "2026-01-01", hour = 8)
        repo.recordSteps(1120, 1, "2026-01-01", hour = 8)
        repo.recordSteps(1320, 1, "2026-01-01", hour = 9)
        repo.recordSteps(1350, 1, "2026-01-01", hour = 8)
        repo.recordSteps(1400, 1, "2026-01-02", hour = 7)
        val snapshot = repo.snapshot()
        assertEquals(
            listOf(
                DailySteps("2026-01-01", 350, mapOf(8 to 150L, 9 to 200L)),
                DailySteps("2026-01-02", 50, mapOf(7 to 50L))
            ),
            snapshot.steps.sortedBy { it.date }
        )
        repo.restore(snapshot)
        assertEquals(snapshot.steps.sortedBy { it.date }, repo.snapshot().steps.sortedBy { it.date })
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
    @Test fun editingLibraryFoodsMealsExercisesAndRoutinesLeavesLoggedHistoryUnchanged() = runTest {
        val day = LocalDate.of(2026, 2, 10)
        val oats = Food(name = "Oats", nutrition = Nutrition(400.0, 10.0, 60.0, 8.0))
        val meal = SavedMeal(name = "Morning oats", foods = listOf(MealFood(oats, 50.0, "g")))
        val foodEntry = oats.log(day, "Breakfast", 100.0, "g")
        val mealEntry = meal.log(day, "Lunch", 1.0)
        val exercise = Exercise(name = "Bench press", description = "Barbell")
        val routine = Routine(name = "Push day", items = listOf(exercise.planned()))
        repo.dao.food(oats)
        repo.dao.savedMeal(meal)
        repo.saveEntry(foodEntry)
        repo.saveEntry(mealEntry)
        repo.dao.exercise(exercise)
        repo.dao.routine(routine)
        repo.startRoutine(routine, day)

        // Update every library item after logging.
        val updatedOats = oats.copy(name = "Protein oats", nutrition = Nutrition(800.0, 40.0, 90.0, 20.0))
        repo.dao.food(updatedOats)
        repo.dao.savedMeal(meal.copy(name = "Updated oats", foods = listOf(MealFood(updatedOats, 100.0, "g"))))
        val updatedExercise = exercise.copy(name = "Incline press", description = "Dumbbell")
        repo.dao.exercise(updatedExercise)
        repo.dao.routine(routine.copy(name = "New push", items = listOf(updatedExercise.planned())))

        val snapshot = repo.snapshot()
        assertEquals(foodEntry, snapshot.entries.first { it.id == foodEntry.id })
        assertEquals(mealEntry, snapshot.entries.first { it.id == mealEntry.id })
        assertEquals("Bench press", snapshot.sessions.single().items.single().name)
        assertEquals("Barbell", snapshot.sessions.single().items.single().description)
    }
    @Test fun importFoodsIsAdditiveAndNeverEditsExistingFoods() = runTest {
        val existing = Food(
            id = "existing-oats",
            name = "Oats",
            brand = "Original",
            nutrition = Nutrition(400.0, 10.0, 60.0, 8.0),
            photos = listOf("existing-photo")
        )
        repo.dao.food(existing)

        val incoming = listOf(
            Food(
                id = existing.id,
                name = "Oats",
                brand = "Imported",
                nutrition = Nutrition(389.0, 16.9, 66.3, 6.9),
                photos = listOf("should-be-stripped")
            ),
            Food(
                name = "Banana",
                nutrition = Nutrition(89.0, 1.1, 22.8, 0.3)
            )
        )
        repo.importFoods(incoming)

        val foods = repo.snapshot().foods
        assertEquals(3, foods.size)
        assertEquals(existing, foods.single { it.id == existing.id })
        val importedOats = foods.single { it.brand == "Imported" }
        assertNotEquals(existing.id, importedOats.id)
        assertTrue(importedOats.photos.isEmpty())
        assertFalse(importedOats.archived)
    }
    @Test fun importFoodsRollsBackEntireBatchOnFailure() = runTest {
        val existing = Food(name = "Existing")
        repo.dao.food(existing)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_import BEFORE INSERT ON foods WHEN NEW.name = 'Reject' BEGIN SELECT RAISE(ABORT, 'Injected disk failure'); END"
        )
        try {
            repo.importFoods(listOf(Food(name = "First"), Food(name = "Reject")))
            fail("Expected failure")
        } catch (_: android.database.sqlite.SQLiteException) { }
        assertEquals(listOf(existing), repo.snapshot().foods)
    }
}
