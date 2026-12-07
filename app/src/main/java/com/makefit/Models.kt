package com.makefit

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import java.util.UUID

val backupJson = Json { encodeDefaults = true; ignoreUnknownKeys = false; isLenient = false }
fun newId() = UUID.randomUUID().toString()
fun requireName(value: String) = require(value.isNotBlank() && value.length <= 200) { "Enter a name (1–200 characters)." }
fun number(text: String, label: String, positive: Boolean = false): Double {
    val n = text.trim().toDoubleOrNull()
    require(n != null && n.isFinite() && if (positive) n > 0 else n >= 0) {
        "$label must be a finite ${if (positive) "positive" else "nonnegative"} number."
    }
    return n
}
fun optionalNumber(text: String, label: String, positive: Boolean = false) =
    if (text.isBlank()) null else number(text, label, positive)
fun reps(text: String): Int = text.toIntOrNull()?.also { require(it > 0) { "Reps must be a positive integer." } }
    ?: error("Reps must be a positive integer.")
fun Double.pretty(): String = java.math.BigDecimal.valueOf(this).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
fun Double.prettyNutrition(): String {
    val rounded = java.math.BigDecimal.valueOf(this).setScale(1, java.math.RoundingMode.HALF_UP)
    return if (rounded.compareTo(java.math.BigDecimal.ZERO) == 0) "0" else rounded.stripTrailingZeros().toPlainString()
}
fun Double.wholeTarget(): String = java.math.BigDecimal.valueOf(this).setScale(0, java.math.RoundingMode.DOWN).toPlainString()
fun isPortionInput(text: String): Boolean = text.matches(Regex("[0-9]*(\\.[0-9]{0,2})?"))

@Serializable
data class Nutrition(val calories: Double = 0.0, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0) {
    fun validate() { require(listOf(calories, protein, carbs, fat).all { it.isFinite() && it >= 0 }) { "Nutrition must be finite and nonnegative." } }
    operator fun times(scale: Double) = Nutrition(calories * scale, protein * scale, carbs * scale, fat * scale).also { it.validate() }
    operator fun plus(other: Nutrition) = Nutrition(calories + other.calories, protein + other.protein, carbs + other.carbs, fat + other.fat).also { it.validate() }
}

fun Nutrition.macroShares(): List<Double> {
    val energy = listOf(carbs * 4, fat * 9, protein * 4)
    val total = energy.sum()
    return energy.map { if (total > 0) it / total else 0.0 }
}

// A custom unit maps directly to this food's nutrition basis, never to an inferred density.
@Serializable
data class Serving(val name: String, val basisAmount: Double)
private val mass = mapOf("g" to 1.0, "kg" to 1000.0, "oz" to 28.349523125, "lb" to 453.59237)
// US customary volume measures; food-specific equivalents take precedence.
private val volume = mapOf("ml" to 1.0, "l" to 1000.0, "cup" to 236.5882365, "tablespoon" to 14.78676478125, "teaspoon" to 4.92892159375)
private val culinaryUnits = setOf("cup", "tablespoon", "teaspoon")
val standardUnits = listOf("serving", "g", "kg", "ml", "l", "cup", "tablespoon", "teaspoon", "oz", "lb", "small", "medium", "large")
fun unitLabel(unit: String): String = when (unit) {
    "serving" -> "Serving"
    "g" -> "Grams (g)"
    "kg" -> "Kilograms (kg)"
    "ml" -> "Millilitres (ml)"
    "l" -> "Litres (l)"
    "cup" -> "cup"
    "tablespoon" -> "tablespoon"
    "teaspoon" -> "teaspoon"
    "oz" -> "ounce (oz)"
    "lb" -> "pound (lb)"
    else -> unit
}
private fun compatibleUnits(unit: String): List<String> = when (unit) {
    in mass -> mass.keys.toList()
    in volume -> volume.keys.toList()
    else -> listOf(unit)
}
fun converted(quantity: Double, from: String, to: String): Double {
    require(quantity.isFinite() && quantity > 0) { "Portion must be positive." }
    val units = when { from in mass && to in mass -> mass; from in volume && to in volume -> volume; else -> error("Incompatible units. Add a food-specific serving equivalent.") }
    return (quantity * units.getValue(from) / units.getValue(to)).also { require(it.isFinite()) { "Portion is too large." } }
}

