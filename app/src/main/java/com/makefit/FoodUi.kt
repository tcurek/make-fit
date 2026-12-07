package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable fun FoodEditor(food: Food?, dismiss: () -> Unit, save: suspend (Food) -> Unit) {
    val context = LocalContext.current
    val photoSaver = remember(context) { foodPhotoSaver(context) }
    var photos by rememberSaveable(stateSaver = photoSaver) { mutableStateOf(food?.photos ?: emptyList()) }
    var name by rememberSaveable { mutableStateOf(food?.name ?: "") }
    var brand by rememberSaveable { mutableStateOf(food?.brand ?: "") }
    var tags by rememberSaveable { mutableStateOf(food?.tags?.joinToString(", ") ?: "") }
    var description by rememberSaveable { mutableStateOf(food?.description ?: "") }
    var unit by rememberSaveable { mutableStateOf(food?.basisUnit ?: "g") }
    var customUnit by rememberSaveable { mutableStateOf(unit !in standardUnits) }
    var equivalentUnit by rememberSaveable { mutableStateOf("g") }
    var equivalentQuantity by rememberSaveable { mutableStateOf("") }
    var basis by rememberSaveable { mutableStateOf(food?.basisQuantity?.toString() ?: "100") }
    var calories by rememberSaveable { mutableStateOf(food?.nutrition?.calories?.toString() ?: "") }
    var protein by rememberSaveable { mutableStateOf(food?.nutrition?.protein?.toString() ?: "") }
    var carbs by rememberSaveable { mutableStateOf(food?.nutrition?.carbs?.toString() ?: "") }
    var fat by rememberSaveable { mutableStateOf(food?.nutrition?.fat?.toString() ?: "") }
    var mappings by rememberSaveable { mutableStateOf(food?.servings?.joinToString("\n") { "${it.name}=${food.basisQuantity / it.basisAmount}" } ?: "") }
    Editor(if (food == null) "New food" else "Edit food", dismiss, {
        val f = Food(id = food?.id ?: newId(), name = name.trim(), brand = brand.trim(), basisUnit = unit.trim(), basisQuantity = number(basis, "Serving size", true),
            nutrition = Nutrition(number(calories, "Calories"), number(protein, "Protein"), number(carbs, "Carbs"), number(fat, "Fat")),
            servings = mappings.lines().filter { it.isNotBlank() }.map {
                val pair = it.split('='); require(pair.size == 2) { "Use one unit=quantity per line, e.g. g=50 or cup=1." }
                Serving(pair[0].trim(), number(basis, "Serving size", true) / number(pair[1], "Serving equivalent", true))
            }, archived = food?.archived ?: false, description = description.trim(),
            tags = tags.split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct(), photos = photos)
        f.validate(); save(f)
    }) {
        Field("Food title (required)", name, { name = it }, capitalizeFirst = true)
        Text("Serving & nutrition", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        NumberField("Serving size (required)", basis, { basis = it })
        val unitOptions = standardUnits + "Custom unit"
        UnitChoices("Serving unit", unitOptions, if (customUnit) "Custom unit" else unit) {
            customUnit = it == "Custom unit"
            unit = if (customUnit) "" else it
        }
        if (customUnit) Field("Serving units (e.g. g, ml, egg, slice)", unit, { unit = it })
        Text("Nutrition below is for $basis ${unit.ifBlank { "units" }}. Log any fraction, such as 0.75 serving.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("Calories (cal)", calories, { calories = it }, Modifier.weight(1f))
            NumberField("Protein (g)", protein, { protein = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("Carbs (g)", carbs, { carbs = it }, Modifier.weight(1f))
            NumberField("Fat (g)", fat, { fat = it }, Modifier.weight(1f))
        }
        HorizontalDivider()
        Text("Make it easy to find · optional", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Field("Description (optional)", description, { description = it }, singleLine = false, capitalizeFirst = true)
        Field("Brand (optional)", brand, { brand = it }, capitalizeFirst = true)
        Field("Tags (comma separated)", tags, { tags = it }, capitalizeFirst = true)
        FoodPhotos(photos, { photos = it })
        HorizontalDivider()
        Text("Food-specific equivalents (optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Add equivalents to switch between weight, volume or fruit and vegetable sizes. For example, 1 medium apple = 180 g. Sizes are specific to each food; they are never estimated.")
        UnitChoices("Equivalent unit", standardUnits.filter { it != unit }, equivalentUnit) { equivalentUnit = it }
        NumberField("Equivalent quantity for the serving above", equivalentQuantity, { equivalentQuantity = it })
        OutlinedButton(enabled = equivalentUnit != unit && equivalentQuantity.toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true, onClick = {
            mappings = (mappings.lines().filter { it.isNotBlank() && it.substringBefore('=').trim() != equivalentUnit } + "$equivalentUnit=$equivalentQuantity").joinToString("\n")
            equivalentQuantity = ""
        }) { Text("Add equivalent") }
        Field("One label serving equals (unit=quantity)", mappings, { mappings = it }, singleLine = false)
        Text("Cups and spoons use US customary measures. Weight ↔ volume requires a food-specific equivalent.")
    }
}
@Composable fun PortionEditor(food: Food?, entry: MealEntry?, date: LocalDate, dismiss: () -> Unit, save: suspend (MealEntry) -> Unit, initialMeal: String = "Breakfast") {
    val snapshot = remember { food ?: Food(id = entry!!.foodId, name = entry.foodName, basisUnit = entry.basisUnit, basisQuantity = entry.basisQuantity, nutrition = entry.basisNutrition, servings = entry.servings) }
    var quantity by rememberSaveable { mutableStateOf(entry?.quantity?.toString() ?: snapshot.basisQuantity.toString()) }
    var unit by rememberSaveable { mutableStateOf(entry?.unit ?: snapshot.basisUnit) }
    var meal by rememberSaveable { mutableStateOf(entry?.meal ?: initialMeal) }
    var portions by rememberSaveable {
        mutableStateOf(entry?.let { snapshot.quantityIn(it.quantity, it.unit, "serving").pretty() } ?: "1")
    }
    Editor("Log ${snapshot.name}", dismiss, {
        val q = number(quantity, "Portion", true)
        save(if (entry != null) entry.resized(q, unit).copy(meal = meal) else snapshot.log(date, meal, q, unit))
    }) {
        Text(date.toString()); Choices("Meal", meals, meal, { meal = it })
        Text("1 portion = ${snapshot.basisQuantity.pretty()} ${snapshot.basisUnit}")
        Field("Portions", portions, { value ->
            if (isPortionInput(value)) {
                portions = value
                unit = snapshot.basisUnit
                quantity = value.toDoubleOrNull()?.let { (it * snapshot.basisQuantity).pretty() } ?: ""
            }
        }, keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
        ActionRow {
            listOf("0.5" to "½ portion", "1" to "1 portion", "2" to "2 portions").forEach { (amount, label) ->
                FilterChip(selected = portions.toDoubleOrNull() == amount.toDouble(), onClick = {
                    portions = amount
                    unit = snapshot.basisUnit
                    quantity = (amount.toDouble() * snapshot.basisQuantity).pretty()
                }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Field("Quantity", quantity, { value ->
            quantity = value
            portions = runCatching { snapshot.quantityIn(number(value, "Portion", true), unit, "serving").pretty() }.getOrDefault("")
        }, keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
        UnitChoices("Unit", snapshot.units(), unit) { next ->
            runCatching { snapshot.quantityIn(number(quantity, "Portion", true), unit, next) }
                .onSuccess { quantity = it.toString() }
            unit = next
        }
        val preview = runCatching { snapshot.portion(number(quantity, "Portion", true), unit) }.getOrNull()
        preview?.let {
            NutritionText(it)
            if (entry != null && entry.foods.isNotEmpty()) {
                Text("Food amounts eaten", style = MaterialTheme.typography.titleMedium)
                MealFoodBreakdown(entry.foods, number(quantity, "Portion", true))
            }
        }
        if (preview == null) Text("Enter a positive quantity in an available unit.", color = MaterialTheme.colorScheme.error)
        if (entry != null) Text("Uses nutrition saved with this historical entry.")
    }
}
@Composable fun OneOffEditor(entry: MealEntry?, date: LocalDate, initialMeal: String, dismiss: () -> Unit, save: suspend (MealEntry) -> Unit) {
    var meal by rememberSaveable { mutableStateOf(entry?.meal ?: initialMeal) }
    var calories by rememberSaveable { mutableStateOf(entry?.nutrition?.calories?.pretty() ?: "") }
    var protein by rememberSaveable { mutableStateOf(entry?.nutrition?.protein?.takeIf { it > 0 }?.pretty() ?: "") }
    var carbs by rememberSaveable { mutableStateOf(entry?.nutrition?.carbs?.takeIf { it > 0 }?.pretty() ?: "") }
    var fat by rememberSaveable { mutableStateOf(entry?.nutrition?.fat?.takeIf { it > 0 }?.pretty() ?: "") }
    var label by rememberSaveable { mutableStateOf(entry?.foodName?.takeUnless { it == ONE_OFF_DEFAULT_NAME } ?: "") }
    Editor(if (entry == null) "Add one-off" else "Edit one-off", dismiss, {
        val nutrition = oneOffNutrition(calories, protein, carbs, fat)
        save(oneOffEntry(date, meal, nutrition, label, id = entry?.id ?: newId()))
    }) {
        Text(date.toString())
        Choices("Meal", meals, meal, { meal = it })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("Calories (cal)", calories, { calories = it }, Modifier.weight(1f))
            NumberField("Protein (g)", protein, { protein = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("Carbs (g)", carbs, { carbs = it }, Modifier.weight(1f))
            NumberField("Fat (g)", fat, { fat = it }, Modifier.weight(1f))
        }
        Text("Leave calories blank to estimate from macros.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        runCatching { oneOffNutrition(calories, protein, carbs, fat) }.getOrNull()?.let { NutritionText(it) }
        Field("Label (optional)", label, { label = it }, capitalizeFirst = true)
    }
}
@Composable fun MealsScreen(state: Backup, date: LocalDate, repo: Repository, notify: (suspend () -> Unit) -> Unit, remove: (MealEntry) -> Unit, openLibrary: () -> Unit) {
    var deletion by remember { mutableStateOf<DeleteRequest?>(null) }
    var addingMeal by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var viewingMeal by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var logMeal by remember { mutableStateOf("Breakfast") }
    var create by remember { mutableStateOf(false) }
    var foodDestination by remember { mutableStateOf<String?>(null) }
    var createMeal by remember { mutableStateOf(false) }
    var logSavedMeal by remember { mutableStateOf<SavedMeal?>(null) }
    var log by remember { mutableStateOf<Food?>(null) }
    var portion by remember { mutableStateOf<MealEntry?>(null) }
    var oneOffMeal by remember { mutableStateOf<String?>(null) }
    var editingOneOff by remember { mutableStateOf<MealEntry?>(null) }
    val entries = state.entries.filter { it.date == date.toString() }
    PageHeader("Your meals", "Choose a meal below to log what you ate.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = { create = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Food")
        }
        FilledTonalButton(onClick = { createMeal = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Meal")
        }
    }
    OutlinedButton(onClick = openLibrary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Food & meal library")
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, contentDescription = null)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    meals.forEach { meal ->
        val items = entries.filter { it.meal == meal }
        Card(
            onClick = { viewingMeal = meal },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "View $meal details" },
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = cardBorder()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MealTimeIcon(meal)
                            Text(meal, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Text(mealEntryCount(items), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = { addingMeal = meal }, modifier = Modifier.semantics { contentDescription = "Add food to $meal" }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        NutritionText(items.totals())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("View details", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
    viewingMeal?.let { meal ->
        MealDetailsPane(meal, date, entries.filter { it.meal == meal },
            dismiss = { viewingMeal = null },
            add = { addingMeal = meal },
            edit = { entry -> if (entry.isOneOff) editingOneOff = entry else portion = entry },
            duplicate = { entry -> notify { repo.saveEntry(entry.copy(id = newId())) } },
            delete = { entry ->
                val message = if (entry.isOneOff) "Delete this one-off entry from ${entry.meal}?" else "Delete this logged entry from ${entry.meal}? Your food library is not affected."
                deletion = DeleteRequest(entry.foodName, message, undoable = true) { remove(entry) }
            })
    }
    deletion?.let { DeleteConfirmation(it) { deletion = null } }
    addingMeal?.let { meal ->
        FoodPickerPane(state, meal, date, { addingMeal = null }, { food ->
            addingMeal = null; logMeal = meal; log = food
        }, { saved -> addingMeal = null; logMeal = meal; logSavedMeal = saved }, createFood = {
            addingMeal = null
            foodDestination = meal
            create = true
        }, addOneOff = {
            addingMeal = null
            oneOffMeal = meal
        })
    }
    if (createMeal) SavedMealEditor(null, state.foods, { createMeal = false }, { repo.dao.savedMeal(it) })
    logSavedMeal?.let { saved -> SavedMealPortionEditor(saved, date, logMeal, { logSavedMeal = null }, { repo.saveEntry(it) }) }
    if (create) FoodEditor(null, { create = false; foodDestination = null }, { food ->
        repo.dao.food(food)
        foodDestination?.let { meal -> logMeal = meal; log = food }
    })
    log?.let { f -> PortionEditor(f, null, date, { log = null }, { repo.saveEntry(it) }, initialMeal = logMeal) }
    portion?.let { e -> PortionEditor(null, e, date, { portion = null }, { repo.saveEntry(it) }) }
    oneOffMeal?.let { meal -> OneOffEditor(null, date, meal, { oneOffMeal = null }, { repo.saveEntry(it) }) }
    editingOneOff?.let { entry -> OneOffEditor(entry, LocalDate.parse(entry.date), entry.meal, { editingOneOff = null }, { repo.saveEntry(it) }) }
}
