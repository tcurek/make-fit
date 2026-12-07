package com.makefit

import java.time.LocalDate

enum class CsvData(val label: String) { Weight("Weight"), Meals("Meals"), Workouts("Workouts") }
enum class CsvRange(val label: String) {
    TwoWeeks("2 weeks"), ThirtyDays("30 days"), SixMonths("6 months");

    fun startDate(end: LocalDate): LocalDate = when (this) {
        TwoWeeks -> end.minusDays(13)
        ThirtyDays -> end.minusDays(29)
        SixMonths -> end.minusMonths(6).plusDays(1)
    }
}

data class CsvExportRequest(val data: CsvData, val range: CsvRange, val end: LocalDate) {
    val start: LocalDate get() = range.startDate(end)
    val filename: String get() = "make-fit-${data.name.lowercase()}-$start-to-$end.csv"
    fun includes(date: String): Boolean = LocalDate.parse(date).let { !it.isBefore(start) && !it.isAfter(end) }
}

// Quote every cell, escape embedded quotes and neutralize spreadsheet formulas in text.
internal fun csvRow(values: List<Any?>): String = values.joinToString(",") { value ->
    val text = when (value) {
        null -> ""
        is Double -> value.pretty()
        else -> value.toString()
    }
    val safe = if (value is String && (text.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || text.firstOrNull() in listOf('\t', '\r', '\n'))) "'$text" else text
    "\"${safe.replace("\"", "\"\"")}\""
} + "\r\n"

fun Backup.writeCsv(request: CsvExportRequest, writer: java.io.Writer) {
    fun row(vararg cells: Any?) { writer.write(csvRow(cells.toList())) }
    when (request.data) {
        CsvData.Weight -> {
            row("date", "weight_kg", "note")
            weights.filter { request.includes(it.date) }.sortedBy { it.date }.forEach {
                row(it.date, it.kg, it.note)
            }
        }
        CsvData.Meals -> {
            row("date", "meal", "food_or_meal", "quantity", "unit", "calories_kcal", "protein_g", "carbs_g", "fat_g")
            entries.filter { request.includes(it.date) }.sortedBy { it.date }.forEach {
                row(
                    it.date, it.meal, it.foodName, it.quantity, it.unit,
                    it.nutrition.calories.prettyNutrition(), it.nutrition.protein.prettyNutrition(),
                    it.nutrition.carbs.prettyNutrition(), it.nutrition.fat.prettyNutrition()
                )
            }
        }
        CsvData.Workouts -> {
            row("date", "session", "session_completed", "exercise", "type", "exercise_completed", "set", "reps", "load_kg", "duration_minutes", "distance_km", "pace_minutes_per_km", "incline_percent")
            sessions.filter { request.includes(it.date) }.sortedBy { it.date }.forEach { session ->
                if (session.items.isEmpty()) row(session.date, session.name, session.completed, null, null, null, null, null, null, null, null, null, null)
                session.items.forEach { item ->
                    if (item.type == ExerciseType.Strength) {
                        item.sets.forEachIndexed { index, set ->
                            row(session.date, session.name, session.completed, item.name, item.type.name, item.completed, index + 1, set.reps, set.load, null, null, null, null)
                        }
                    } else {
                        row(session.date, session.name, session.completed, item.name, item.type.name, item.completed, null, null, null, item.cardio?.minutes, item.cardio?.distance, item.cardio?.pace, item.cardio?.incline)
                    }
                }
            }
        }
    }
}
