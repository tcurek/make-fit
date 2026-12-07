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
    @Test fun stepsToKmAndFormattingProduceExpectedValues() {
        assertEquals(0.0, stepsToKm(0L), 0.0001)
        assertEquals(0.0, stepsToKm(-50L), 0.0001)
        assertEquals(0.762, stepsToKm(1000L), 0.0001)
        assertEquals(7.62, stepsToKm(10000L), 0.0001)
        assertEquals("0.00 km", formatKm(stepsToKm(0L)))
        assertEquals("1.14 km", formatKm(stepsToKm(1500L)))
        assertEquals("7.62 km", formatKm(stepsToKm(10000L)))
        assertEquals("0 mins", formatMovingMinutes(0))
        assertEquals("1 min", formatMovingMinutes(1))
        assertEquals("42 mins", formatMovingMinutes(42))
    }
    @Test fun movingMinutesDeltaHandlesLiveBatchedAndResetReadings() {
        // Baseline / zero delta / null minute never add moving minutes.
        assertEquals(0, movingMinutesDelta(null, 0L, 1, 1000L))
        assertEquals(0, movingMinutesDelta(StepCheckpoint(counter = 100, boot = 1), 50L, 1, null))

        // First movement after baseline (lastActiveMinute == null) counts at least 1 min or estimated.
        val baseline = StepCheckpoint(counter = 100, boot = 1, lastActiveMinute = null)
        assertEquals(1, movingMinutesDelta(baseline, 15L, 1, 1000L))
        assertEquals(10, movingMinutesDelta(baseline, 1000L, 1, 1010L))

        // Same clock minute does not double-count.
        val active = StepCheckpoint(counter = 115, boot = 1, lastActiveMinute = 1000L)
        assertEquals(0, movingMinutesDelta(active, 20L, 1, 1000L))
        assertEquals(0, movingMinutesDelta(active, 20L, 1, 999L))

        // Next minute counts 1 min, even for fast sprints (never exceeds elapsed wall-clock minutes).
        assertEquals(1, movingMinutesDelta(active, 15L, 1, 1001L))
        assertEquals(1, movingMinutesDelta(active, 250L, 1, 1001L))

        // Batched walk after screen off estimates from cadence without exceeding elapsed time.
        assertEquals(15, movingMinutesDelta(active, 1500L, 1, 1025L))
        // Sitting idle for 60 mins then walking 20 steps counts only 1 moving min.
        assertEquals(1, movingMinutesDelta(active, 20L, 1, 1060L))
        // Capped at 60 mins per reading.
        assertEquals(60, movingMinutesDelta(active, 12000L, 1, 1200L))
    }
    @Test fun dailyMovingMinutesSumsHourlyBuckets() {
        val daily = DailySteps("2026-01-03", 1500, mapOf(8 to 500, 17 to 1000), mapOf(8 to 6, 17 to 12))
        assertEquals(18, daily.movingMinutes)
        assertEquals(0, DailySteps("2026-01-04").movingMinutes)
    }
    @Test fun hourlyMovingMinutesRoundTripAndInvalidValuesRejected() {
        val backup = Backup(steps = listOf(DailySteps("2026-01-03", 1500, mapOf(8 to 500, 17 to 1000), mapOf(8 to 6, 17 to 12))))
        backup.validate()
        val encoded = backupJson.encodeToString(Backup.serializer(), backup)
        assertEquals(backup, decodeBackup(encoded))

        val legacy = encoded.replace(""","hourlyMovingMinutes":{"8":6,"17":12}""", "")
        assertEquals(emptyMap<Int, Int>(), decodeBackup(legacy).steps.single().hourlyMovingMinutes)

        listOf(
            listOf(DailySteps("2026-01-03", 100, hourlyMovingMinutes = mapOf(-1 to 5))),
            listOf(DailySteps("2026-01-03", 100, hourlyMovingMinutes = mapOf(24 to 5))),
            listOf(DailySteps("2026-01-03", 100, hourlyMovingMinutes = mapOf(8 to -1))),
            listOf(DailySteps("2026-01-03", 100, hourlyMovingMinutes = mapOf(8 to 61))),
            listOf(DailySteps("2026-01-03", 0, hourlyMovingMinutes = mapOf(8 to 1)))
        ).forEach {
            assertThrows(Exception::class.java) { Backup(steps = it).validate() }
        }
    }
}
