@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.makefit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun CsvExportSection(onExport: (CsvExportRequest) -> Unit) {
    var data by rememberSaveable { mutableStateOf(CsvData.Weight) }
    var range by rememberSaveable { mutableStateOf(CsvRange.ThirtyDays) }
    Section("Export CSV") {
        Text("Save weight, meals or workouts as a spreadsheet-ready CSV file.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Data to export", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CsvData.entries.forEach { option ->
                FilterChip(selected = data == option, onClick = { data = option }, label = { Text(option.label) })
            }
        }
        Text("Date range", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CsvRange.entries.forEach { option ->
                FilterChip(selected = range == option, onClick = { range = option }, label = { Text(option.label) })
            }
        }
        val request = CsvExportRequest(data, range, LocalDate.now())
        Text("${request.start} to ${request.end} (through today)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { onExport(request) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Export ${data.label.lowercase()} CSV") }
        Text("CSV files contain personal data. Choose a trusted destination. Use a JSON backup below to restore data into Make Fit.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
