package com.makefit

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun NotificationSettingsSection() {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(Reminders.load(context)) }
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                settings = Reminders.load(context)
                allowed = Reminders.allowed(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun update(value: ReminderSettings) {
        settings = value
        Reminders.save(context, value)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = Reminders.allowed(context)
        update(settings.copy(enabled = granted && allowed))
    }
    Section("Notifications") {
        ReminderToggle("Enable notifications", settings.enabled) { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= 33 && !allowed) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else update(settings.copy(enabled = enabled))
        }
        if (!allowed) {
            Text("Notifications are blocked in your phone settings.", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Open notification settings") }
        }
        if (settings.enabled) {
            Text("Daily reminders use your phone’s local timezone and AM/PM times. Android may delay reminders to save battery.", style = MaterialTheme.typography.bodyMedium)
            ReminderToggle("Weight reminder", settings.weightEnabled) { update(settings.copy(weightEnabled = it)) }
            if (settings.weightEnabled) {
                ReminderTimeRow("Weight reminder time", settings.weightTime, false) { update(settings.copy(weightTime = requireNotNull(it))) }
            }
            HorizontalDivider()
            ReminderToggle("Meal logging reminders", settings.mealsEnabled) { update(settings.copy(mealsEnabled = it)) }
            if (settings.mealsEnabled) {
                Text("Choose one daily time per meal, or None to skip it.", style = MaterialTheme.typography.bodyMedium)
                ReminderTimeRow("Breakfast", settings.breakfastTime, true, 540) { update(settings.copy(breakfastTime = it)) }
                ReminderTimeRow("Lunch", settings.lunchTime, true, 720) { update(settings.copy(lunchTime = it)) }
                ReminderTimeRow("Dinner", settings.dinnerTime, true, 1080) { update(settings.copy(dinnerTime = it)) }
            }
        }
    }
}

@Composable
private fun ReminderToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ReminderTimeRow(label: String, minutes: Int?, optional: Boolean, default: Int = 480, onChange: (Int?) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = {
                val initial = minutes ?: default
                TimePickerDialog(context, { _, hour, minute -> onChange(hour * 60 + minute) }, initial / 60, initial % 60, false).show()
            }) { Text(minutes?.let(::reminderTimeLabel) ?: "Set time") }
            if (optional) {
                FilterChip(selected = minutes == null, onClick = { onChange(null) }, label = { Text("None") })
            }
        }
    }
}
