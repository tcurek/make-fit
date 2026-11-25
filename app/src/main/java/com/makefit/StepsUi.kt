package com.makefit

import android.Manifest
import android.content.SharedPreferences
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.NumberFormat
import java.time.LocalDate

@Composable fun DailyStepsCard(steps: List<DailySteps>, date: LocalDate) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val supported = remember(context) { StepTracking.supported(context) }
    var enabled by remember { mutableStateOf(StepTracking.enabled(context)) }
    var permitted by remember { mutableStateOf(StepTracking.permitted(context)) }
    var error by remember { mutableStateOf(StepTracking.error(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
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
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitted = StepTracking.permitted(context)
        permissionDenied = !permitted
        // Notifications are optional: Android still allows the foreground tracker.
        if (permitted) StepTracking.start(context)
    }
    Section("Steps") {
        val recorded = steps.find { it.date == date.toString() }
        Text(recorded?.let { "${NumberFormat.getIntegerInstance().format(it.count)} steps" } ?: "No steps recorded",
            style = MaterialTheme.typography.headlineMedium)
        Text(if (date == LocalDate.now()) "Today · phone steps" else "$date · phone steps",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!supported) {
            Text("This phone does not have a step counter sensor. Saved step history is still available.")
        } else {
            Text(if (enabled && permitted) "Tracking is on. Carry your phone to count steps, even when Make Fit is closed."
                else "Tracking is off. Enable it to start counting from now; earlier steps cannot be recovered.")
            if (permissionDenied || !permitted && enabled) Text("Activity permission is needed. If Android no longer asks, allow Physical activity in your phone’s Settings → Apps → Make Fit → Permissions.", color = MaterialTheme.colorScheme.error)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (enabled) OutlinedButton(onClick = { StepTracking.stop(context) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Pause step tracking") }
            else Button(onClick = {
                permissionDenied = false
                val needed = buildList {
                    if (Build.VERSION.SDK_INT >= 29 && !StepTracking.permitted(context)) add(Manifest.permission.ACTIVITY_RECOGNITION)
                    if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (needed.isEmpty()) StepTracking.start(context) else permissions.launch(needed.toTypedArray())
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Enable step tracking") }
            Text("Tracking uses a persistent notification. Totals are saved on this phone and included in JSON backups.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
