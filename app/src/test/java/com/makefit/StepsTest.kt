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
        listOf(listOf(DailySteps("bad", 1)), listOf(DailySteps("2026-01-03", -1)),
            listOf(DailySteps("2026-01-03", 1), DailySteps("2026-01-03", 2))).forEach {
            assertThrows(Exception::class.java) { Backup(steps = it).validate() }
        }
    }
}
