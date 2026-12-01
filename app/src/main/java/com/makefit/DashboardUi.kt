@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.makefit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters

@Composable fun CalorieSummary(value: Double, target: Double?, onClick: (() -> Unit)? = null) {
    val accent = MaterialTheme.colorScheme.tertiary
    Section(
        "Calories",
        modifier = if (onClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClickLabel = "View nutrition by meal time", onClick = onClick) else Modifier,
        icon = Icons.Outlined.LocalFireDepartment,
        iconTint = accent,
        headerAction = if (onClick != null) ({ CardHeaderLink("View by meal time →", color = accent) }) else null
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                target?.let { "${value.pretty()} / ${it.pretty()} cal" } ?: "${value.pretty()} cal",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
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
                    color = when {
                        difference > 0 -> MaterialTheme.colorScheme.error
                        difference == 0.0 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        LinearProgressIndicator(
            progress = { if (target != null && target > 0) (value / target).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(10.dp),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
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
    Section(
        "Macros",
        modifier = if (onClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClickLabel = "View nutrition by meal time", onClick = onClick) else Modifier,
        icon = Icons.Outlined.PieChart,
        iconTint = MaterialTheme.colorScheme.secondary,
        headerAction = if (onClick != null) ({ CardHeaderLink("View by meal time →", color = MaterialTheme.colorScheme.secondary) }) else null
    ) {
        Text("Share of macro calories", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            labels.forEachIndexed { index, label ->
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = subtleBorder()
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(colors[index]))
                            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text("${percentages[index]}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors[index])
                        Text("${"%.2f".format(grams[index])} g", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = labels.indices.joinToString { "${labels[it]} ${percentages[it]}%" } }) {
            shares.forEachIndexed { index, share ->
                if (share > 0) Box(Modifier.weight(share.toFloat()).fillMaxHeight().background(colors[index]))
            }
        }
        if (grams.all { it == 0.0 }) Text("Log food to see your macro split.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun HistoryChart(title: String, values: List<Pair<String, Double?>>, unit: String, bars: Boolean = false, accentColor: Color = MaterialTheme.colorScheme.primary) {
    var showData by rememberSaveable { mutableStateOf(false) }
    val available = values.mapNotNull { it.second }
    val color = accentColor
    val grid = MaterialTheme.colorScheme.outlineVariant
    val summary = if (available.isEmpty()) "No recorded data." else "${available.size} recorded points. Range ${available.min().roundToInt()}–${available.max().roundToInt()} $unit. Latest ${available.last().roundToInt()} $unit."
    Section(title) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    previous?.let { drawLine(color, it, current, 2.5.dp.toPx()) }
                    drawCircle(color, 3.5.dp.toPx(), current); previous = current
                }
            }
        }
        if (values.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(values.first().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (values.size > 1) Text(values.last().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = { showData = !showData }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            Text(if (showData) "Hide daily data" else "Show accessible data list")
        }
        if (showData) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = subtleBorder()
            ) {
                Column(Modifier.fillMaxWidth()) {
                    values.forEachIndexed { index, (date, value) ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Text(
                            "$date: ${value?.let { "${it.roundToInt()} $unit" } ?: "Not recorded"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (value != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
@Composable fun DayScreen(state: Backup, date: LocalDate, onMeals: () -> Unit, onWorkouts: () -> Unit, onWeight: () -> Unit, onNutrition: () -> Unit = {}, onSteps: () -> Unit = {}) {
    val entries = state.entries.filter { it.date == date.toString() }
    val total = entries.totals()
    val profile = state.profile
    val weightUnit = profile.weightUnit
    fun displayWeight(kg: Double) = "${weightUnit.fromKg(kg).roundToInt()} ${weightUnit.symbol}"
    PageHeader(if (profile.name.isBlank()) "Your day, at a glance" else "${profile.name}’s day", "Your daily food, movement and weight.")
    Section("Quick log", icon = Icons.Outlined.Bolt, iconTint = MaterialTheme.colorScheme.tertiary) {
        Text("${entries.size} food entries logged for this day", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onMeals, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)) { Text("Add food") }
            OutlinedButton(onClick = onWorkouts, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) { Text("Log a workout") }
        }
    }
    CalorieSummary(total.calories, profile.calories, onClick = onNutrition)
    MacroSummary(total, onClick = onNutrition)
    DailyStepsCard(state.steps, date, target = profile.stepTarget, onClick = onSteps)
    Section("Exercises", icon = Icons.Outlined.FitnessCenter, iconTint = MaterialTheme.colorScheme.secondary) {
        val sessions = state.sessions.filter { it.date == date.toString() }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = subtleBorder()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${sessions.flatMap { it.items }.count { it.completed }} exercises completed today", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("${sessions.count { it.completed }} of ${sessions.size} sessions completed today", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text("${weeklyCount(state.sessions, date)} completed sessions this week" + (profile.weeklySessions?.let { " / $it target" } ?: " · no target"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Text("Weeks start on Monday.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Section("Body weight", icon = Icons.Outlined.MonitorWeight, iconTint = MaterialTheme.colorScheme.primary) {
        val current = state.weights.filter { it.date <= date.toString() }.maxByOrNull { it.date }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = subtleBorder()
            ) {
                Text(
                    "Current: ${current?.let { displayWeight(it.kg) } ?: "Not recorded"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = subtleBorder()
            ) {
                Text(
                    "Target: ${profile.weightTarget?.let { displayWeight(it) } ?: "Not set"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        Button(onClick = onWeight, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Record weight") }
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
    HistoryChart("Daily steps", stepHistory(state.steps, date, days), "steps", bars = true, accentColor = MaterialTheme.colorScheme.primary)
    Text("Phone steps recorded while tracking was enabled. Missing days are not recorded, not zero.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    HistoryChart("Calories", totals.map { it.first to it.second.calories }, "cal", bars = true, accentColor = MaterialTheme.colorScheme.tertiary)
    HistoryChart("Protein", totals.map { it.first to it.second.protein }, "g", bars = true, accentColor = MaterialTheme.colorScheme.primary)
    HistoryChart("Carbs", totals.map { it.first to it.second.carbs }, "g", bars = true, accentColor = MaterialTheme.colorScheme.secondary)
    HistoryChart("Fat", totals.map { it.first to it.second.fat }, "g", bars = true, accentColor = MaterialTheme.colorScheme.tertiary)
    val weights = weightHistory(state.weights, date, days)
    val recorded = weights.mapNotNull { it.second }
    Section("Weight change") {
        Text(
            if (recorded.size >= 2) "${displayWeight(recorded.last() - recorded.first())} between first and last recorded weights in this range." else "Record at least two weights in this range to see a change.",
            style = MaterialTheme.typography.bodyLarge
        )
        Text("Missing weight entries remain gaps, never zero.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HistoryChart("Weight trend", weights.map { it.first.toString() to it.second?.let(weightUnit::fromKg) }, weightUnit.symbol, accentColor = MaterialTheme.colorScheme.secondary)
    val weeks = dates.map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.distinct()
    HistoryChart("Weekly workout frequency", weeks.map { week ->
        "Week of $week" to state.sessions.count { it.completed && LocalDate.parse(it.date) in dates && LocalDate.parse(it.date).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) == week }.toDouble()
    }, "sessions", accentColor = MaterialTheme.colorScheme.secondary)
    Text("Weekly history counts completed sessions within the selected range; edge weeks may be partial.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    var stepTarget by rememberSaveable { mutableStateOf(profile.stepTarget?.toString() ?: "") }
    Editor("Profile and manual targets", dismiss, {
        val weekly = if (sessions.isBlank()) null else sessions.trim().toIntOrNull()?.also { require(it >= 0) { "Weekly sessions must be a nonnegative integer." } } ?: error("Weekly sessions must be an integer.")
        val dailyStepsTarget = if (stepTarget.isBlank()) null else stepTarget.trim().toIntOrNull()?.also { require(it > 0) { "Daily target steps must be a positive integer." } } ?: error("Daily target steps must be a whole number.")
        val p = Profile(name = name.trim(), weightTarget = optionalNumber(weight, "Weight target", true)?.let(unit::toKg), weightUnit = unit, calories = optionalNumber(calories, "Calories"), protein = optionalNumber(protein, "Protein"), carbs = optionalNumber(carbs, "Carbs"), fat = optionalNumber(fat, "Fat"), weeklySessions = weekly, stepTarget = dailyStepsTarget)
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
        NumberField("Daily target steps", stepTarget, { stepTarget = it }, integer = true)
    }
}
@Composable fun ProfileScreen(state: Backup, date: LocalDate, repo: Repository, onWeight: () -> Unit, export: () -> Unit, restore: () -> Unit, notify: (suspend () -> Unit) -> Unit, onDateSelect: (LocalDate) -> Unit, exportCsv: (CsvExportRequest) -> Unit = {}) {
    var edit by remember { mutableStateOf(false) }
    PageHeader("Your profile", "Your preferences, goals and personal data.")
    Section("Personal goals") {
        if (state.profile.name.isNotBlank()) Text(state.profile.name, style = MaterialTheme.typography.titleLarge)
        Text("Your goals, set by you. No account required.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = subtleBorder()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.profile.weightTarget?.let { Text("Target weight: ${state.profile.weightUnit.fromKg(it).wholeTarget()} ${state.profile.weightUnit.symbol}", style = MaterialTheme.typography.bodyMedium) }
                state.profile.stepTarget?.let { Text("Daily target steps: ${NumberFormat.getIntegerInstance().format(it)} steps", style = MaterialTheme.typography.bodyMedium) }
                Text("${weeklyCount(state.sessions, date)} completed sessions in the selected week" + (state.profile.weeklySessions?.let { " / $it target" } ?: ""), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button(onClick = { edit = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Edit profile and targets") }
    }
    StepTrackingSettingsSection()
    NotificationSettingsSection()
    Section("Weight records") {
        DateField("Record date", date, onDateSelect)
        Button(onClick = onWeight, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Record or edit weight for $date") }
        val sortedWeights = state.weights.sortedByDescending { it.date }
        if (sortedWeights.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = subtleBorder()
            ) {
                Column(Modifier.fillMaxWidth()) {
                    sortedWeights.forEachIndexed { index, w ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${w.date} · ${state.profile.weightUnit.fromKg(w.kg).roundToInt()} ${state.profile.weightUnit.symbol}" + if (w.note.isBlank()) "" else " · ${w.note}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (w.date == date.toString()) FontWeight.SemiBold else FontWeight.Normal
                            )
                            if (w.date == date.toString()) {
                                CardActionButton(
                                    "Delete weight for ${w.date}",
                                    onClick = { notify { repo.dao.deleteWeight(w.date) } },
                                    destructive = true
                                )
                            }
                        }
                    }
                }
            }
        }
        Text("Choose a date above to edit or delete its record.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    CsvExportSection(onExport = exportCsv)
    Section("Your data stays with you") {
        Text("Stored only on this device. No analytics, network access, or automatic cloud backup. Uninstalling removes your data.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = export, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Export backup") }
            OutlinedButton(onClick = restore, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Restore backup") }
        }
        Text("Keep exports somewhere safe. Restore replaces all current data after validation and confirmation. Backups are plain JSON and contain your personal data; choose a trusted destination.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (edit) ProfileEditor(state.profile, { edit = false }, { repo.dao.profile(it) })
}
