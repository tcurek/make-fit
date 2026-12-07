package com.makefit

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun NotificationSettingsSection() {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(Reminders.load(context)) }
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    val stepTrackingSupported = remember(context) { StepTracking.supported(context) }
    var stepTrackingEnabled by remember { mutableStateOf(StepTracking.enabled(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, context) {
        val stepPrefs = StepTracking.preferences(context)
        val stepListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            stepTrackingEnabled = StepTracking.enabled(context)
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                settings = Reminders.load(context)
                allowed = Reminders.allowed(context)
                stepTrackingEnabled = StepTracking.enabled(context)
            }
        }
        stepPrefs.registerOnSharedPreferenceChangeListener(stepListener)
        lifecycle.addObserver(observer)
        onDispose {
            stepPrefs.unregisterOnSharedPreferenceChangeListener(stepListener)
            lifecycle.removeObserver(observer)
        }
    }
    fun update(value: ReminderSettings) {
        settings = value
        Reminders.save(context, value)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = Reminders.allowed(context)
        update(settings.copy(enabled = granted && allowed))
    }
    Section(
        "Notifications",
        icon = Icons.Outlined.Notifications,
        iconTint = MaterialTheme.colorScheme.tertiary,
        headerBand = true
    ) {
        ReminderToggle("Enable notifications", settings.enabled, emphasis = true) { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= 33 && !allowed) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else update(settings.copy(enabled = enabled))
        }
        if (!allowed) {
            Text("Notifications are blocked in your phone settings.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Open notification settings") }
        }
        if (settings.enabled) {
            ReminderGroupCard {
                ReminderToggle("Weight reminder", settings.weightEnabled) { update(settings.copy(weightEnabled = it)) }
                if (settings.weightEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                    ReminderTimeRow("Remind me at", settings.weightTime, false) { update(settings.copy(weightTime = requireNotNull(it))) }
                }
            }
            ReminderGroupCard {
                ReminderToggle("Meal logging reminders", settings.mealsEnabled) { update(settings.copy(mealsEnabled = it)) }
                if (settings.mealsEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                    ReminderTimeRow("Breakfast remind me at", settings.breakfastTime, true, 540) { update(settings.copy(breakfastTime = it)) }
                    ReminderTimeRow("Lunch remind me at", settings.lunchTime, true, 720) { update(settings.copy(lunchTime = it)) }
                    ReminderTimeRow("Dinner remind me at", settings.dinnerTime, true, 1080) { update(settings.copy(dinnerTime = it)) }
                }
            }
            ReminderGroupCard {
                ReminderToggle("Movement reminders", settings.movementEnabled) { update(settings.copy(movementEnabled = it)) }
                if (settings.movementEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                    MovementIntervalRow(settings.movementInactivityMinutes) { update(settings.copy(movementInactivityMinutes = it)) }
                    ReminderTimeRow("Active from", settings.movementStartTime, false, DEFAULT_MOVEMENT_START_TIME) {
                        update(settings.copy(movementStartTime = requireNotNull(it)))
                    }
                    ReminderTimeRow("Active until", settings.movementEndTime, false, DEFAULT_MOVEMENT_END_TIME) {
                        update(settings.copy(movementEndTime = requireNotNull(it)))
                    }
                    if (!movementWindowFitsInterval(settings.movementStartTime, settings.movementEndTime, settings.movementInactivityMinutes)) {
                        Text(
                            "Active hours are shorter than the inactivity interval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (!stepTrackingSupported) {
                        Text(
                            "This phone has no step sensor; reminders will repeat on the selected schedule.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (!stepTrackingEnabled) {
                        Text(
                            "Enable Step tracking above so movement resets the timer automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = subtleBorder()
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun MovementIntervalRow(minutes: Int, onChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = movementIntervalLabel(minutes)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Remind if inactive for", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics { contentDescription = "Remind if inactive for" },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Text(selected, maxLines = 1)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp)
            ) {
                MOVEMENT_REMINDER_INTERVALS_MINUTES.forEach { option ->
                    val label = movementIntervalLabel(option)
                    val isSelected = option == minutes
                    DropdownMenuItem(
                        text = {
                            Text(
                                label,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        trailingIcon = if (isSelected) {
                            { Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderToggle(label: String, checked: Boolean, emphasis: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (emphasis) FontWeight.SemiBold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ReminderTimeRow(label: String, minutes: Int?, optional: Boolean, default: Int = 480, onChange: (Int?) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = {
                    val initial = minutes ?: default
                    TimePickerDialog(context, { _, hour, minute -> onChange(hour * 60 + minute) }, initial / 60, initial % 60, false).show()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
            ) { Text(minutes?.let(::reminderTimeLabel) ?: "Set time") }
            if (optional) {
                FilterChip(selected = minutes == null, onClick = { onChange(null) }, label = { Text("None") })
            }
        }
    }
}
