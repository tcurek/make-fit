package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.LocalDate
import androidx.compose.ui.unit.dp

@Composable fun ExerciseEditor(exercise: Exercise?, dismiss: () -> Unit, save: suspend (Exercise) -> Unit) {
    var name by rememberSaveable { mutableStateOf(exercise?.name ?: "") }
    var description by rememberSaveable { mutableStateOf(exercise?.description ?: "") }
    var type by rememberSaveable { mutableStateOf(exercise?.type?.name ?: "Strength") }
    var tags by rememberSaveable { mutableStateOf(exercise?.tags?.joinToString(", ") ?: "") }
    Editor(if (exercise == null) "New exercise" else "Edit exercise", dismiss, {
        requireName(name)
        save(Exercise(exercise?.id ?: newId(), name.trim(), description, ExerciseType.valueOf(type), tags.split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct()))
    }) {
        Field("Exercise name", name, { name = it }, capitalizeFirst = true); Field("Short description", description, { description = it }, singleLine = false, capitalizeFirst = true)
        Choices("Type", ExerciseType.entries.map { it.name }, type, { type = it })
        Field("Tags (comma separated)", tags, { tags = it }, capitalizeFirst = true)
        Text("Examples: Day 3, Chest, Legs. Changes do not alter saved workouts or routines.")
    }
}
@Composable fun WorkoutItemEditor(item: WorkoutItem, routine: Boolean, dismiss: () -> Unit, save: (WorkoutItem) -> Unit) {
    val sets = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(item.sets.map { it.reps.toString() to (it.load?.pretty() ?: "") }) } }
    var minutes by rememberSaveable { mutableStateOf(item.cardio?.minutes?.pretty() ?: "") }
    var distance by rememberSaveable { mutableStateOf(item.cardio?.distance?.pretty() ?: "") }
    var pace by rememberSaveable { mutableStateOf(item.cardio?.manualPace?.pretty() ?: "") }
    var incline by rememberSaveable { mutableStateOf(item.cardio?.incline?.pretty() ?: "") }
    var completed by rememberSaveable { mutableStateOf(item.completed) }
    Editor(item.name, dismiss, {
        val updated = if (item.type == ExerciseType.Strength) item.copy(sets = sets.map { StrengthSet(reps(it.first), optionalNumber(it.second, "Load")) })
        else item.copy(cardio = Cardio(number(minutes, "Minutes", true), optionalNumber(distance, "Distance", true), optionalNumber(pace, "Pace", true), optionalNumber(incline, "Incline")))
        updated.validate(); save(updated.copy(completed = !routine && completed))
    }) {
        if (item.description.isNotBlank()) Text(item.description)
        if (item.type == ExerciseType.Strength) {
            sets.forEachIndexed { i, set ->
                Section("Set ${i + 1}") {
                    NumberField("Reps for set ${i + 1}", set.first, { sets[i] = it to sets[i].second }, integer = true)
                    NumberField("Load kg for set ${i + 1} (blank = unweighted)", set.second, { sets[i] = sets[i].first to it })
                    TextButton(enabled = sets.size > 1, onClick = { sets.removeAt(i) }) { Text("Remove set ${i + 1}") }
                }
            }
            OutlinedButton(onClick = { sets.add(sets.lastOrNull() ?: ("8" to "")) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Add set") }
        } else {
            NumberField("Duration (minutes)", minutes, { minutes = it }); NumberField("Distance km (optional)", distance, { distance = it })
            NumberField("Pace min/km (optional, used without distance)", pace, { pace = it }); NumberField("Incline % (optional)", incline, { incline = it })
            val derived = runCatching { number(minutes, "Duration", true) / number(distance, "Distance", true) }.getOrNull()
            if (derived != null && derived.isFinite()) Text("Calculated pace: ${derived.pretty()} min/km")
        }
        if (!routine) Row {
            Checkbox(checked = completed, onCheckedChange = { completed = it })
            Text("Exercise completed", modifier = androidx.compose.ui.Modifier.padding(top = 12.dp))
        }
    }
}
@Composable fun WorkoutEditor(
    title: String, initialName: String, initialItems: List<WorkoutItem>, exercises: List<Exercise>, routine: Boolean,
    dismiss: () -> Unit, save: suspend (String, List<WorkoutItem>) -> Unit,
    saveExercise: suspend (Exercise) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var items by remember { mutableStateOf(initialItems) }
    var editing by remember { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var creatingExercise by remember { mutableStateOf(false) }
    Editor(title, dismiss, {
        requireName(name); if (routine) require(items.isNotEmpty()) { "Add at least one exercise." }
        items.forEach { it.validate() }; save(name.trim(), items)
    }) {
        Field(if (routine) "Routine name" else "Session name", name, { name = it }, capitalizeFirst = true)
        Text(if (routine) "Ordered exercises with editable default sets and targets." else "Planned exercises count only after you mark them complete.")
        items.forEachIndexed { index, item ->
            Section("${index + 1}. ${item.name}") {
                ItemSummary(item)
                ActionRow {
                    TextButton(onClick = { editing = item.id }) { Text("Edit sets / targets") }
                    if (!routine) TextButton(onClick = { items = items.map { if (it.id == item.id) it.copy(completed = !it.completed) else it } }) { Text(if (item.completed) "Mark planned" else "Mark complete") }
                    TextButton(onClick = { items = items.filterNot { it.id == item.id } }) { Text("Remove exercise") }
                    if (index > 0) TextButton(onClick = { items = items.toMutableList().apply { add(index - 1, removeAt(index)) } }) { Text("Move up") }
                    if (index < items.lastIndex) TextButton(onClick = { items = items.toMutableList().apply { add(index + 1, removeAt(index)) } }) { Text("Move down") }
                }
            }
        }
        Field("Find exercise by name or tag", search, { search = it })
        val matches = exercises.filter { it.name.contains(search, true) || it.tags.any { tag -> tag.contains(search, true) } }
        TextButton(onClick = { creatingExercise = true }) { Text("Create a new exercise") }
        if (matches.isEmpty()) Text("No matching exercises. Create one above or try another search.")
        matches.forEach { exercise -> OutlinedButton(onClick = { items = items + exercise.planned() }) { Text("Add ${exercise.name}") } }
    }
    if (creatingExercise) ExerciseEditor(null, { creatingExercise = false }, { exercise ->
        saveExercise(exercise)
        items = items + exercise.planned()
        search = ""
    })
    items.find { it.id == editing }?.let { item ->
        WorkoutItemEditor(item, routine, { editing = null }, { updated -> items = items.map { if (it.id == updated.id) updated else it } })
    }
}
@Composable fun ItemSummary(item: WorkoutItem) {
    Text(if (item.completed) "Completed" else "Planned", style = MaterialTheme.typography.labelLarge)
    if (item.type == ExerciseType.Strength) {
        item.sets.forEachIndexed { i, set -> Text("Set ${i + 1}: ${set.reps} reps · ${set.load?.let { "${it.pretty()} kg" } ?: "unweighted"}") }
    } else item.cardio?.let { c ->
        Text("${c.minutes.pretty()} min" + (c.distance?.let { " · ${it.pretty()} km" } ?: "") + (c.pace?.let { " · ${it.pretty()} min/km" } ?: "") + (c.incline?.let { " · ${it.pretty()}% incline" } ?: ""))
    }
}
@Composable fun WorkoutsScreen(state: Backup, date: LocalDate, repo: Repository, notify: (suspend () -> Unit) -> Unit, openLibrary: () -> Unit) {
    var deletion by remember { mutableStateOf<DeleteRequest?>(null) }
    var exerciseEditor by remember { mutableStateOf(false) }
    var routineEditor by remember { mutableStateOf(false) }
    var routine by remember { mutableStateOf<Routine?>(null) }
    var sessionEditor by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<Session?>(null) }
    var repeatPicker by remember { mutableStateOf(false) }
    PageHeader("Workouts", "Log a session or start with a familiar routine.")
    OutlinedButton(onClick = openLibrary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Exercise library") }
    TextButton(onClick = { exerciseEditor = true }) { Text("Create exercise") }
    Section("Daily sessions") {
        ActionRow {
            Button(onClick = { session = null; sessionEditor = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("New session") }
            TextButton(onClick = { repeatPicker = true }) { Text("Repeat a previous session") }
        }
        val sessions = state.sessions.filter { it.date == date.toString() }
        if (sessions.isEmpty()) Text("No sessions yet. Start a routine or create a session.")
        sessions.forEach { s ->
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            Text(if (s.completed) "Session complete" else "${s.items.count { it.completed }} of ${s.items.size} exercises completed")
            s.items.forEach { item ->
                Text(item.name); ItemSummary(item)
                TextButton(onClick = { notify { repo.dao.session(s.copy(items = s.items.map { if (it.id == item.id) it.copy(completed = !it.completed) else it })) } }) { Text(if (item.completed) "Mark ${item.name} planned" else "Complete ${item.name}") }
            }
            ActionRow {
                TextButton(onClick = { session = s; sessionEditor = true }) { Text("Edit session") }
                TextButton(onClick = { notify { repo.dao.session(s.repeated(date)) } }) { Text("Repeat session") }
                TextButton(onClick = {
                    deletion = DeleteRequest(s.name, "Delete this workout session and its logged exercises? Routines and your exercise library will be kept.") { repo.dao.deleteSession(s.id) }
                }) { Text("Delete session") }
            }
        }
    }
    Section("Routines") {
        Button(onClick = { routine = null; routineEditor = true }) { Text("Create routine") }
        if (state.routines.isEmpty()) Text("Save exercises and defaults as a reusable routine.")
        state.routines.forEach { r ->
            Text("${r.name} · ${r.items.size} exercises")
            ActionRow {
                Button(onClick = { notify { repo.startRoutine(r, date) } }) { Text("Start ${r.name}") }
                TextButton(onClick = { routine = r; routineEditor = true }) { Text("Edit routine") }
                TextButton(onClick = {
                    deletion = DeleteRequest(r.name, "Delete this routine? Previously logged workouts and your exercise library will be kept.") { repo.dao.deleteRoutine(r.id) }
                }) { Text("Delete routine") }
            }
        }
    }
    if (repeatPicker) {
        val previous = state.sessions.filter { it.date != date.toString() }.sortedByDescending { it.date }
        AlertDialog(
            onDismissRequest = { repeatPicker = false },
            title = { Text("Repeat a previous session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Repeated sessions keep values but reset all completion marks.")
                    if (previous.isEmpty()) Text("No previous sessions yet.")
                    LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(previous, key = { it.id }) { s ->
                            OutlinedButton(onClick = {
                                notify { repo.dao.session(s.repeated(date)) }
                                repeatPicker = false
                            }, modifier = Modifier.fillMaxWidth()) { Text("Repeat ${s.name} · ${s.date}") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { repeatPicker = false }) { Text("Close") } }
        )
    }
    deletion?.let { DeleteConfirmation(it) { deletion = null } }
    if (exerciseEditor) ExerciseEditor(null, { exerciseEditor = false }, { repo.dao.exercise(it) })
    if (routineEditor) WorkoutEditor("Routine", routine?.name ?: "", routine?.items ?: emptyList(), state.exercises, true, { routineEditor = false }, { name, items ->
        repo.dao.routine(Routine(routine?.id ?: newId(), name, items.map { it.copy(completed = false) }))
    }, saveExercise = { repo.dao.exercise(it) })
    if (sessionEditor) WorkoutEditor("Workout session", session?.name ?: "Workout", session?.items ?: emptyList(), state.exercises, false, { sessionEditor = false }, { name, items ->
        repo.dao.session(Session(session?.id ?: newId(), session?.date ?: date.toString(), name, items))
    }, saveExercise = { repo.dao.exercise(it) })
}
