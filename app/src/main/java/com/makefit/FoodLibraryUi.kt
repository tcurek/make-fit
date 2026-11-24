package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable fun FoodLibraryScreen(state: Backup, date: LocalDate, repo: Repository, back: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var createFood by remember { mutableStateOf(false) }
    var createMeal by remember { mutableStateOf(false) }
    var editFood by remember { mutableStateOf<Food?>(null) }
    var editMeal by remember { mutableStateOf<SavedMeal?>(null) }
    var logFood by remember { mutableStateOf<Food?>(null) }
    var logMeal by remember { mutableStateOf<SavedMeal?>(null) }
    var deletion by remember { mutableStateOf<DeleteRequest?>(null) }
    val recent = state.entries.asReversed().map { it.foodId }.distinct().take(8)
    val savedMeals = state.savedMeals.filter { it.matches(query) }
    val foods = state.foods.filter { !it.archived && (it.matches(query) || it.brand.contains(query, true) || it.description.contains(query, true)) }
        .sortedBy { if (query.isBlank() && it.id in recent) recent.indexOf(it.id) else Int.MAX_VALUE }
    val archived = state.foods.filter { it.archived && it.name.contains(query, true) }
    fun deleteFood(food: Food) {
        deletion = DeleteRequest(food.name, "Delete this food from your library? Previously logged entries and saved meals will be kept.") { repo.dao.deleteFood(food.id) }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Back to meals") }
                Text("Food & meal library", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            }
            Field("Search food, meal, brand or tag", query, { query = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = { createFood = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add food")
                }
                FilledTonalButton(onClick = { createMeal = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add meal")
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (savedMeals.isEmpty() && foods.isEmpty() && archived.isEmpty()) item {
                Text(if (query.isBlank()) "Your library is empty. Create a food or meal to get started." else "No matching foods or meals.")
            }
            items(savedMeals, key = { "meal:${it.id}" }, contentType = { "meal" }) { saved ->
                Section("${saved.name} · Meal") {
                    NutritionText(saved.nutrition())
                    MealFoodBreakdown(saved.foods)
                    ActionRow {
                        Button(onClick = { logMeal = saved }) { Text("Log meal") }
                        TextButton(onClick = { editMeal = saved }) { Text("Edit meal") }
                        TextButton(onClick = {
                            deletion = DeleteRequest(saved.name, "Delete this saved meal? Previously logged meals will be kept.") { repo.dao.deleteSavedMeal(saved.id) }
                        }) { Text("Delete meal") }
                    }
                }
            }
            items(foods, key = { "food:${it.id}" }, contentType = { "food" }) { food ->
                LibraryFoodCard(food) {
                    if (food.description.isNotBlank()) Text(food.description)
                    Text("Per ${food.basisQuantity.pretty()} ${food.basisUnit}" + if (food.id in recent) " · Recent" else "")
                    NutritionText(food.nutrition)
                    ActionRow {
                        Button(onClick = { logFood = food }) { Text("Log food") }
                        TextButton(onClick = { editFood = food }) { Text("Edit food") }
                        TextButton(onClick = { deleteFood(food) }) { Text("Delete food") }
                    }
                }
            }
            items(archived, key = { "archived:${it.id}" }, contentType = { "archived" }) { food ->
                LibraryFoodCard(food, archived = true) {
                    TextButton(onClick = { deleteFood(food) }) { Text("Delete food") }
                }
            }
        }
    }
    if (createFood || editFood != null) FoodEditor(editFood, { createFood = false; editFood = null }, { repo.dao.food(it) })
    if (createMeal || editMeal != null) SavedMealEditor(editMeal, state.foods, { createMeal = false; editMeal = null }, { repo.dao.savedMeal(it) })
    logFood?.let { food -> PortionEditor(food, null, date, { logFood = null }, { repo.saveEntry(it) }) }
    logMeal?.let { meal -> SavedMealPortionEditor(meal, date, "Breakfast", { logMeal = null }, { repo.saveEntry(it) }) }
    deletion?.let { DeleteConfirmation(it) { deletion = null } }
}
