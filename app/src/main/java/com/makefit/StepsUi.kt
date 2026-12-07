package com.makefit

import android.Manifest
import android.content.SharedPreferences
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.NumberFormat
import java.time.LocalDate

private data class StepTrackingUiState(
    val supported: Boolean,
    val enabled: Boolean,
    val permitted: Boolean,
    val error: String?
)

@Composable
private fun rememberStepTrackingState(): StepTrackingUiState {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val supported = remember(context) { StepTracking.supported(context) }
    var enabled by remember { mutableStateOf(StepTracking.enabled(context)) }
    var permitted by remember { mutableStateOf(StepTracking.permitted(context)) }
    var error by remember { mutableStateOf(StepTracking.error(context)) }
    DisposableEffect(context, owner) {
        fun refresh() {
            enabled = StepTracking.enabled(context)
            permitted = StepTracking.permitted(context)
            error = StepTracking.error(context)
        }
        val prefs = StepTracking.preferences(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        owner.lifecycle.addObserver(observer)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener); owner.lifecycle.removeObserver(observer) }
    }
    return StepTrackingUiState(supported, enabled, permitted, error)
}

@Composable
fun StepDistanceAndMovingRow(daily: DailySteps) {
    val hasMovingData = daily.hourlyMovingMinutes.isNotEmpty() || daily.count == 0L
    val kmText = formatKm(daily.kmTraveled)
    val movingText = if (hasMovingData) formatMovingMinutes(daily.movingMinutes) else "—"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = subtleBorder()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Km traveled", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(kmText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = subtleBorder()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Mins moving", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(movingText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
                if (!hasMovingData) {
                    Text(
                        "Not recorded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DailyStepsCard(steps: List<DailySteps>, date: LocalDate, target: Int? = null, onClick: (() -> Unit)? = null) {
    val tracking = rememberStepTrackingState()
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val recorded = steps.find { it.date == date.toString() }
    Section(
        "Steps",
        modifier = if (onClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClickLabel = "View steps by hour", onClick = onClick) else Modifier,
        icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
        iconTint = MaterialTheme.colorScheme.primary
    ) {
        if (recorded != null) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)) {
                        append(numberFormat.format(recorded.count))
                    }
                    withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append(" steps")
                    }
                },
                style = MaterialTheme.typography.displayMedium
            )
        } else {
            Text("No steps recorded", style = MaterialTheme.typography.headlineMedium)
        }
        if (target != null && target > 0) {
            val current = recorded?.count ?: 0L
            val remaining = target - current
            Text(
                when {
                    recorded == null -> "Target: ${numberFormat.format(target)} steps"
                    remaining > 0L -> "${numberFormat.format(remaining)} to ${numberFormat.format(target)} step target"
                    else -> "Target reached · ${numberFormat.format(target)} steps"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (recorded != null && remaining <= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
        if (recorded != null) {
            StepDistanceAndMovingRow(recorded)
        }
        if (!tracking.supported) {
            Text("This phone does not have a step counter sensor. Saved step history is still available.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            if (!tracking.enabled) {
                Text("Step tracking is off. Enable it in Profile.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (!tracking.permitted) {
                Text("Activity permission is needed. Check Step tracking in Profile.", color = MaterialTheme.colorScheme.error)
            }
            tracking.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
fun StepTrackingSettingsSection() {
    val context = LocalContext.current
    val tracking = rememberStepTrackingState()
    var permissionDenied by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val permitted = StepTracking.permitted(context)
        permissionDenied = !permitted
        // Notifications are optional: Android still allows the foreground tracker.
        if (permitted) StepTracking.start(context)
    }
    Section(
        "Step tracking",
        icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
        iconTint = MaterialTheme.colorScheme.primary,
        headerBand = true
    ) {
        if (!tracking.supported) {
            Text("This phone does not have a step counter sensor. Saved step history is still available.")
        } else {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .toggleable(value = tracking.enabled, role = Role.Switch, onValueChange = { enable ->
                        if (enable) {
                            permissionDenied = false
                            val needed = buildList {
                                if (Build.VERSION.SDK_INT >= 29 && !StepTracking.permitted(context)) add(Manifest.permission.ACTIVITY_RECOGNITION)
                                if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            if (needed.isEmpty()) StepTracking.start(context) else permissions.launch(needed.toTypedArray())
                        } else {
                            permissionDenied = false
                            StepTracking.stop(context)
                        }
                    }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Enable step tracking",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(checked = tracking.enabled, onCheckedChange = null)
            }
            Text(
                if (tracking.enabled && tracking.permitted) "Tracking is on. Carry your phone to count steps, even when Make Fit is closed."
                else "Tracking is off. Enable it to start counting from now; earlier steps cannot be recovered.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (permissionDenied || (!tracking.permitted && tracking.enabled)) {
                Text("Activity permission is needed. If Android no longer asks, allow Physical activity in your phone’s Settings → Apps → Make Fit → Permissions.", color = MaterialTheme.colorScheme.error)
            }
            tracking.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text(
                "Tracking uses a persistent notification. Totals are saved on this phone and included in JSON backups.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
