@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun weekDates(date: LocalDate): List<LocalDate> {
    return historyDates(date, 7)
}

// Material date pickers represent calendar dates at midnight UTC, not local midnight.
internal fun LocalDate.pickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
internal fun pickerDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
fun DateNavigation(date: LocalDate, onSelect: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    var stripEnd by rememberSaveable { mutableStateOf(maxOf(today, date).toString()) }
    val end = LocalDate.parse(stripEnd)
    if (date < end.minusDays(6) || date > end) stripEnd = date.toString()
    val dateLabel = if (date == today) "Today" else date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = { open = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(dateLabel, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Choose date", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().selectableGroup().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weekDates(LocalDate.parse(stripEnd)).forEach { day ->
                        val selected = day == date
                        val isToday = day == today
                        Box(
                            Modifier.weight(1f).heightIn(min = 56.dp)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(day) })
                                .semantics { contentDescription = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                contentColor = when {
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            ) {
                                Column(Modifier.widthIn(min = 42.dp).padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(listOf("M", "T", "W", "T", "F", "S", "S")[day.dayOfWeek.value - 1], style = MaterialTheme.typography.labelMedium)
                                    Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        }
    }
    if (open) CalendarDateDialog(date, onDismiss = { open = false }, onSelect = {
        onSelect(it)
        open = false
    })
}

@Composable
fun CalendarDateDialog(date: LocalDate, onDismiss: () -> Unit, onSelect: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = date.pickerMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    val now = LocalDate.now().pickerMillis()
                    picker.selectedDateMillis = now
                    picker.displayedMonthMillis = now
                }) { Text("Today") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    picker.selectedDateMillis?.let { onSelect(pickerDate(it)) }
                }) { Text("OK") }
            }
        }
    ) {
        DatePicker(state = picker)
    }
}
