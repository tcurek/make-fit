package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ExerciseLibraryScreen(state: Backup, repo: Repository, back: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var createExercise by remember { mutableStateOf(false) }
    var editExercise by remember { mutableStateOf<Exercise?>(null) }
    var deletion by remember { mutableStateOf<DeleteRequest?>(null) }
    val exercises = state.exercises.filter { exercise ->
        exercise.name.contains(query, true) || exercise.description.contains(query, true) ||
            exercise.tags.any { it.contains(query, true) } || exercise.type.name.contains(query, true)
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to workouts")
                }
                Text("Exercise library", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            }
            Field("Search exercise or tag", query, { query = it })
            FilledTonalButton(onClick = { createExercise = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create exercise")
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (exercises.isEmpty()) item {
                Text(if (query.isBlank()) "Your library is empty. Create an exercise to get started." else "No matching exercises.")
            }
            items(exercises, key = { it.id }) { exercise ->
                Section(
                    exercise.name,
                    headerAction = {
                        StatusPill(
                            exercise.type.name,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                ) {
                    if (exercise.tags.isNotEmpty()) {
                        Text(exercise.tags.joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    if (exercise.description.isNotBlank()) {
                        Text(exercise.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    CardFooterActions {
                        CardActionButton("Edit ${exercise.name}", onClick = { editExercise = exercise })
                        CardActionButton("Delete exercise", onClick = {
                            deletion = DeleteRequest(exercise.name, "Delete this exercise from your library? Existing routines and logged workouts will be kept.") {
                                repo.dao.deleteExercise(exercise.id)
                            }
                        }, destructive = true)
                    }
                }
            }
        }
    }
    if (createExercise || editExercise != null) ExerciseEditor(editExercise, {
        createExercise = false
        editExercise = null
    }, { repo.dao.exercise(it) })
    deletion?.let { DeleteConfirmation(it) { deletion = null } }
}
