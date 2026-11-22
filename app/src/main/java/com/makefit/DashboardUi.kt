@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.makefit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters

@Composable fun CalorieSummary(value: Double, target: Double?) {
    Section("Calories") {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text("${value.pretty()} kcal", style = MaterialTheme.typography.headlineMedium)
                Text(target?.let { "/ ${it.pretty()} kcal target" } ?: "No calorie target", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (target != null) {
                val difference = value - target
                Text(
                    when {
                        difference > 0 -> "${difference.pretty()} kcal over"
                        difference < 0 -> "${(-difference).pretty()} kcal under"
                        else -> "On target"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LinearProgressIndicator(
            progress = { if (target != null && target > 0) (value / target).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(10.dp),
            drawStopIndicator = {}
        )
    }
}

@Composable fun MacroSummary(total: Nutrition) {
    val labels = listOf("Carbs", "Fat", "Protein")
    val grams = listOf(total.carbs, total.fat, total.protein)
    val shares = total.macroShares()
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
    Section("Macros") {
        Text("Share of macro calories", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            labels.forEachIndexed { index, label ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(colors[index]))
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                    Text("${(shares[index] * 100).pretty()}%", style = MaterialTheme.typography.titleLarge)
                    Text("${grams[index].pretty()} g", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = labels.indices.joinToString { "${labels[it]} ${(shares[it] * 100).pretty()}%" } }) {
            shares.forEachIndexed { index, share ->
                if (share > 0) Box(Modifier.weight(share.toFloat()).fillMaxHeight().background(colors[index]))
            }
        }
        if (grams.all { it == 0.0 }) Text("Log food to see your macro split.", style = MaterialTheme.typography.bodyMedium)
    }
}
@Composable fun HistoryChart(title: String, values: List<Pair<String, Double?>>, unit: String, bars: Boolean = false) {
    var showData by rememberSaveable { mutableStateOf(false) }
    val available = values.mapNotNull { it.second }
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val summary = if (available.isEmpty()) "No recorded data." else "${available.size} recorded points. Range ${available.min().pretty()}–${available.max().pretty()} $unit. Latest ${available.last().pretty()} $unit."
    Section(title) {
        Text(summary)
        Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = "$title ${if (bars) "bar" else "line"} chart. $summary Missing days are gaps. Expand daily data for all values." }) {
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 2f)
            if (bars) {
                val max = (available.maxOrNull() ?: 0.0).takeIf { it > 0 } ?: 1.0
                val slot = size.width / values.size.coerceAtLeast(1)
                val width = slot * 0.7f
                values.forEachIndexed { index, (_, value) ->
                    if (value != null && value > 0) {
                        val height = (value / max).toFloat() * (size.height - 8.dp.toPx())
                        drawRect(color, Offset(index * slot + (slot - width) / 2, size.height - height), Size(width, height))
                    }
                }
                return@Canvas
            }
            val min = available.minOrNull() ?: 0.0
            val max = available.maxOrNull() ?: 1.0
            val span = (max - min).takeIf { it > 0 } ?: 1.0
            var previous: Offset? = null
            values.forEachIndexed { i, point ->
                if (point.second == null) previous = null
                else {
                    val y = (size.height - 12.dp.toPx()) * (1 - (point.second!! - min) / span).toFloat() + 4.dp.toPx()
                    val current = Offset(if (values.size <= 1) size.width / 2 else i * size.width / (values.size - 1), y)
                    previous?.let { drawLine(color, it, current, 2.dp.toPx()) }
                    drawCircle(color, 3.dp.toPx(), current); previous = current
                }
            }
        }
        if (values.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(values.first().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (values.size > 1) Text(values.last().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { showData = !showData }) { Text(if (showData) "Hide daily data" else "Show accessible data list") }
        if (showData) values.forEach { (date, value) -> Text("$date: ${value?.let { "${it.pretty()} $unit" } ?: "Not recorded"}") }
    }
}
@Composable fun DayScreen(state: Backup, date: LocalDate, onMeals: () -> Unit, onWorkouts: () -> Unit, onWeight: () -> Unit) {
    val entries = state.entries.filter { it.date == date.toString() }
    val total = entries.totals()
    val profile = state.profile
    val weightUnit = profile.weightUnit
    fun displayWeight(kg: Double) = "${weightUnit.fromKg(kg).pretty()} ${weightUnit.symbol}"
    Text(if (profile.name.isBlank()) "Your day, at a glance" else "${profile.name}’s day", style = MaterialTheme.typography.headlineSmall)
    CalorieSummary(total.calories, profile.calories)
    MacroSummary(total)
    Section("Food") {
        Text("${entries.size} food entries logged for this day", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onMeals, modifier = Modifier.fillMaxWidth()) { Text("Add food") }
    }
    Section("Movement") {
        val sessions = state.sessions.filter { it.date == date.toString() }
        Text("${sessions.flatMap { it.items }.count { it.completed }} exercises completed today")
        sessions.flatMap { it.items }.filter { it.completed }.forEach { Text(it.name) }
        Text("${weeklyCount(state.sessions, date)} completed sessions this week" + (profile.weeklySessions?.let { " / $it target" } ?: " · no target"))
        Text("Weeks start on Monday.")
        Button(onClick = onWorkouts, modifier = Modifier.fillMaxWidth()) { Text("Log a workout") }
    }
    Section("Body weight") {
        val today = state.weights.find { it.date == date.toString() }
        Text(today?.let { "${displayWeight(it.kg)} on $date" } ?: "No weight recorded for $date")
        val latest = state.weights.maxByOrNull { it.date }
        latest?.let { Text("Latest recorded: ${displayWeight(it.kg)} · ${it.date}") }
        profile.weightTarget?.let { target ->
            Text("Target: ${displayWeight(target)}")
            val first = state.weights.minByOrNull { it.date }
            if (first != null && latest != null) {
                Text("${displayWeight(kotlin.math.abs(latest.kg - target))} from target")
                val span = kotlin.math.abs(first.kg - target)
                if (span > 0) LinearProgressIndicator(progress = { (1 - kotlin.math.abs(latest.kg - target) / span).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
        }
        Button(onClick = onWeight, modifier = Modifier.fillMaxWidth()) { Text("Record weight") }
    }
}

@Composable fun HistoryRangePicker(date: LocalDate, days: Int, onDaysChange: (Int) -> Unit) {
    Section("History") {
        Text("Ending ${date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(7, 30, 90).forEachIndexed { index, range ->
                SegmentedButton(
                    selected = days == range,
                    onClick = { onDaysChange(range) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                    icon = {}
                ) { Text("$range days", maxLines = 1) }
            }
        }
    }
}

@Composable fun DashboardScreen(state: Backup, date: LocalDate) {
    var days by rememberSaveable { mutableStateOf(7) }
    val weightUnit = state.profile.weightUnit
    fun displayWeight(kg: Double) = "${weightUnit.fromKg(kg).pretty()} ${weightUnit.symbol}"
    Text("Your trends", style = MaterialTheme.typography.headlineSmall)
    HistoryRangePicker(date, days, { days = it })
    val dates = historyDates(date, days)
    val totals = dates.map { d -> d.toString() to state.entries.filter { it.date == d.toString() }.totals() }
    HistoryChart("Calories", totals.map { it.first to it.second.calories }, "kcal", bars = true)
    HistoryChart("Protein", totals.map { it.first to it.second.protein }, "g", bars = true)
    HistoryChart("Carbs", totals.map { it.first to it.second.carbs }, "g", bars = true)
    HistoryChart("Fat", totals.map { it.first to it.second.fat }, "g", bars = true)
    val weights = weightHistory(state.weights, date, days)
    val recorded = weights.mapNotNull { it.second }
    Section("Weight change") {
        Text(if (recorded.size >= 2) "${displayWeight(recorded.last() - recorded.first())} between first and last recorded weights in this range." else "Record at least two weights in this range to see a change.")
        Text("Missing weight entries remain gaps, never zero.")
    }
    HistoryChart("Weight trend", weights.map { it.first.toString() to it.second?.let(weightUnit::fromKg) }, weightUnit.symbol)
    val weeks = dates.map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.distinct()
    HistoryChart("Weekly workout frequency", weeks.map { week ->
        "Week of $week" to state.sessions.count { it.completed && LocalDate.parse(it.date) in dates && LocalDate.parse(it.date).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) == week }.toDouble()
    }, "sessions")
    Text("Weekly history counts completed sessions within the selected range; edge weeks may be partial.")
}
@Composable fun WeightEditor(weight: Weight?, date: LocalDate, dismiss: () -> Unit, save: suspend (Weight, WeightUnit) -> Unit, preferredUnit: WeightUnit = WeightUnit.Kg) {
    var unit by rememberSaveable { mutableStateOf(preferredUnit) }
    var value by rememberSaveable { mutableStateOf(weight?.kg?.let { unit.fromKg(it).toString() } ?: "") }
    var note by rememberSaveable { mutableStateOf(weight?.note ?: "") }
    Editor("Weight · $date", dismiss, { save(Weight(date.toString(), unit.toKg(number(value, "Weight", true)), note), unit) }) {
        Choices("Weight unit", WeightUnit.entries.map { it.symbol }, unit.symbol, { symbol ->
            val next = WeightUnit.entries.first { it.symbol == symbol }
            value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.let { value = next.fromKg(unit.toKg(it)).toString() }
            unit = next
        })
        Field("Weight (${unit.symbol})", value, { value = it }); Field("Note (optional)", note, { note = it }, singleLine = false)
        Text("One record per date. Saving replaces the weight on this date.")
    }
}
@Composable fun ProfileEditor(profile: Profile, dismiss: () -> Unit, save: suspend (Profile) -> Unit) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var unit by rememberSaveable { mutableStateOf(profile.weightUnit) }
    var weight by rememberSaveable { mutableStateOf(profile.weightTarget?.let { unit.fromKg(it).wholeTarget() } ?: "") }
    var calories by rememberSaveable { mutableStateOf(profile.calories?.wholeTarget() ?: "") }
    var protein by rememberSaveable { mutableStateOf(profile.protein?.wholeTarget() ?: "") }
    var carbs by rememberSaveable { mutableStateOf(profile.carbs?.wholeTarget() ?: "") }
    var fat by rememberSaveable { mutableStateOf(profile.fat?.wholeTarget() ?: "") }
    var sessions by rememberSaveable { mutableStateOf(profile.weeklySessions?.toString() ?: "") }
    Editor("Profile and manual targets", dismiss, {
        val weekly = if (sessions.isBlank()) null else sessions.toIntOrNull()?.also { require(it >= 0) { "Weekly sessions must be a nonnegative integer." } } ?: error("Weekly sessions must be an integer.")
        val p = Profile(name = name.trim(), weightTarget = optionalNumber(weight, "Weight target", true)?.let(unit::toKg), weightUnit = unit, calories = optionalNumber(calories, "Calories"), protein = optionalNumber(protein, "Protein"), carbs = optionalNumber(carbs, "Carbs"), fat = optionalNumber(fat, "Fat"), weeklySessions = weekly)
        p.validate(); save(p)
    }) {
        Field("Display name", name, { name = it }); Text("All targets are optional. Enter your own values; no nutrition advice is calculated.")
        Choices("Weight unit", WeightUnit.entries.map { "${it.label} (${it.symbol})" }, "${unit.label} (${unit.symbol})", { label ->
            val next = WeightUnit.entries.first { "${it.label} (${it.symbol})" == label }
            weight.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.let { weight = next.fromKg(unit.toKg(it)).wholeTarget() }
            unit = next
        })
        Field("Target weight (${unit.symbol})", weight, { weight = it }); Field("Daily calories (kcal)", calories, { calories = it })
        Field("Daily protein (g)", protein, { protein = it }); Field("Daily carbs (g)", carbs, { carbs = it }); Field("Daily fat (g)", fat, { fat = it })
        Field("Workout sessions per week", sessions, { sessions = it })
    }
}
@Composable fun ProfileScreen(state: Backup, date: LocalDate, repo: Repository, onWeight: () -> Unit, export: () -> Unit, restore: () -> Unit, notify: (suspend () -> Unit) -> Unit) {
    var edit by remember { mutableStateOf(false) }
    Section("Profile") {
        Text(state.profile.name.ifBlank { "Your profile" }, style = MaterialTheme.typography.headlineSmall)
        Text("Your goals, set by you. No account required.")
        Button(onClick = { edit = true }) { Text("Edit profile and targets") }
        state.profile.weightTarget?.let { Text("Target weight: ${state.profile.weightUnit.fromKg(it).wholeTarget()} ${state.profile.weightUnit.symbol}") }
        Text("${weeklyCount(state.sessions, date)} completed sessions in the selected week" + (state.profile.weeklySessions?.let { " / $it target" } ?: ""))
    }
    Section("Weight records") {
        Button(onClick = onWeight) { Text("Record or edit weight for $date") }
        state.weights.sortedByDescending { it.date }.forEach { w ->
            Text("${w.date} · ${state.profile.weightUnit.fromKg(w.kg).pretty()} ${state.profile.weightUnit.symbol}" + if (w.note.isBlank()) "" else " · ${w.note}")
            if (w.date == date.toString()) TextButton(onClick = { notify { repo.dao.deleteWeight(w.date) } }) { Text("Delete weight for ${w.date}") }
        }
        Text("Choose a date above to edit or delete its record.")
    }
    Section("Your data stays with you") {
        Text("Stored only on this device. No analytics, network access, or automatic cloud backup. Uninstalling removes your data.")
        Button(onClick = export) { Text("Export backup") }
        OutlinedButton(onClick = restore) { Text("Restore backup") }
        Text("Keep exports somewhere safe. Restore replaces all current data after validation and confirmation. Backups are plain JSON and contain your personal data; choose a trusted destination.")
    }
    if (edit) ProfileEditor(state.profile, { edit = false }, { repo.dao.profile(it) })
}
