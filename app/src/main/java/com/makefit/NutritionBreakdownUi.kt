package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun NutritionBreakdownScreen(state: Backup, date: LocalDate, back: () -> Unit) {
    val entries = state.entries.filter { it.date == date.toString() }
    val totals = entries.totals()
    val periods = (meals + entries.map { it.meal }).distinct()
    TextButton(onClick = back, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Back to Day")
    }
    PageHeader("Nutrition by meal time", "Calories and macros for each meal on your selected day.")
    if (entries.isEmpty()) {
        Text("No food logged for this day yet. Your meal breakdown will appear as you log food.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Section("Daily total") { NutritionText(totals) }
    periods.forEach { period ->
        val items = entries.filter { it.meal == period }
        val nutrition = items.totals()
        val share = if (totals.calories > 0) (nutrition.calories / totals.calories).coerceIn(0.0, 1.0) else 0.0
        val tint = mealTimeColor(period)
        val (badgeBg, badgeFg) = mealTimeBadgeColors(period)
        Section(
            period,
            icon = mealTimeIcon(period),
            iconTint = tint,
            headerAction = if (items.isNotEmpty()) ({ StatusPill("${(share * 100).roundToInt()}%", containerColor = badgeBg, contentColor = badgeFg) }) else null
        ) {
            NutritionText(nutrition)
            Text(if (items.isEmpty()) "No food logged" else "${(share * 100).roundToInt()}% of daily calories", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(
                progress = { share.toFloat() },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = tint,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {}
            )
        }
    }
}
