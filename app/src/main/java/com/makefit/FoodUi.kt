package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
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
        FoodPhotos(photos, { photos = it })
        Field("Food title (required)", name, { name = it })
        Field("Description (optional)", description, { description = it }, singleLine = false)
        Field("Brand (optional)", brand, { brand = it })
        Field("Tags (comma separated)", tags, { tags = it })
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Field("Serving size (required)", basis, { basis = it })
        val unitOptions = standardUnits + "Custom unit"
        UnitChoices("Serving unit", unitOptions, if (customUnit) "Custom unit" else unit) {
            customUnit = it == "Custom unit"
            unit = if (customUnit) "" else it
        }
        if (customUnit) Field("Serving units (e.g. g, ml, egg, slice)", unit, { unit = it })
        Text("Nutrition below is for $basis ${unit.ifBlank { "units" }}. Log any fraction, such as 0.75 serving.")
        Field("Calories (kcal)", calories, { calories = it }); Field("Protein (g)", protein, { protein = it }); Field("Carbs (g)", carbs, { carbs = it }); Field("Fat (g)", fat, { fat = it })
        Text("Food-specific equivalents (optional)")
        Text("Add equivalents to switch between weight, volume or fruit and vegetable sizes. For example, 1 medium apple = 180 g. Sizes are specific to each food; they are never estimated.")
        UnitChoices("Equivalent unit", standardUnits.filter { it != unit }, equivalentUnit) { equivalentUnit = it }
        Field("Equivalent quantity for the serving above", equivalentQuantity, { equivalentQuantity = it })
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
@Composable fun MealsScreen(state: Backup, date: LocalDate, repo: Repository, notify: (suspend () -> Unit) -> Unit, remove: (MealEntry) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var deletion by remember { mutableStateOf<DeleteRequest?>(null) }
    var addingMeal by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var viewingMeal by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var logMeal by remember { mutableStateOf("Breakfast") }
    var create by remember { mutableStateOf(false) }
    var createMeal by remember { mutableStateOf(false) }
    var editMeal by remember { mutableStateOf<SavedMeal?>(null) }
    var logSavedMeal by remember { mutableStateOf<SavedMeal?>(null) }
    var edit by remember { mutableStateOf<Food?>(null) }
    var log by remember { mutableStateOf<Food?>(null) }
    var portion by remember { mutableStateOf<MealEntry?>(null) }
    var copy by remember { mutableStateOf(false) }
    var copyMeal by rememberSaveable { mutableStateOf("Entire day") }
    var destination by rememberSaveable { mutableStateOf(date.toString()) }
    val entries = state.entries.filter { it.date == date.toString() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Your meals", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        FilledTonalButton(onClick = { create = true }) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Food")
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(onClick = { createMeal = true }) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Meal")
        }
    }
    Section("Daily meals") {
        NutritionText(entries.totals())
        if (entries.isEmpty()) Text("A fresh start. Add your first food below.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { copy = true }, enabled = entries.isNotEmpty()) { Text("Copy meal or day") }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    meals.forEach { meal ->
        val items = entries.filter { it.meal == meal }
        Card(onClick = { viewingMeal = meal }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "View $meal details" }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(meal, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(mealEntryCount(items), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = { addingMeal = meal }, modifier = Modifier.semantics { contentDescription = "Add food to $meal" }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                }
                NutritionText(items.totals())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("View details", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    Section("Food & meal library") {
        Field("Search food, meal, brand or tag", query, { query = it })
        state.savedMeals.filter { it.matches(query) }.forEach { saved ->
            Text("${saved.name} · Meal", style = MaterialTheme.typography.titleSmall)
            NutritionText(saved.nutrition())
            MealFoodBreakdown(saved.foods)
            ActionRow {
                Button(onClick = { logMeal = "Breakfast"; logSavedMeal = saved }) { Text("Log meal") }
                TextButton(onClick = { editMeal = saved }) { Text("Edit meal") }
                TextButton(onClick = {
                    deletion = DeleteRequest(saved.name, "Delete this saved meal? Previously logged meals will be kept.") { repo.dao.deleteSavedMeal(saved.id) }
                }) { Text("Delete meal") }
            }
        }
        val recent = state.entries.asReversed().map { it.foodId }.distinct().take(8)
        val foods = state.foods.filter { !it.archived && (it.matches(query) || it.brand.contains(query, true) || it.description.contains(query, true)) }
            .sortedBy { if (query.isBlank() && it.id in recent) recent.indexOf(it.id) else Int.MAX_VALUE }
        if (foods.isEmpty()) Text("No matching foods. Your library starts empty.")
        foods.forEach { f ->
            Text(f.name + if (f.brand.isBlank()) "" else " · ${f.brand}", style = MaterialTheme.typography.titleSmall)
            if (f.description.isNotBlank()) Text(f.description)
            Text("Per ${f.basisQuantity.pretty()} ${f.basisUnit}" + if (f.id in recent) " · Recent" else "")
            NutritionText(f.nutrition)
            ActionRow {
                Button(onClick = { logMeal = "Breakfast"; log = f }) { Text("Log food") }
                TextButton(onClick = { edit = f }) { Text("Edit food") }
                TextButton(onClick = {
                    deletion = DeleteRequest(f.name, "Delete this food from your library? Previously logged entries and saved meals will be kept.") { repo.dao.deleteFood(f.id) }
                }) { Text("Delete food") }
            }
        }
        state.foods.filter { it.archived && it.name.contains(query, true) }.forEach { f ->
            Text(f.name)
            TextButton(onClick = {
                deletion = DeleteRequest(f.name, "Delete this food from your library? Previously logged entries and saved meals will be kept.") { repo.dao.deleteFood(f.id) }
            }) { Text("Delete food") }
        }
    }
    viewingMeal?.let { meal ->
        MealDetailsPane(meal, date, entries.filter { it.meal == meal },
            dismiss = { viewingMeal = null },
            add = { addingMeal = meal },
            edit = { portion = it },
            duplicate = { entry -> notify { repo.saveEntry(entry.copy(id = newId())) } },
            delete = { entry ->
                deletion = DeleteRequest(entry.foodName, "Delete this logged entry from ${entry.meal}? Your food library is not affected.", undoable = true) { remove(entry) }
            })
    }
    deletion?.let { DeleteConfirmation(it) { deletion = null } }
    addingMeal?.let { meal ->
        FoodPickerPane(state, meal, date, { addingMeal = null }, { food ->
            addingMeal = null; logMeal = meal; log = food
        }, { saved -> addingMeal = null; logMeal = meal; logSavedMeal = saved })
    }
    if (createMeal || editMeal != null) SavedMealEditor(editMeal, state.foods, { createMeal = false; editMeal = null }, { repo.dao.savedMeal(it) })
    logSavedMeal?.let { saved -> SavedMealPortionEditor(saved, date, logMeal, { logSavedMeal = null }, { repo.saveEntry(it) }) }
    if (create || edit != null) FoodEditor(edit, { create = false; edit = null }, { repo.dao.food(it) })
    log?.let { f -> PortionEditor(f, null, date, { log = null }, { repo.saveEntry(it) }, initialMeal = logMeal) }
    portion?.let { e -> PortionEditor(null, e, date, { portion = null }, { repo.saveEntry(it) }) }
    if (copy) Editor("Copy meals (adds entries)", { copy = false }, {
        val target = LocalDate.parse(destination)
        repo.copyMeals(date.toString(), target.toString(), copyMeal.takeIf { it != "Entire day" })
    }) {
        Text("Existing entries at the destination are kept, including when copying to the same date.")
        Choices("Copy", listOf("Entire day") + meals, copyMeal, { copyMeal = it })
        Field("Destination (YYYY-MM-DD)", destination, { destination = it })
    }
}
