package com.makefit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class StepsTest {
    @Test fun firstReadingDoesNotImportEarlierSteps() {
        assertEquals(0L, stepDelta(null, 8500, 4))
    }
    @Test fun cumulativeReadingsOnlyAddNewSteps() {
        val checkpoint = StepCheckpoint(counter = 8500, boot = 4)
        assertEquals(125L, stepDelta(checkpoint, 8625, 4))
        assertEquals(0L, stepDelta(checkpoint, 8500, 4))
    }
    @Test fun rebootAndSensorResetNeedNewBaseline() {
        val checkpoint = StepCheckpoint(counter = 8500, boot = 4)
        assertEquals(0L, stepDelta(checkpoint, 30, 5))
        assertEquals(0L, stepDelta(checkpoint, 9000, 5))
        assertEquals(0L, stepDelta(checkpoint, 30, 4))
    }
    @Test fun graphDistinguishesZeroFromMissingDays() {
        val end = LocalDate.parse("2026-01-03")
        assertEquals(listOf("2026-01-01" to null, "2026-01-02" to 0.0, "2026-01-03" to 1234.0),
            stepHistory(listOf(DailySteps("2026-01-02"), DailySteps("2026-01-03", 1234)), end, 3))
    }
    @Test fun stepsRoundTripInBackup() {
        val backup = Backup(steps = listOf(DailySteps("2026-01-03", 1234)))
        backup.validate()
        val text = backupJson.encodeToString(Backup.serializer(), backup)
        assertEquals(backup, decodeBackup(text))
    }
    @Test fun oldBackupsDefaultToNoSteps() {
        val text = backupJson.encodeToString(Backup.serializer(), Backup())
        val root = backupJson.parseToJsonElement(text) as kotlinx.serialization.json.JsonObject
        assertTrue(decodeBackup(kotlinx.serialization.json.JsonObject(root.filterKeys { it != "steps" }).toString()).steps.isEmpty())
    }
    @Test fun invalidStepBackupsAreRejected() {
        listOf(
            listOf(DailySteps("bad", 1)),
            listOf(DailySteps("2026-01-03", -1)),
            listOf(DailySteps("2026-01-03", 1), DailySteps("2026-01-03", 2)),
            listOf(DailySteps("2026-01-03", 100, mapOf(-1 to 10))),
            listOf(DailySteps("2026-01-03", 100, mapOf(24 to 10))),
            listOf(DailySteps("2026-01-03", 100, mapOf(8 to -1))),
            listOf(DailySteps("2026-01-03", 100, mapOf(8 to 60, 9 to 50)))
        ).forEach {
            assertThrows(Exception::class.java) { Backup(steps = it).validate() }
        }
    }
    @Test fun hourlyStepsRoundTripAndLegacyDailyStepsDefaultEmpty() {
        val backup = Backup(steps = listOf(DailySteps("2026-01-03", 1234, mapOf(8 to 500, 17 to 734))))
        backup.validate()
        val encoded = backupJson.encodeToString(Backup.serializer(), backup)
        assertEquals(backup, decodeBackup(encoded))

        val legacy = encoded.replace(""","hourly":{"8":500,"17":734}""", "")
        val decoded = decodeBackup(legacy)
        assertEquals(listOf(DailySteps("2026-01-03", 1234, emptyMap())), decoded.steps)
    }
    @Test fun hourlySeriesCoversAllTwentyFourHoursForSelectedDate() {
        val date = LocalDate.parse("2026-01-03")
        val steps = listOf(
            DailySteps("2026-01-02", 900, mapOf(10 to 900)),
            DailySteps("2026-01-03", 650, mapOf(8 to 200, 18 to 450))
        )
        val series = hourlyStepSeries(steps, date)
        assertEquals(24, series.size)
        assertEquals((0..23).toList(), series.map { it.hour })
        assertEquals(200L, series[8].steps)
        assertEquals(450L, series[18].steps)
        assertEquals(0L, series[10].steps)
        assertEquals(650L, series.sumOf { it.steps })

        val emptySeries = hourlyStepSeries(steps, LocalDate.parse("2026-01-04"))
        assertEquals(24, emptySeries.size)
        assertTrue(emptySeries.all { it.steps == 0L })
    }
    @Test fun hourFormattingAndNiceCeilingProduceCleanLabels() {
        assertEquals("12 AM", hourLabel(0))
        assertEquals("6 AM", hourLabel(6))
        assertEquals("12 PM", hourLabel(12))
        assertEquals("6 PM", hourLabel(18))
        assertEquals("11 PM", hourLabel(23))
        assertEquals("8 AM – 9 AM", hourRangeLabel(8))
        assertEquals("11 PM – 12 AM", hourRangeLabel(23))

        assertEquals(100L, niceStepCeiling(0))
        assertEquals(10L, niceStepCeiling(7))
        assertEquals(120L, niceStepCeiling(120))
        assertEquals(400L, niceStepCeiling(340))
        assertEquals(1600L, niceStepCeiling(1240))
        assertEquals(5000L, niceStepCeiling(4500))
        listOf(0L, 1L, 7L, 45L, 125L, 340L, 1240L, 4500L, 12345L).forEach { value ->
            val ceiling = niceStepCeiling(value)
            assertTrue(ceiling >= value)
            assertEquals(0L, ceiling % 2L)
        }
    }
    @Test fun monotoneCubicSegmentsStayWithinAdjacentPointBounds() {
        val xs = List(6) { it * 10f }
        // Pixel-like Y values: 100f is baseline (0 steps), 20f is peak
        val ys = listOf(100f, 100f, 20f, 100f, 60f, 100f)
        val segments = monotoneCubicSegments(xs, ys)
        assertEquals(5, segments.size)
        segments.forEachIndexed { i, seg ->
            val lo = minOf(ys[i], ys[i + 1]) - 0.001f
            val hi = maxOf(ys[i], ys[i + 1]) + 0.001f
            assertTrue("c1y=${seg.c1y} outside [$lo, $hi]", seg.c1y in lo..hi)
            assertTrue("c2y=${seg.c2y} outside [$lo, $hi]", seg.c2y in lo..hi)
            assertEquals(xs[i + 1], seg.x2, 0.001f)
            assertEquals(ys[i + 1], seg.y2, 0.001f)
        }
    }
    @Test fun stepTargetRoundTripsAndOldBackupsDefaultToNull() {
        val backup = Backup(profile = Profile(name = "Sam", stepTarget = 10000))
        backup.validate()
        val encoded = backupJson.encodeToString(Backup.serializer(), backup)
        assertEquals(backup, decodeBackup(encoded))

        val legacy = encoded.replace(""","stepTarget":10000""", "")
        assertNull(decodeBackup(legacy).profile.stepTarget)
    }
    @Test fun invalidStepTargetIsRejected() {
        listOf(0, -1, -5000).forEach { target ->
            assertThrows(IllegalArgumentException::class.java) {
                Profile(stepTarget = target).validate()
            }
        }
        Profile(stepTarget = null).validate()
        Profile(stepTarget = 1).validate()
    }
}
