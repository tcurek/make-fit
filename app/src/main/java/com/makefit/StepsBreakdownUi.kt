package com.makefit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@Composable
fun StepsBreakdownScreen(steps: List<DailySteps>, date: LocalDate, target: Int? = null, back: () -> Unit) {
    val daily = steps.find { it.date == date.toString() }
    val series = remember(steps, date) { hourlyStepSeries(steps, date) }
    val hourlyTotal = remember(series) { series.sumOf { it.steps } }
    val peak = remember(series) { series.maxByOrNull { it.steps }?.takeIf { it.steps > 0L } }
    val activeHours = remember(series) { series.count { it.steps > 0L } }
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val dateLabel = remember(date) { date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }

    TextButton(onClick = back, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Back to Day")
    }
    PageHeader("Steps by hour", "Hourly steps, distance and moving time for $dateLabel.")

    Section("Daily total", icon = Icons.AutoMirrored.Outlined.DirectionsWalk) {
        Text(
            daily?.let { "${numberFormat.format(it.count)} steps" } ?: "No steps recorded",
            style = MaterialTheme.typography.headlineMedium
        )
        if (target != null && target > 0) {
            val current = daily?.count ?: 0L
            val remaining = target - current
            Text(
                when {
                    daily == null -> "Target: ${numberFormat.format(target)} steps"
                    remaining > 0L -> "${numberFormat.format(remaining)} to ${numberFormat.format(target)} step target"
                    else -> "Target reached · ${numberFormat.format(target)} steps"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (daily != null && remaining <= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { (current.toFloat() / target.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(10.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {}
            )
        }
        when {
            daily == null -> Text(
                "No steps recorded for this day yet. Enable step tracking in Profile to see your hourly steps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            daily.count > 0L && daily.hourly.isEmpty() -> Text(
                "Hourly breakdown was not recorded for this day.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            daily.hourly.isNotEmpty() && hourlyTotal < daily.count -> Text(
                "Earlier steps on this day were recorded before hourly tracking started.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (daily != null) {
            StepDistanceAndMovingRow(daily)
        }
        if (peak != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = subtleBorder()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Peak hour", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(hourLabel(peak.hour), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text("${numberFormat.format(peak.steps)} steps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = subtleBorder()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Active hours", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$activeHours", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
                        Text(if (activeHours == 1) "hour with steps" else "hours with steps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    HourlyStepsChart(series = series, date = date, peak = peak, numberFormat = numberFormat)
}

@Composable
fun HourlyStepsChart(
    series: List<HourlyStepPoint>,
    date: LocalDate,
    peak: HourlyStepPoint?,
    numberFormat: NumberFormat = remember { NumberFormat.getIntegerInstance() }
) {
    var selectedHour by remember(date) { mutableStateOf<Int?>(null) }
    var showData by rememberSaveable { mutableStateOf(false) }

    val maxSteps = series.maxOfOrNull { it.steps } ?: 0L
    val ceiling = niceStepCeiling(maxSteps)
    val mid = ceiling / 2L
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val grid = MaterialTheme.colorScheme.outlineVariant

    val summary = if (peak == null) {
        "No hourly steps recorded."
    } else {
        "Peak ${numberFormat.format(peak.steps)} steps during ${hourRangeLabel(peak.hour)}."
    }

    Section("Hourly graph", icon = Icons.AutoMirrored.Outlined.ShowChart) {
        val selected = selectedHour?.let { series.getOrNull(it) }
        if (selected != null) {
            Text(
                "${hourRangeLabel(selected.hour)}: ${numberFormat.format(selected.steps)} steps",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        } else if (peak != null) {
            Text(
                "Tap or drag across the graph to inspect an hour.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                Modifier.height(200.dp).padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(numberFormat.format(ceiling), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(numberFormat.format(mid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .semantics { contentDescription = "Steps by hour curved line graph. $summary Expand hourly data for all values." }
                        .pointerInput(series) {
                            fun hourAt(x: Float): Int {
                                val pad = 8.dp.toPx()
                                val plotW = (size.width - pad * 2f).coerceAtLeast(1f)
                                return (((x - pad) / plotW) * 23f).roundToInt().coerceIn(0, 23)
                            }
                            detectTapGestures { offset ->
                                val tapped = hourAt(offset.x)
                                selectedHour = if (selectedHour == tapped) null else tapped
                            }
                        }
                        .pointerInput(series) {
                            fun hourAt(x: Float): Int {
                                val pad = 8.dp.toPx()
                                val plotW = (size.width - pad * 2f).coerceAtLeast(1f)
                                return (((x - pad) / plotW) * 23f).roundToInt().coerceIn(0, 23)
                            }
                            detectHorizontalDragGestures(
                                onDragStart = { offset -> selectedHour = hourAt(offset.x) },
                                onHorizontalDrag = { change, _ -> selectedHour = hourAt(change.position.x) }
                            )
                        }
                ) {
                    val horizontalPad = 8.dp.toPx()
                    val topPad = 12.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val plotW = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val yTop = topPad
                    val yBottom = topPad + plotH
                    val yMid = topPad + plotH / 2f

                    // Reference gridlines
                    drawLine(grid.copy(alpha = 0.6f), Offset(horizontalPad, yTop), Offset(size.width - horizontalPad, yTop), 1.dp.toPx())
                    drawLine(grid.copy(alpha = 0.6f), Offset(horizontalPad, yMid), Offset(size.width - horizontalPad, yMid), 1.dp.toPx())
                    drawLine(grid, Offset(horizontalPad, yBottom), Offset(size.width - horizontalPad, yBottom), 1.5.dp.toPx())

                    if (series.size < 2) return@Canvas
                    val xs = List(series.size) { i -> horizontalPad + (i.toFloat() / (series.size - 1)) * plotW }
                    val ys = series.map { p ->
                        val ratio = (p.steps.toDouble() / ceiling.toDouble()).toFloat().coerceIn(0f, 1f)
                        yBottom - ratio * plotH
                    }
                    val segments = monotoneCubicSegments(xs, ys)

                    val linePath = Path().apply {
                        moveTo(xs[0], ys[0])
                        segments.forEach { seg ->
                            cubicTo(seg.c1x, seg.c1y, seg.c2x, seg.c2y, seg.x2, seg.y2)
                        }
                    }

                    if (maxSteps > 0L) {
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(xs.last(), yBottom)
                            lineTo(xs.first(), yBottom)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(primary.copy(alpha = 0.24f), primary.copy(alpha = 0.0f)),
                                startY = yTop,
                                endY = yBottom
                            )
                        )
                    }

                    drawPath(
                        path = linePath,
                        color = if (maxSteps > 0L) primary else grid,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Subtle data points for hours with recorded steps
                    series.forEachIndexed { index, point ->
                        if (point.steps > 0L && index != selectedHour) {
                            drawCircle(primary, 3.dp.toPx(), Offset(xs[index], ys[index]))
                        }
                    }

                    // Active selection indicator
                    selectedHour?.let { idx ->
                        if (idx in xs.indices) {
                            val point = Offset(xs[idx], ys[idx])
                            drawLine(primary.copy(alpha = 0.35f), Offset(point.x, yTop), Offset(point.x, yBottom), 1.5.dp.toPx())
                            drawCircle(primary.copy(alpha = 0.22f), 10.dp.toPx(), point)
                            drawCircle(primary, 5.5.dp.toPx(), point)
                            drawCircle(surface, 2.5.dp.toPx(), point)
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(0, 6, 12, 18, 23).forEach { hour ->
                        Text(hourLabel(hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        OutlinedButton(onClick = { showData = !showData }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            Text(if (showData) "Hide hourly data" else "Show hourly data")
        }
        if (showData) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = subtleBorder()
            ) {
                Column(Modifier.fillMaxWidth()) {
                    series.forEachIndexed { index, point ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        val active = point.steps > 0L
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                hourRangeLabel(point.hour),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${numberFormat.format(point.steps)} steps",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
