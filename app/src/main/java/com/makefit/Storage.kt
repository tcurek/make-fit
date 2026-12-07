package com.makefit

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.encodeToString

class Converters {
    @TypeConverter fun mealFoods(value: List<MealFood>): String = backupJson.encodeToString(value)
    @TypeConverter fun mealFoods(value: String): List<MealFood> = backupJson.decodeFromString(value)
    @TypeConverter fun nutrition(value: Nutrition): String = backupJson.encodeToString(value)
    @TypeConverter fun nutrition(value: String): Nutrition = backupJson.decodeFromString(value)
    @TypeConverter fun servings(value: List<Serving>): String = backupJson.encodeToString(value)
    @TypeConverter fun servings(value: String): List<Serving> = backupJson.decodeFromString(value)
    @TypeConverter fun tags(value: List<String>): String = backupJson.encodeToString(value)
    @TypeConverter fun tags(value: String): List<String> = backupJson.decodeFromString(value)
    @TypeConverter fun items(value: List<WorkoutItem>): String = backupJson.encodeToString(value)
    @TypeConverter fun items(value: String): List<WorkoutItem> = backupJson.decodeFromString(value)
    @TypeConverter fun hourlySteps(value: Map<Int, Long>): String = backupJson.encodeToString(value)
    @TypeConverter fun hourlySteps(value: String): Map<Int, Long> = backupJson.decodeFromString(value)
    @TypeConverter fun hourlyMovingMinutes(value: Map<Int, Int>): String = backupJson.encodeToString(value)
    @TypeConverter fun hourlyMovingMinutes(value: String): Map<Int, Int> = backupJson.decodeFromString(value)
}
@Dao
interface FitDao {
    @Query("SELECT * FROM daily_steps ORDER BY date") fun steps(): Flow<List<DailySteps>>
    @Query("SELECT * FROM daily_steps") suspend fun allSteps(): List<DailySteps>
    @Query("SELECT * FROM daily_steps WHERE date = :date") suspend fun dailySteps(date: String): DailySteps?
    @Upsert suspend fun steps(value: DailySteps)
    @Query("DELETE FROM daily_steps") suspend fun clearSteps()
    @Query("SELECT * FROM step_checkpoint WHERE id = 1") suspend fun checkpoint(): StepCheckpoint?
    @Upsert suspend fun checkpoint(value: StepCheckpoint)
    @Query("DELETE FROM step_checkpoint") suspend fun clearCheckpoint()
    @Query("SELECT * FROM saved_meals ORDER BY name") fun savedMeals(): Flow<List<SavedMeal>>
    @Query("SELECT * FROM saved_meals") suspend fun allSavedMeals(): List<SavedMeal>
    @Upsert suspend fun savedMeal(value: SavedMeal)
    @Query("DELETE FROM saved_meals") suspend fun clearSavedMeals()
    @Query("DELETE FROM saved_meals WHERE id = :id") suspend fun deleteSavedMeal(id: String)
    @Query("SELECT * FROM foods ORDER BY name") fun foods(): Flow<List<Food>>
    @Query("SELECT * FROM meal_entries ORDER BY rowid") fun entries(): Flow<List<MealEntry>>
    @Query("SELECT * FROM exercises ORDER BY name") fun exercises(): Flow<List<Exercise>>
    @Query("SELECT * FROM routines ORDER BY name") fun routines(): Flow<List<Routine>>
    @Query("SELECT * FROM sessions ORDER BY date DESC, rowid") fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM weights ORDER BY date") fun weights(): Flow<List<Weight>>
    @Query("SELECT * FROM profile WHERE id = 1") fun profile(): Flow<Profile?>
    @Upsert suspend fun food(value: Food)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertFoods(values: List<Food>)
    @Upsert suspend fun entry(value: MealEntry)
    @Upsert suspend fun exercise(value: Exercise)
    @Upsert suspend fun routine(value: Routine)
    @Upsert suspend fun session(value: Session)
    @Upsert suspend fun weight(value: Weight)
    @Upsert suspend fun profile(value: Profile)
    @Query("DELETE FROM foods WHERE id = :id") suspend fun deleteFood(id: String)
    @Query("DELETE FROM exercises WHERE id = :id") suspend fun deleteExercise(id: String)
    @Query("DELETE FROM routines WHERE id = :id") suspend fun deleteRoutine(id: String)
    @Query("DELETE FROM meal_entries WHERE id = :id") suspend fun deleteEntry(id: String)
    @Query("DELETE FROM sessions WHERE id = :id") suspend fun deleteSession(id: String)
    @Query("DELETE FROM weights WHERE date = :date") suspend fun deleteWeight(date: String)
    @Query("DELETE FROM foods") suspend fun clearFoods()
    @Query("DELETE FROM meal_entries") suspend fun clearEntries()
    @Query("DELETE FROM exercises") suspend fun clearExercises()
    @Query("DELETE FROM routines") suspend fun clearRoutines()
    @Query("DELETE FROM sessions") suspend fun clearSessions()
    @Query("DELETE FROM weights") suspend fun clearWeights()
    @Query("DELETE FROM profile") suspend fun clearProfile()
    @Query("SELECT * FROM foods") suspend fun allFoods(): List<Food>
    @Query("SELECT * FROM meal_entries") suspend fun allEntries(): List<MealEntry>
    @Query("SELECT * FROM exercises") suspend fun allExercises(): List<Exercise>
    @Query("SELECT * FROM routines") suspend fun allRoutines(): List<Routine>
    @Query("SELECT * FROM sessions") suspend fun allSessions(): List<Session>
    @Query("SELECT * FROM weights") suspend fun allWeights(): List<Weight>
    @Query("SELECT * FROM profile WHERE id = 1") suspend fun currentProfile(): Profile?
}
@Database(entities = [Food::class, MealEntry::class, Exercise::class, Routine::class, Session::class, Weight::class, Profile::class, SavedMeal::class, DailySteps::class, StepCheckpoint::class], version = 9, exportSchema = true)
@TypeConverters(Converters::class)
abstract class FitDatabase : RoomDatabase() {
    abstract fun dao(): FitDao
    companion object {
        @Volatile private var instance: FitDatabase? = null
        fun get(context: android.content.Context): FitDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, FitDatabase::class.java, "make-fit.db")
                .addMigrations(*ALL_MIGRATIONS)
                .build().also { instance = it }
        }
        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_steps ADD COLUMN hourlyMovingMinutes TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE step_checkpoint ADD COLUMN lastActiveMinute INTEGER")
            }
        }
        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profile ADD COLUMN stepTarget INTEGER")
            }
        }
        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_steps ADD COLUMN hourly TEXT NOT NULL DEFAULT '{}'")
            }
        }
        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS daily_steps (date TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY(date))")
                db.execSQL("CREATE TABLE IF NOT EXISTS step_checkpoint (id INTEGER NOT NULL, counter INTEGER NOT NULL, boot INTEGER NOT NULL, PRIMARY KEY(id))")
            }
        }
        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS saved_meals (id TEXT NOT NULL, name TEXT NOT NULL, foods TEXT NOT NULL, PRIMARY KEY(id))")
                db.execSQL("ALTER TABLE meal_entries ADD COLUMN foods TEXT NOT NULL DEFAULT '[]'")
            }
        }
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN photos TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE profile ADD COLUMN weightUnit TEXT NOT NULL DEFAULT 'Kg'")
            }
        }
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN tags TEXT NOT NULL DEFAULT '[]'")
            }
        }
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            }
        }
        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
    }
}