@Serializable @Entity(tableName = "foods")
data class Food(
    @PrimaryKey val id: String = newId(), val name: String, val brand: String = "",
    val basisUnit: String = "g", val basisQuantity: Double = 100.0, val nutrition: Nutrition = Nutrition(),
    val servings: List<Serving> = emptyList(), val archived: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "''") val description: String = "",
    @androidx.room.ColumnInfo(defaultValue = "'[]'") val tags: List<String> = emptyList(),
    @androidx.room.ColumnInfo(defaultValue = "'[]'") val photos: List<String> = emptyList()
) {
    fun validate() {
        require(photos.size <= 5 && photos.all { it.isNotBlank() }) { "Add up to 5 photos per food." }
        requireName(name); require(tags.all { it.isNotBlank() }); require(basisUnit.isNotBlank()); require(basisQuantity.isFinite() && basisQuantity > 0)
        nutrition.validate()
        require(servings.map { it.name }.distinct().size == servings.size) { "Serving names must be unique." }
        servings.forEach {
            requireName(it.name)
            // Preserve existing food-specific cup/spoon equivalents from earlier versions.
            require(it.name != basisUnit && (it.name !in compatibleUnits(basisUnit) || it.name in culinaryUnits)) { "This unit already has a conversion. Choose a different equivalent." }
            require(it.basisAmount.isFinite() && it.basisAmount > 0)
        }
        listOf(mass, volume).forEach { family ->
            require(servings.count { it.name in family } <= 1) { "Define only one equivalent per weight or volume family." }
        }
    }
    private fun basisAmount(quantity: Double, unit: String): Double {
        require(quantity.isFinite() && quantity > 0) { "Portion must be positive." }
        return when {
            unit == basisUnit -> quantity
            servings.any { it.name == unit } -> quantity * servings.first { it.name == unit }.basisAmount
            unit == "serving" -> quantity * basisQuantity
            else -> {
                val equivalent = servings.firstOrNull { unit in compatibleUnits(it.name) }
                when {
                    unit in culinaryUnits && equivalent?.name in culinaryUnits -> converted(quantity, unit, equivalent!!.name) * equivalent.basisAmount
                    unit in compatibleUnits(basisUnit) -> converted(quantity, unit, basisUnit)
                    equivalent != null -> converted(quantity, unit, equivalent.name) * equivalent.basisAmount
                    else -> error("Incompatible units. Add a food-specific serving equivalent.")
                }
            }
        }.also { require(it.isFinite() && it > 0) { "Portion is too large or too small." } }
    }
    fun quantityIn(quantity: Double, from: String, to: String): Double =
        (basisAmount(quantity, from) / basisAmount(1.0, to)).also {
            require(it.isFinite() && it > 0) { "Portion is too large or too small." }
        }
    fun portion(quantity: Double, unit: String): Nutrition = nutrition * (basisAmount(quantity, unit) / basisQuantity)
    fun units(): List<String> = (compatibleUnits(basisUnit) + servings.flatMap { compatibleUnits(it.name) } + "serving").distinct()
}
fun Food.matches(query: String): Boolean = name.contains(query.trim(), true) || tags.any { it.contains(query.trim(), true) }

fun Backup.foodsForMeal(meal: String, query: String): List<Food> {
    val available = foods.filter { !it.archived }
    if (query.isNotBlank()) return available.filter { it.matches(query) }
    val byId = available.associateBy { it.id }
    return entries.asReversed().filter { it.meal == meal }.map { it.foodId }.distinct().mapNotNull { byId[it] }.take(8)
}

@Serializable
data class MealFood(val food: Food, val quantity: Double, val unit: String) {
    fun nutrition() = food.portion(quantity, unit)
    fun validate() { food.validate(); nutrition() }
}
@Serializable @Entity(tableName = "saved_meals")
data class SavedMeal(@PrimaryKey val id: String = newId(), val name: String, val foods: List<MealFood>) {
    fun nutrition() = foods.fold(Nutrition()) { total, item -> total + item.nutrition() }
    fun validate() { requireName(name); require(foods.isNotEmpty()) { "Add at least one food." }; foods.forEach { it.validate() }; nutrition() }
    fun matches(query: String) = name.contains(query.trim(), true) || foods.any { it.food.matches(query) }
    fun log(date: LocalDate, period: String, portions: Double): MealEntry {
        validate()
        require(portions.isFinite() && portions > 0) { "Meals must be positive." }
        return MealEntry(date = date.toString(), meal = period, foodId = id, foodName = name,
            quantity = portions, unit = "meal", nutrition = nutrition() * portions,
            basisNutrition = nutrition(), basisQuantity = 1.0, basisUnit = "meal", foods = foods)
    }
}

