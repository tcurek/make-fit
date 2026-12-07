package com.makefit

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.round
import kotlin.math.sqrt

const val DEFAULT_STEP_LENGTH_KM = 0.000762 // 76.2 cm average step length
const val STEPS_PER_MOVING_MINUTE = 100.0 // ~100 steps/min typical walking cadence

@Serializable @Entity(tableName = "daily_steps")
data class DailySteps(
    @PrimaryKey val date: String,
    val count: Long = 0,
    @ColumnInfo(defaultValue = "'{}'") val hourly: Map<Int, Long> = emptyMap(),
    @ColumnInfo(defaultValue = "'{}'") val hourlyMovingMinutes: Map<Int, Int> = emptyMap()
) {
    val movingMinutes: Int get() = hourlyMovingMinutes.values.sum()
    val kmTraveled: Double get() = stepsToKm(count)
}

data class HourlyStepPoint(val hour: Int, val steps: Long)

data class CubicSegment(val c1x: Float, val c1y: Float, val c2x: Float, val c2y: Float, val x2: Float, val y2: Float)

// Device-local checkpoint, deliberately excluded from portable backups.
@Entity(tableName = "step_checkpoint")
data class StepCheckpoint(@PrimaryKey val id: Int = 1, val counter: Long, val boot: Int, val lastActiveMinute: Long? = null)

/** A new device/reboot needs a baseline; never import pre-tracking steps. */
fun stepDelta(previous: StepCheckpoint?, counter: Long, boot: Int): Long {
    require(counter >= 0)
    return if (previous == null || previous.boot != boot || counter < previous.counter) 0 else counter - previous.counter
}

/**
 * Computes new moving minutes for a step sensor reading.
 * Events within the same clock minute count once; batched events after sleep estimate
 * minutes from step count (~100 steps/min) without exceeding actual elapsed minutes.
 */
fun movingMinutesDelta(previous: StepCheckpoint?, delta: Long, boot: Int, epochMinute: Long?): Int {
    if (delta <= 0L || epochMinute == null) return 0
    val sameBoot = previous != null && previous.boot == boot
    val lastMinute = if (sameBoot) previous?.lastActiveMinute else null
    val estimated = round(delta / STEPS_PER_MOVING_MINUTE).toLong().coerceAtLeast(1L)
    if (lastMinute == null) return estimated.coerceAtMost(60L).toInt()
    val elapsed = epochMinute - lastMinute
    if (elapsed <= 0L) return 0
    return minOf(estimated, elapsed, 60L).toInt()
}

fun stepsToKm(steps: Long): Double = steps.coerceAtLeast(0L) * DEFAULT_STEP_LENGTH_KM

fun formatKm(km: Double): String = String.format(Locale.US, "%.2f km", km.coerceAtLeast(0.0))

fun formatMovingMinutes(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return if (safe == 1) "1 min" else "$safe mins"
}

fun stepHistory(steps: List<DailySteps>, end: LocalDate, days: Int): List<Pair<String, Double?>> {
    val byDate = steps.associateBy { it.date }
    return historyDates(end, days).map { it.toString() to byDate[it.toString()]?.count?.toDouble() }
}

fun hourlyStepSeries(steps: List<DailySteps>, date: LocalDate): List<HourlyStepPoint> {
    val hourly = steps.find { it.date == date.toString() }?.hourly ?: emptyMap()
    return (0..23).map { hour -> HourlyStepPoint(hour, hourly[hour] ?: 0L) }
}

private val hourFormatter = DateTimeFormatter.ofPattern("h a", Locale.US)

fun hourLabel(hour: Int): String {
    require(hour in 0..23) { "Hour must be 0–23." }
    return LocalTime.of(hour, 0).format(hourFormatter)
}

fun hourRangeLabel(hour: Int): String = "${hourLabel(hour)} – ${hourLabel((hour + 1) % 24)}"

fun niceStepCeiling(maxSteps: Long): Long {
    if (maxSteps <= 0L) return 100L
    if (maxSteps <= 10L) return 10L
    var scale = 1L
    while (scale * 100L < maxSteps) scale *= 10L
    val candidates = longArrayOf(10, 12, 16, 20, 24, 30, 40, 50, 60, 80, 100)
    for (c in candidates) {
        val value = c * scale
        if (value >= maxSteps) return value
    }
    return 100L * scale
}

/** Fritsch-Carlson monotone cubic interpolation converted to cubic Bezier segments so the curve never dips below zero or overshoots peaks. */
fun monotoneCubicSegments(xs: List<Float>, ys: List<Float>): List<CubicSegment> {
    require(xs.size == ys.size)
    val n = xs.size
    if (n < 2) return emptyList()
    val dx = FloatArray(n - 1) { i -> xs[i + 1] - xs[i] }
    val d = FloatArray(n - 1) { i -> if (dx[i] == 0f) 0f else (ys[i + 1] - ys[i]) / dx[i] }
    val m = FloatArray(n)
    m[0] = d[0]
    m[n - 1] = d[n - 2]
    for (i in 1 until n - 1) {
        m[i] = if (d[i - 1] * d[i] <= 0f) 0f else (d[i - 1] + d[i]) / 2f
    }
    for (i in 0 until n - 1) {
        if (d[i] == 0f) {
            m[i] = 0f
            m[i + 1] = 0f
        } else {
            val a = m[i] / d[i]
            val b = m[i + 1] / d[i]
            val sumSq = a * a + b * b
            if (sumSq > 9f) {
                val tau = 3f / sqrt(sumSq)
                m[i] = tau * a * d[i]
                m[i + 1] = tau * b * d[i]
            }
        }
    }
    return List(n - 1) { i ->
        val step = dx[i] / 3f
        CubicSegment(
            c1x = xs[i] + step,
            c1y = ys[i] + m[i] * step,
            c2x = xs[i + 1] - step,
            c2y = ys[i + 1] - m[i + 1] * step,
            x2 = xs[i + 1],
            y2 = ys[i + 1]
        )
    }
}
