package com.makefit

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable @Entity(tableName = "daily_steps")
data class DailySteps(@PrimaryKey val date: String, val count: Long = 0)

// Device-local checkpoint, deliberately excluded from portable backups.
@Entity(tableName = "step_checkpoint")
data class StepCheckpoint(@PrimaryKey val id: Int = 1, val counter: Long, val boot: Int)

/** A new device/reboot needs a baseline; never import pre-tracking steps. */
fun stepDelta(previous: StepCheckpoint?, counter: Long, boot: Int): Long {
    require(counter >= 0)
    return if (previous == null || previous.boot != boot || counter < previous.counter) 0 else counter - previous.counter
}

fun stepHistory(steps: List<DailySteps>, end: LocalDate, days: Int): List<Pair<String, Double?>> {
    val byDate = steps.associateBy { it.date }
    return historyDates(end, days).map { it.toString() to byDate[it.toString()]?.count?.toDouble() }
}