class Repository(val db: FitDatabase) {
    val dao = db.dao()
    private val foodState = combine(dao.foods(), dao.entries(), dao.savedMeals()) { f, e, m -> Triple(f, e, m) }
    private val trainingState = combine(dao.exercises(), dao.routines(), dao.sessions()) { e, r, s -> Triple(e, r, s) }
    val state: Flow<Backup> = combine(foodState, trainingState, dao.weights(), dao.profile(), dao.steps()) { food, training, weights, profile, steps ->
        Backup(foods = food.first, entries = food.second, savedMeals = food.third, exercises = training.first, routines = training.second, sessions = training.third, weights = weights, profile = profile ?: Profile(), steps = steps)
    }
    suspend fun snapshot(): Backup = db.withTransaction {
        Backup(foods = dao.allFoods(), entries = dao.allEntries(), savedMeals = dao.allSavedMeals(), exercises = dao.allExercises(), routines = dao.allRoutines(), sessions = dao.allSessions(), weights = dao.allWeights(), profile = dao.currentProfile() ?: Profile(), steps = dao.allSteps())
    }
    suspend fun restore(backup: Backup) {
        backup.validate()
        db.withTransaction {
            dao.clearEntries(); dao.clearFoods(); dao.clearSavedMeals(); dao.clearExercises(); dao.clearRoutines(); dao.clearSessions(); dao.clearWeights(); dao.clearProfile()
            dao.clearSteps(); dao.clearCheckpoint()
            backup.steps.forEach { dao.steps(it) }
            backup.savedMeals.forEach { dao.savedMeal(it) }
            backup.foods.forEach { dao.food(it) }; backup.entries.forEach { dao.entry(it) }
            backup.exercises.forEach { dao.exercise(it) }; backup.routines.forEach { dao.routine(it) }
            backup.sessions.forEach { dao.session(it) }; backup.weights.forEach { dao.weight(it) }; dao.profile(backup.profile)
        }
    }
    suspend fun recordSteps(counter: Long, boot: Int, date: String, hour: Int? = null, epochMinute: Long? = null) = db.withTransaction {
        java.time.LocalDate.parse(date)
        require(hour == null || hour in 0..23) { "Step hour must be between 0 and 23." }
        val previous = dao.checkpoint()
        val delta = stepDelta(previous, counter, boot)
        val existing = dao.dailySteps(date)
        val current = existing?.count ?: 0L
        val nextHourly = if (hour != null) {
            val hourly = existing?.hourly ?: emptyMap()
            hourly + (hour to Math.addExact(hourly[hour] ?: 0L, delta))
        } else existing?.hourly ?: emptyMap()
        val addedMoving = if (hour != null) movingMinutesDelta(previous, delta, boot, epochMinute) else 0
        val nextHourlyMoving = if (hour != null && addedMoving > 0) {
            val moving = existing?.hourlyMovingMinutes ?: emptyMap()
            val updated = ((moving[hour] ?: 0) + addedMoving).coerceAtMost(60)
            moving + (hour to updated)
        } else existing?.hourlyMovingMinutes ?: emptyMap()
        dao.steps(DailySteps(date, Math.addExact(current, delta), nextHourly, nextHourlyMoving))
        val nextLastActive = when {
            previous == null || previous.boot != boot || counter < previous.counter -> null
            delta > 0L && epochMinute != null -> maxOf(previous.lastActiveMinute ?: epochMinute, epochMinute)
            else -> previous.lastActiveMinute
        }
        dao.checkpoint(StepCheckpoint(counter = counter, boot = boot, lastActiveMinute = nextLastActive))
        delta
    }
    suspend fun saveWeight(weight: Weight, unit: WeightUnit) = db.withTransaction {
        Backup(weights = listOf(weight)).validate()
        dao.weight(weight)
        dao.profile((dao.currentProfile() ?: Profile()).copy(weightUnit = unit))
    }
    suspend fun saveEntry(entry: MealEntry) = db.withTransaction {
        Backup(entries = listOf(entry)).validate()
        (dao.allEntries().filter { it.date == entry.date && it.id != entry.id } + entry).totals()
        dao.entry(entry)
    }
    suspend fun copyMeals(source: String, destination: String, meal: String?) {
        java.time.LocalDate.parse(destination)
        db.withTransaction {
            val existing = dao.allEntries()
            val copies = existing.filter { it.date == source && (meal == null || it.meal == meal) }
                .map { it.copy(id = newId(), date = destination) }
            (existing.filter { it.date == destination } + copies).totals()
            copies.forEach { dao.entry(it) }
        }
    }
    suspend fun startRoutine(routine: Routine, date: java.time.LocalDate) = db.withTransaction {
        dao.session(Session(date = date.toString(), name = routine.name, items = routine.items.map { it.copy(id = newId(), completed = false) }))
    }
    suspend fun importFoods(foods: List<Food>) {
        require(foods.isNotEmpty()) { "Include at least one food to import." }
        foods.forEach { it.validate() }
        val fresh = foods.map { it.copy(id = newId(), archived = false, photos = emptyList()) }
        db.withTransaction {
            dao.insertFoods(fresh)
        }
    }
}
