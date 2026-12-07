package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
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
internal fun mealTimeColor(meal: String): Color = when (meal) {
    "Breakfast" -> MaterialTheme.colorScheme.tertiary
    "Lunch" -> MaterialTheme.colorScheme.primary
    "Dinner" -> MaterialTheme.colorScheme.secondary
    "Snack" -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.primary
}

@Composable
internal fun mealTimeBadgeColors(meal: String): Pair<Color, Color> = when (meal) {
    "Breakfast" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    "Lunch" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    "Dinner" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    "Snack" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
}

@Composable
fun MealTimeIcon(meal: String) {
    val tint = mealTimeColor(meal)
    Surface(shape = RoundedCornerShape(10.dp), color = tint.copy(alpha = 0.14f)) {
        Icon(mealTimeIcon(meal), contentDescription = null, modifier = Modifier.padding(6.dp).size(20.dp), tint = tint)
    }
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
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = dismiss) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close meal details") }
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MealTimeIcon(meal)
                                    Text(meal, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(date.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(onClick = add) { Text("Add food") }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                            border = cardBorder()
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(mealEntryCount(entries), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                NutritionText(entries.totals())
                            }
                        }
                    }
                    if (entries.isEmpty()) item {
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = cardBorder()
                        ) {
                            Text(
                                "Nothing here yet. Add a food or saved meal to get started.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                    items(entries, key = { it.id }) { entry ->
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = cardBorder()
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (entry.isOneOff) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(entry.foodName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            if (entry.foodName != ONE_OFF_DEFAULT_NAME) StatusPill("One-off")
                                        }
                                    } else {
                                        Text("${entry.foodName} • ${entry.quantity.pretty()} ${entry.unit}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                    NutritionText(entry.nutrition)
                                }
                                if (entry.foods.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Food amounts eaten", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            StatusPill("${entry.foods.size} ${if (entry.foods.size == 1) "food" else "foods"}")
                                        }
                                        MealFoodBreakdown(entry.foods, entry.quantity)
                                    }
                                }
                                CardFooterActions {
                                    CardActionButton(if (entry.isOneOff) "Edit" else "Edit portion", onClick = { edit(entry) })
                                    CardActionButton("Duplicate", onClick = { duplicate(entry) })
                                    CardActionButton("Delete entry", onClick = { delete(entry) }, destructive = true)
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
    if (foods.isEmpty()) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = subtleBorder()
    ) {
        Column(Modifier.fillMaxWidth()) {
            foods.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                }
                val nutrition = item.nutrition() * scale
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${item.food.name} · ${(item.quantity * scale).pretty()} ${item.unit}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${nutrition.calories.prettyNutrition()} cal",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        "P ${nutrition.protein.prettyNutrition()} g • C ${nutrition.carbs.prettyNutrition()} g • F ${nutrition.fat.prettyNutrition()} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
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
        Text("Food amounts below make 1 meal. Log a whole meal or a fraction of it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (items.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = subtleBorder()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Meal total (${items.size} ${if (items.size == 1) "food" else "foods"})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    NutritionText(items.fold(Nutrition()) { total, item -> total + item.nutrition() })
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { index, item ->
                    val itemNutrition = item.nutrition()
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = subtleBorder()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${item.food.name} · ${item.quantity.pretty()} ${item.unit}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${itemNutrition.calories.prettyNutrition()} cal",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "P ${itemNutrition.protein.prettyNutrition()} g • C ${itemNutrition.carbs.prettyNutrition()} g • F ${itemNutrition.fat.prettyNutrition()} g",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CardFooterActions {
                                CardActionButton("Edit amount", onClick = {
                                    selected = item.food; editing = index; quantity = item.quantity.toString(); unit = item.unit; error = null
                                })
                                CardActionButton("Remove food", onClick = {
                                    update(items.filterIndexed { i, _ -> i != index }); selected = null; editing = null
                                }, destructive = true)
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (selected == null) {
            Field("Search foods for this meal", query, { query = it })
            val matches = foods.filter { !it.archived && (it.matches(query) || it.brand.contains(query, true)) }
            if (matches.isEmpty()) Text("No foods found. Create a food first using + Food.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                matches.forEach { food ->
                    OutlinedButton(
                        onClick = { selected = food; editing = null; quantity = food.basisQuantity.toString(); unit = food.basisUnit; error = null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add ${food.name}", modifier = Modifier.weight(1f))
                    }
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    runCatching {
                        val item = MealFood(food, number(quantity, "Quantity", true), unit).also { it.validate() }
                        update(if (editing == null) items + item else items.mapIndexed { i, old -> if (i == editing) item else old })
                    }.onSuccess { selected = null; editing = null; query = ""; error = null }
                        .onFailure { error = it.message }
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(if (editing == null) "Add food" else "Update amount") }
                OutlinedButton(onClick = { selected = null; editing = null; error = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel food") }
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