val meals = listOf("Breakfast", "Lunch", "Dinner", "Snack")
const val ONE_OFF_FOOD_ID = "one-off"
const val ONE_OFF_DEFAULT_NAME = "One-off"
@Serializable @Entity(tableName = "meal_entries")
data class MealEntry(
    @PrimaryKey val id: String = newId(), val date: String, val meal: String,
    val foodId: String, val foodName: String, val quantity: Double, val unit: String,
    val nutrition: Nutrition, val basisNutrition: Nutrition, val basisQuantity: Double,
    val basisUnit: String, val servings: List<Serving> = emptyList(),
    @androidx.room.ColumnInfo(defaultValue = "'[]'") val foods: List<MealFood> = emptyList()
) {
    val isOneOff: Boolean get() = foodId == ONE_OFF_FOOD_ID
    fun resized(q: Double, u: String): MealEntry {
        val snapshot = Food(id = foodId, name = foodName, basisUnit = basisUnit, basisQuantity = basisQuantity, nutrition = basisNutrition, servings = servings)
        return copy(quantity = q, unit = u, nutrition = snapshot.portion(q, u))
    }
}
fun oneOffNutrition(calories: String, protein: String, carbs: String, fat: String): Nutrition {
    require(listOf(calories, protein, carbs, fat).any { it.isNotBlank() }) { "Enter calories or at least one macro." }
    val p = optionalNumber(protein, "Protein") ?: 0.0
    val c = optionalNumber(carbs, "Carbs") ?: 0.0
    val f = optionalNumber(fat, "Fat") ?: 0.0
    val kcal = optionalNumber(calories, "Calories") ?: (p * 4 + c * 4 + f * 9)
    return Nutrition(kcal, p, c, f).also { it.validate() }
}
fun oneOffEntry(date: LocalDate, meal: String, nutrition: Nutrition, name: String = "", id: String = newId()): MealEntry {
    nutrition.validate()
    require(meal in meals) { "Choose a meal." }
    val label = name.trim().ifEmpty { ONE_OFF_DEFAULT_NAME }
    requireName(label)
    return MealEntry(
        id = id, date = date.toString(), meal = meal, foodId = ONE_OFF_FOOD_ID, foodName = label,
        quantity = 1.0, unit = "one-off", nutrition = nutrition, basisNutrition = nutrition,
        basisQuantity = 1.0, basisUnit = "one-off"
    )
}
fun Food.log(date: LocalDate, meal: String, quantity: Double, unit: String) = MealEntry(
    date = date.toString(), meal = meal, foodId = id, foodName = name, quantity = quantity, unit = unit,
    nutrition = portion(quantity, unit), basisNutrition = nutrition, basisQuantity = basisQuantity, basisUnit = basisUnit, servings = servings
)
fun Iterable<MealEntry>.totals() = fold(Nutrition()) { sum, entry -> sum + entry.nutrition }

fun mealEntryCount(entries: List<MealEntry>): String {
    val savedMeals = entries.count { it.foods.isNotEmpty() }
    val foods = entries.size - savedMeals
    if (entries.isEmpty()) return "0 foods logged"
    return listOfNotNull(
        if (foods > 0) "$foods ${if (foods == 1) "food" else "foods"}" else null,
        if (savedMeals > 0) "$savedMeals ${if (savedMeals == 1) "meal" else "meals"}" else null
    ).joinToString(" · ") + " logged"
}

