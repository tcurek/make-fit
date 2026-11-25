package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.DinnerDining
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import kotlinx.serialization.encodeToString
import java.time.LocalDate

private val SnackAppleIcon = ImageVector.Builder(
    name = "SnackApple", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    path(
        stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(12f, 8f)
        curveTo(8f, 4f, 3f, 7f, 3f, 12f)
        curveTo(3f, 17f, 6f, 22f, 9f, 21f)
        curveTo(11f, 20f, 13f, 20f, 15f, 21f)
        curveTo(18f, 22f, 21f, 17f, 21f, 12f)
        curveTo(21f, 7f, 16f, 4f, 12f, 8f)
        close()
        moveTo(12f, 8f)
        curveTo(11f, 5f, 12f, 3f, 14f, 2f)
        moveTo(14f, 5f)
        curveTo(17f, 5f, 18f, 3f, 18f, 2f)
        curveTo(15f, 2f, 14f, 3f, 14f, 5f)
        close()
    }
}.build()

internal fun mealTimeIcon(meal: String): ImageVector = when (meal) {
    "Breakfast" -> Icons.Outlined.LocalCafe
    "Lunch" -> Icons.Outlined.LunchDining
    "Dinner" -> Icons.Outlined.DinnerDining
    "Snack" -> SnackAppleIcon
    else -> Icons.Outlined.Restaurant
}

@Composable
fun MealTimeIcon(meal: String) {
    Icon(mealTimeIcon(meal), contentDescription = null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
}

@Composable
fun MealDetailsPane(
    meal: String, date: LocalDate, entries: List<MealEntry>, dismiss: () -> Unit,
    add: () -> Unit, edit: (MealEntry) -> Unit, duplicate: (MealEntry) -> Unit, delete: (MealEntry) -> Unit
) {
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = dismiss) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close meal details") }
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MealTimeIcon(meal)
                            Text(meal, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(date.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = add) { Text("Add food") }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(mealEntryCount(entries), style = MaterialTheme.typography.titleMedium)
                            NutritionText(entries.totals())
                        }
                    }
                    if (entries.isEmpty()) item {
                        Text("Nothing here yet. Add a food or saved meal to get started.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(entries, key = { it.id }) { entry ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${entry.foodName} • ${entry.quantity.pretty()} ${entry.unit}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                NutritionText(entry.nutrition)
                                if (entry.foods.isNotEmpty()) {
                                    HorizontalDivider()
                                    Text("Food amounts eaten", style = MaterialTheme.typography.labelLarge)
                                    MealFoodBreakdown(entry.foods, entry.quantity)
                                }
                                ActionRow {
                                    TextButton(onClick = { edit(entry) }) { Text("Edit portion") }
                                    TextButton(onClick = { duplicate(entry) }) { Text("Duplicate") }
                                    TextButton(onClick = { delete(entry) }) { Text("Delete entry") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MealFoodBreakdown(foods: List<MealFood>, scale: Double = 1.0) {
    foods.forEach { item ->
        Text("${item.food.name} · ${(item.quantity * scale).pretty()} ${item.unit}", style = MaterialTheme.typography.bodyMedium)
        NutritionText(item.nutrition() * scale)
    }
}

@Composable
fun SavedMealEditor(meal: SavedMeal?, foods: List<Food>, dismiss: () -> Unit, save: suspend (SavedMeal) -> Unit) {
    var name by rememberSaveable { mutableStateOf(meal?.name ?: "") }
    var itemsJson by rememberSaveable { mutableStateOf(backupJson.encodeToString(meal?.foods ?: emptyList<MealFood>())) }
    val items = remember(itemsJson) { backupJson.decodeFromString<List<MealFood>>(itemsJson) }
    fun update(value: List<MealFood>) { itemsJson = backupJson.encodeToString(value) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Food?>(null) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var quantity by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("g") }
    var error by remember { mutableStateOf<String?>(null) }
    Editor(if (meal == null) "New meal" else "Edit meal", dismiss, {
        require(selected == null) { "Add or cancel the current food first." }
        val value = SavedMeal(id = meal?.id ?: newId(), name = name.trim(), foods = items)
        value.validate(); save(value)
    }) {
        Field("Meal name", name, { name = it }, capitalizeFirst = true)
        Text("Food amounts below make 1 meal. Log a whole meal or a fraction of it.")
        if (items.isNotEmpty()) NutritionText(items.fold(Nutrition()) { total, item -> total + item.nutrition() })
        items.forEachIndexed { index, item ->
            HorizontalDivider()
            Text("${item.food.name} · ${item.quantity.pretty()} ${item.unit}")
            NutritionText(item.nutrition())
            ActionRow {
                TextButton(onClick = {
                    selected = item.food; editing = index; quantity = item.quantity.toString(); unit = item.unit; error = null
                }) { Text("Edit amount") }
                TextButton(onClick = { update(items.filterIndexed { i, _ -> i != index }); selected = null; editing = null }) { Text("Remove food") }
            }
        }
        HorizontalDivider()
        if (selected == null) {
            Field("Search foods for this meal", query, { query = it })
            val matches = foods.filter { !it.archived && (it.matches(query) || it.brand.contains(query, true)) }
            if (matches.isEmpty()) Text("No foods found. Create a food first using + Food.")
            matches.forEach { food ->
                OutlinedButton(onClick = { selected = food; editing = null; quantity = food.basisQuantity.toString(); unit = food.basisUnit; error = null }) {
                    Text("Add ${food.name}")
                }
            }
        } else {
            val food = selected!!
            Text(food.name, style = MaterialTheme.typography.titleMedium)
            NumberField("Food quantity", quantity, { quantity = it })
            UnitChoices("Food unit", food.units(), unit) { next ->
                runCatching { food.quantityIn(number(quantity, "Quantity", true), unit, next) }
                    .onSuccess { quantity = it.toString() }
                unit = next
            }
            val preview = runCatching { food.portion(number(quantity, "Quantity", true), unit) }.getOrNull()
            preview?.let { NutritionText(it) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    runCatching {
                        val item = MealFood(food, number(quantity, "Quantity", true), unit).also { it.validate() }
                        update(if (editing == null) items + item else items.mapIndexed { i, old -> if (i == editing) item else old })
                    }.onSuccess { selected = null; editing = null; query = ""; error = null }
                        .onFailure { error = it.message }
                }) { Text(if (editing == null) "Add food" else "Update amount") }
                TextButton(onClick = { selected = null; editing = null; error = null }) { Text("Cancel food") }
            }
        }
    }
}

@Composable
fun SavedMealPortionEditor(meal: SavedMeal, date: LocalDate, initialPeriod: String, dismiss: () -> Unit, save: suspend (MealEntry) -> Unit) {
    var portions by rememberSaveable { mutableStateOf("1") }
    var period by rememberSaveable { mutableStateOf(initialPeriod) }
    Editor("Log ${meal.name}", dismiss, { save(meal.log(date, period, number(portions, "Meals", true))) }) {
        Text(date.toString())
        Choices("Meal", meals, period, { period = it })
        NumberField("Number of meals", portions, { portions = it })
        Text("Use 0.5 for half a meal, 2 for two meals.")
        val scale = runCatching { number(portions, "Meals", true).also { meal.nutrition() * it } }.getOrNull()
        if (scale != null) {
            NutritionText(meal.nutrition() * scale)
            Text("Food amounts eaten", style = MaterialTheme.typography.titleMedium)
            MealFoodBreakdown(meal.foods, scale)
        } else Text("Enter a positive meal amount.", color = MaterialTheme.colorScheme.error)
    }
}
