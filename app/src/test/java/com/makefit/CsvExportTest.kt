package com.makefit

import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter
import java.time.LocalDate

class CsvExportTest {
    private val end = LocalDate.of(2026, 3, 31)
    private fun Backup.csv(data: CsvData, range: CsvRange = CsvRange.TwoWeeks): String =
        StringWriter().also { writeCsv(CsvExportRequest(data, range, end), it) }.toString()

    @Test fun rangesIncludeExactlyFourteenOrThirtyDaysAndSixCalendarMonths() {
        assertEquals(end.minusDays(13), CsvRange.TwoWeeks.startDate(end))
        assertEquals(end.minusDays(29), CsvRange.ThirtyDays.startDate(end))
        assertEquals(LocalDate.of(2025, 10, 1), CsvRange.SixMonths.startDate(end))
        assertEquals(LocalDate.of(2023, 8, 30), CsvRange.SixMonths.startDate(LocalDate.of(2024, 2, 29)))
        for (range in CsvRange.entries) {
            val request = CsvExportRequest(CsvData.Weight, range, end)
            assertTrue(request.includes(request.start.toString()))
            assertTrue(request.includes(end.toString()))
            assertFalse(request.includes(request.start.minusDays(1).toString()))
            assertFalse(request.includes(end.plusDays(1).toString()))
        }
    }

    @Test fun weightsAreFilteredSortedAndEscaped() {
        val csv = Backup(weights = listOf(
            Weight(end.toString(), 80.5, "Note, with \"quotes\"\nand newline"),
            Weight(end.minusDays(13).toString(), 81.0, "=SUM(A1)"),
            Weight(end.minusDays(14).toString(), 82.0),
            Weight(end.plusDays(1).toString(), 79.0)
        )).csv(CsvData.Weight)
        assertTrue(csv.startsWith("\"date\",\"weight_kg\",\"note\"\r\n"))
        assertTrue(csv.contains("\"81\",\"'=SUM(A1)\""))
        assertTrue(csv.contains("\"Note, with \"\"quotes\"\"\nand newline\""))
        assertFalse(csv.contains(end.minusDays(14).toString()))
        assertFalse(csv.contains(end.plusDays(1).toString()))
        assertTrue(csv.indexOf(end.minusDays(13).toString()) < csv.indexOf(end.toString()))
    }

    @Test fun mealsUseLoggedNutritionRatherThanCurrentFood() {
        val entry = Food(name = "Oats", nutrition = Nutrition(100.0, 5.0, 20.0, 2.0)).log(end, "Breakfast", 50.0, "g")
        val csv = Backup(entries = listOf(entry, entry.copy(id = "old", date = end.minusDays(14).toString())),
            foods = listOf(Food(name = "Changed", nutrition = Nutrition(999.0)))).csv(CsvData.Meals)
        assertTrue(csv.contains("\"Oats\",\"50\",\"g\",\"50\",\"2.5\",\"10\",\"1\""))
        assertFalse(csv.contains("999"))
        assertEquals(2, csv.split("\r\n").filter { it.isNotEmpty() }.size)
    }

    @Test fun mealsCsvRoundsNutritionToOneDecimalPlace() {
        val entry = Food(name = "Yogurt", nutrition = Nutrition(123.45, 10.66, 20.04, 4.95)).log(end, "Lunch", 100.0, "g")
        val csv = Backup(entries = listOf(entry)).csv(CsvData.Meals)
        assertTrue(csv.contains("\"Yogurt\",\"100\",\"g\",\"123.5\",\"10.7\",\"20\",\"5\""))
    }

    @Test fun workoutsIncludeEachSetCardioAndCompletionStatus() {
        val strength = WorkoutItem(exerciseId = "s", name = "Squat", description = "", type = ExerciseType.Strength,
            sets = listOf(StrengthSet(8, 40.0), StrengthSet(6)), completed = true)
        val cardio = WorkoutItem(exerciseId = "c", name = "Run", description = "", type = ExerciseType.Cardio,
            cardio = Cardio(30.0, 5.0, incline = 1.0))
        val session = Session(date = end.toString(), name = "Training", items = listOf(strength, cardio))
        val csv = Backup(sessions = listOf(session, session.copy(id = "future", date = end.plusDays(1).toString()))).csv(CsvData.Workouts)
        assertTrue(csv.contains("\"Squat\",\"Strength\",\"true\",\"1\",\"8\",\"40\""))
        assertTrue(csv.contains("\"Squat\",\"Strength\",\"true\",\"2\",\"6\",\"\""))
        assertTrue(csv.contains("\"Run\",\"Cardio\",\"false\",\"\",\"\",\"\",\"30\",\"5\",\"6\",\"1\""))
        assertEquals(4, csv.split("\r\n").filter { it.isNotEmpty() }.size)
    }

    @Test fun emptyExportsStillHaveHeaders() {
        CsvData.entries.forEach { assertEquals(1, Backup().csv(it).split("\r\n").filter { line -> line.isNotEmpty() }.size) }
    }

    @Test fun cellsNeutralizeFormulasButPreserveNumericValues() {
        assertEquals("\"'  +formula\",\"'@formula\",\"-2\",\"\"\r\n", csvRow(listOf("  +formula", "@formula", -2.0, null)))
    }
}