@Serializable enum class ExerciseType { Strength, Cardio }
@Serializable @Entity(tableName = "exercises")
data class Exercise(@PrimaryKey val id: String = newId(), val name: String, val description: String = "", val type: ExerciseType = ExerciseType.Strength, val tags: List<String> = emptyList())
@Serializable data class StrengthSet(val reps: Int = 8, val load: Double? = null) {
    fun validate() { require(reps > 0) { "Reps must be positive." }; require(load == null || load.isFinite() && load >= 0) { "Load must be nonnegative." } }
}
@Serializable data class Cardio(val minutes: Double, val distance: Double? = null, val manualPace: Double? = null, val incline: Double? = null) {
    val pace: Double? get() = if (distance != null) minutes / distance else manualPace
    fun validate() {
        require(minutes.isFinite() && minutes > 0) { "Duration must be positive." }
        listOf(distance, manualPace).forEach { require(it == null || it.isFinite() && it > 0) { "Distance and pace must be positive when supplied." } }
        require(incline == null || incline.isFinite() && incline >= 0) { "Incline must be nonnegative." }
        require(pace == null || pace!!.isFinite()) { "Pace is too large." }
    }
}
@Serializable data class WorkoutItem(
    val id: String = newId(), val exerciseId: String, val name: String, val description: String,
    val type: ExerciseType, val tags: List<String> = emptyList(), val sets: List<StrengthSet> = listOf(StrengthSet()),
    val cardio: Cardio? = null, val completed: Boolean = false
) {
    fun validate() {
        requireName(name)
        require(id.isNotBlank() && exerciseId.isNotBlank()) { "Exercise snapshot IDs must not be blank." }
        require(tags.all { it.isNotBlank() }) { "Exercise tags must not be blank." }
        if (type == ExerciseType.Strength) { require(sets.isNotEmpty()) { "Add at least one set." }; sets.forEach { it.validate() } }
        else { requireNotNull(cardio) { "Enter cardio duration." }.validate() }
    }
}
fun Exercise.planned() = WorkoutItem(exerciseId = id, name = name, description = description, type = type, tags = tags, cardio = if (type == ExerciseType.Cardio) Cardio(20.0) else null)
@Serializable @Entity(tableName = "routines")
data class Routine(@PrimaryKey val id: String = newId(), val name: String, val items: List<WorkoutItem>)
@Serializable @Entity(tableName = "sessions")
data class Session(@PrimaryKey val id: String = newId(), val date: String, val name: String, val items: List<WorkoutItem>) {
    val completed: Boolean get() = items.isNotEmpty() && items.all { it.completed }
    fun repeated(date: LocalDate) = copy(id = newId(), date = date.toString(), items = items.map { it.copy(id = newId(), completed = false) })
}
@Serializable @Entity(tableName = "weights")
data class Weight(@PrimaryKey val date: String, val kg: Double, val note: String = "")
@Serializable enum class WeightUnit(val symbol: String, val label: String) {
    Kg("kg", "Kilograms"), Lb("lb", "Pounds");
    fun fromKg(kg: Double): Double = if (this == Kg) kg else kg / 0.45359237
    fun toKg(value: Double): Double = if (this == Kg) value else value * 0.45359237
}
@Serializable @Entity(tableName = "profile")
data class Profile(@PrimaryKey val id: Int = 1, val name: String = "", val weightTarget: Double? = null, val calories: Double? = null, val protein: Double? = null, val carbs: Double? = null, val fat: Double? = null, val weeklySessions: Int? = null,
    @androidx.room.ColumnInfo(defaultValue = "'Kg'") val weightUnit: WeightUnit = WeightUnit.Kg,
    val stepTarget: Int? = null
) {
    fun validate() {
        require(id == 1); require(name.length <= 200)
        require(weightTarget == null || weightTarget.isFinite() && weightTarget > 0)
        listOf(calories, protein, carbs, fat).forEach { require(it == null || it.isFinite() && it >= 0) }
        require(weeklySessions == null || weeklySessions >= 0)
        require(stepTarget == null || stepTarget > 0) { "Daily target steps must be positive." }
    }
}
@Serializable data class Backup(
    val version: Int = 1, val foods: List<Food> = emptyList(), val entries: List<MealEntry> = emptyList(),
    val exercises: List<Exercise> = emptyList(), val routines: List<Routine> = emptyList(),
    val sessions: List<Session> = emptyList(), val weights: List<Weight> = emptyList(), val profile: Profile = Profile(),
    val savedMeals: List<SavedMeal> = emptyList(),
    val steps: List<DailySteps> = emptyList()
) {
    fun validate() {
        require(version == 1) { "Unsupported backup version: $version." }
        fun ids(values: List<String>) { require(values.all { it.isNotBlank() } && values.distinct().size == values.size) { "Backup contains missing or duplicate IDs." } }
        ids(foods.map { it.id }); ids(entries.map { it.id }); ids(exercises.map { it.id }); ids(routines.map { it.id }); ids(sessions.map { it.id }); ids(weights.map { it.date })
        foods.forEach { it.validate() }
        ids(savedMeals.map { it.id }); savedMeals.forEach { it.validate() }
        entries.forEach {
            LocalDate.parse(it.date); require(it.meal in meals); requireName(it.foodName); require(it.foodId.isNotBlank())
            it.nutrition.validate(); it.basisNutrition.validate()
            if (it.foods.isNotEmpty()) {
                it.foods.forEach { food -> food.validate() }
                require(it.basisUnit == "meal" && it.basisQuantity == 1.0 && it.servings.isEmpty())
                require(it.foods.fold(Nutrition()) { total, food -> total + food.nutrition() } == it.basisNutrition) { "Meal ingredients do not match nutrition." }
            }
            if (it.isOneOff) {
                require(it.foods.isEmpty() && it.servings.isEmpty() && it.basisUnit == "one-off" && it.basisQuantity == 1.0 && it.unit == "one-off" && it.quantity == 1.0)
            }
            val recomputed = it.resized(it.quantity, it.unit).nutrition
            require(recomputed == it.nutrition) { "A meal snapshot has inconsistent nutrition." }
            Food(id = it.foodId, name = it.foodName, basisUnit = it.basisUnit, basisQuantity = it.basisQuantity, nutrition = it.basisNutrition, servings = it.servings).validate()
        }
        entries.groupBy { it.date }.values.forEach { it.totals() }
        exercises.forEach { requireName(it.name); require(it.tags.all { t -> t.isNotBlank() }) }
        routines.forEach { requireName(it.name); require(it.items.isNotEmpty()); ids(it.items.map { i -> i.id }); it.items.forEach { i -> i.validate(); require(!i.completed) { "Routine templates cannot be completed." } } }
        sessions.forEach { LocalDate.parse(it.date); requireName(it.name); ids(it.items.map { i -> i.id }); it.items.forEach { i -> i.validate() } }
        weights.forEach { LocalDate.parse(it.date); require(it.kg.isFinite() && it.kg > 0) { "Weight must be positive." } }
        ids(steps.map { it.date }); steps.forEach {
            LocalDate.parse(it.date)
            require(it.count >= 0) { "Steps must be nonnegative." }
            var hourlyTotal = 0L
            it.hourly.forEach { (hour, count) ->
                require(hour in 0..23) { "Step hour must be between 0 and 23." }
                require(count >= 0) { "Hourly steps must be nonnegative." }
                require(count <= it.count - hourlyTotal) { "Hourly steps cannot exceed the daily total." }
                hourlyTotal += count
            }
            it.hourlyMovingMinutes.forEach { (hour, minutes) ->
                require(hour in 0..23) { "Moving minute hour must be between 0 and 23." }
                require(minutes in 0..60) { "Hourly moving minutes must be between 0 and 60." }
                require(minutes == 0 || it.count > 0) { "Moving minutes require recorded steps." }
            }
        }
        profile.validate()
    }
    fun summary() = "${foods.size} foods, ${savedMeals.size} saved meals, ${entries.size} meal entries, ${exercises.size} exercises, ${routines.size} routines, ${sessions.size} sessions, ${weights.size} weights, ${steps.size} daily step totals and profile targets."
}
fun decodeBackup(text: String): Backup {
    val root = backupJson.parseToJsonElement(text)
    require(root is kotlinx.serialization.json.JsonObject && root.keys.containsAll(listOf("version", "foods", "entries", "exercises", "routines", "sessions", "weights", "profile"))) { "Not a complete Make Fit backup." }
    return backupJson.decodeFromString<Backup>(text).also { it.validate() }
}
fun weeklyCount(sessions: List<Session>, date: LocalDate): Int {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return sessions.count { it.completed && LocalDate.parse(it.date) >= monday && LocalDate.parse(it.date) < monday.plusDays(7) }
}
fun historyDates(end: LocalDate, days: Int) = (days - 1 downTo 0).map { end.minusDays(it.toLong()) }
fun weightHistory(weights: List<Weight>, end: LocalDate, days: Int): List<Pair<LocalDate, Double?>> =
    historyDates(end, days).map { date -> date to weights.find { it.date == date.toString() }?.kg }
