@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.makefit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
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
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters

@Composable fun CalorieSummary(value: Double, target: Double?, onClick: (() -> Unit)? = null) {
    Section("Calories", modifier = if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "View nutrition by meal time", onClick = onClick) else Modifier) {
        if (onClick != null) Text("View by meal time →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                target?.let { "${value.pretty()} / ${it.pretty()} cal" } ?: "${value.pretty()} cal",
                style = MaterialTheme.typography.headlineMedium
            )
            if (target == null) Text("No calorie target", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (target != null) {
                val difference = value - target
                Text(
                    when {
                        difference > 0 -> "${difference.pretty()} cal over"
                        difference < 0 -> "${(-difference).pretty()} cal under"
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

@Composable fun MacroSummary(total: Nutrition, onClick: (() -> Unit)? = null) {
    val labels = listOf("Carbs", "Fat", "Protein")
    val grams = listOf(total.carbs, total.fat, total.protein)
    val shares = total.macroShares()
    val percentages = shares.map { (it * 100).roundToInt() }
    val colors = listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)
    Section("Macros", modifier = if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "View nutrition by meal time", onClick = onClick) else Modifier) {
        if (onClick != null) Text("View by meal time →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("Share of macro calories", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            labels.forEachIndexed { index, label ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(colors[index]))
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                    Text("${percentages[index]}%", style = MaterialTheme.typography.titleLarge)
                    Text("${"%.2f".format(grams[index])} g", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = labels.indices.joinToString { "${labels[it]} ${percentages[it]}%" } }) {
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
    val summary = if (available.isEmpty()) "No recorded data." else "${available.size} recorded points. Range ${available.min().roundToInt()}–${available.max().roundToInt()} $unit. Latest ${available.last().roundToInt()} $unit."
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
        if (showData) values.forEach { (date, value) -> Text("$date: ${value?.let { "${it.roundToInt()} $unit" } ?: "Not recorded"}") }
    }
}
@Composable fun DayScreen(state: Backup, date: LocalDate, onMeals: () -> Unit, onWorkouts: () -> Unit, onWeight: () -> Unit, onNutrition: () -> Unit = {}) {
    val entries = state.entries.filter { it.date == date.toString() }
    val total = entries.totals()
    val profile = state.profile
    val weightUnit = profile.weightUnit
    fun displayWeight(kg: Double) = "${weightUnit.fromKg(kg).roundToInt()} ${weightUnit.symbol}"
    PageHeader(if (profile.name.isBlank()) "Your day, at a glance" else "${profile.name}’s day", "Your daily food, movement and weight.")
    Section("Quick log") {
        Text("${entries.size} food entries logged for this day", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onMeals, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)) { Text("Add food") }
            OutlinedButton(onClick = onWorkouts, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) { Text("Log a workout") }
        }
    }
    CalorieSummary(total.calories, profile.calories, onClick = onNutrition)
    MacroSummary(total, onClick = onNutrition)
    DailyStepsCard(state.steps, date)
    Section("Movement") {
        val sessions = state.sessions.filter { it.date == date.toString() }
        Text("${sessions.flatMap { it.items }.count { it.completed }} exercises completed today")
        Text("${sessions.count { it.completed }} of ${sessions.size} sessions completed today")
        Text("${weeklyCount(state.sessions, date)} completed sessions this week" + (profile.weeklySessions?.let { " / $it target" } ?: " · no target"))
        Text("Weeks start on Monday.")
    }
    Section("Body weight") {
        val current = state.weights.filter { it.date <= date.toString() }.maxByOrNull { it.date }
        Text("Current: ${current?.let { displayWeight(it.kg) } ?: "Not recorded"}")
        Text("Target: ${profile.weightTarget?.let { displayWeight(it) } ?: "Not set"}")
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
    fun displayWeight(kg: Double) = "${weightUnit.fromKg(kg).roundToInt()} ${weightUnit.symbol}"
    PageHeader("Your trends", "See your progress, one day at a time.")
    HistoryRangePicker(date, days, { days = it })
    val dates = historyDates(date, days)
    val totals = dates.map { d -> d.toString() to state.entries.filter { it.date == d.toString() }.totals() }
    HistoryChart("Daily steps", stepHistory(state.steps, date, days), "steps", bars = true)
    Text("Phone steps recorded while tracking was enabled. Missing days are not recorded, not zero.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    HistoryChart("Calories", totals.map { it.first to it.second.calories }, "cal", bars = true)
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
        NumberField("Weight (${unit.symbol})", value, { value = it }); Field("Note (optional)", note, { note = it }, singleLine = false, capitalizeFirst = true)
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
        Field("Display name", name, { name = it }, capitalizeFirst = true); Text("All targets are optional. Enter your own values; no nutrition advice is calculated.")
        Choices("Weight unit", WeightUnit.entries.map { "${it.label} (${it.symbol})" }, "${unit.label} (${unit.symbol})", { label ->
            val next = WeightUnit.entries.first { "${it.label} (${it.symbol})" == label }
            weight.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.let { weight = next.fromKg(unit.toKg(it)).wholeTarget() }
            unit = next
        })
        NumberField("Target weight (${unit.symbol})", weight, { weight = it }); NumberField("Daily calories (cal)", calories, { calories = it })
        NumberField("Daily protein (g)", protein, { protein = it }); NumberField("Daily carbs (g)", carbs, { carbs = it }); NumberField("Daily fat (g)", fat, { fat = it })
        NumberField("Workout sessions per week", sessions, { sessions = it }, integer = true)
    }
}
@Composable fun ProfileScreen(state: Backup, date: LocalDate, repo: Repository, onWeight: () -> Unit, export: () -> Unit, restore: () -> Unit, notify: (suspend () -> Unit) -> Unit, onDateSelect: (LocalDate) -> Unit, exportCsv: (CsvExportRequest) -> Unit = {}) {
    var edit by remember { mutableStateOf(false) }
    PageHeader("Your profile", "Your preferences, goals and personal data.")
    Section("Personal goals") {
        if (state.profile.name.isNotBlank()) Text(state.profile.name, style = MaterialTheme.typography.titleLarge)
        Text("Your goals, set by you. No account required.")
        Button(onClick = { edit = true }) { Text("Edit profile and targets") }
        state.profile.weightTarget?.let { Text("Target weight: ${state.profile.weightUnit.fromKg(it).wholeTarget()} ${state.profile.weightUnit.symbol}") }
        Text("${weeklyCount(state.sessions, date)} completed sessions in the selected week" + (state.profile.weeklySessions?.let { " / $it target" } ?: ""))
    }
    NotificationSettingsSection()
    Section("Weight records") {
        DateField("Record date", date, onDateSelect)
        Button(onClick = onWeight) { Text("Record or edit weight for $date") }
        state.weights.sortedByDescending { it.date }.forEach { w ->
            Text("${w.date} · ${state.profile.weightUnit.fromKg(w.kg).roundToInt()} ${state.profile.weightUnit.symbol}" + if (w.note.isBlank()) "" else " · ${w.note}")
            if (w.date == date.toString()) TextButton(onClick = { notify { repo.dao.deleteWeight(w.date) } }) { Text("Delete weight for ${w.date}") }
        }
        Text("Choose a date above to edit or delete its record.")
    }
    CsvExportSection(onExport = exportCsv)
    Section("Your data stays with you") {
        Text("Stored only on this device. No analytics, network access, or automatic cloud backup. Uninstalling removes your data.")
        Button(onClick = export) { Text("Export backup") }
        OutlinedButton(onClick = restore) { Text("Restore backup") }
        Text("Keep exports somewhere safe. Restore replaces all current data after validation and confirmation. Backups are plain JSON and contain your personal data; choose a trusted destination.")
    }
    if (edit) ProfileEditor(state.profile, { edit = false }, { repo.dao.profile(it) })
}
