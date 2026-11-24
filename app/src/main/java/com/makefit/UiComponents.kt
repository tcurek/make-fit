@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun Editor(title: String, onDismiss: () -> Unit, onSave: suspend () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = { if (!saving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                content()
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
                    Button(enabled = !saving, onClick = {
                        saving = true
                        scope.launch {
                            try { onSave(); onDismiss() }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { error = e.message ?: "Could not save. Please try again." }
                            finally { saving = false }
                        }
                    }) { Text(if (saving) "Saving…" else "Save") }
                }
            }
        }
    }
}
data class DeleteRequest(val name: String, val message: String, val undoable: Boolean = false, val delete: suspend () -> Unit)

@Composable fun DeleteConfirmation(request: DeleteRequest, dismiss: () -> Unit) {
    var deleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!deleting) dismiss() },
        title = { Text("Delete ${request.name}?") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(request.message)
            if (!request.undoable) Text("This cannot be undone.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        dismissButton = { TextButton(enabled = !deleting, onClick = dismiss) { Text("Cancel") } },
        confirmButton = {
            TextButton(enabled = !deleting, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), onClick = {
                deleting = true
                scope.launch {
                    try { request.delete(); dismiss() }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = e.message ?: "Could not delete. Please try again." }
                    finally { deleting = false }
                }
            }) { Text(if (deleting) "Deleting…" else "Delete") }
        }
    )
}

@Composable fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true, keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text, capitalizeFirst: Boolean = false) {
    // Only offer capitalization once per field, not again after the user deletes it.
    // Existing text is left alone, including when editing a saved item.
    var capitalizeNext by rememberSaveable { mutableStateOf(value.isEmpty()) }
    TextField(value = value, onValueChange = { text ->
        val updated = if (capitalizeFirst && capitalizeNext && text.isNotEmpty()) {
            capitalizeNext = false
            text.replaceFirstChar { it.titlecase() }
        } else text
        onChange(updated)
    },  label = { Text(label) }, modifier = modifier.fillMaxWidth(), singleLine = singleLine,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(16.dp), colors = TextFieldDefaults.colors(
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
        ))
}
@Composable fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
@Composable fun Choices(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        FilledTonalButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { contentDescription = label }, shape = RoundedCornerShape(16.dp)) { Text(selected) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}
@Composable fun UnitChoices(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Choices(label, options.map(::unitLabel), unitLabel(selected)) { labelValue ->
        onSelect(options.first { unitLabel(it) == labelValue })
    }
}
@Composable fun DateField(label: String, initial: LocalDate, onSelect: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }) { Text("$label: $initial") }
    if (open) DateEditor(initial, { open = false }, onSelect)
}
@Composable fun DateEditor(initial: LocalDate, dismiss: () -> Unit, onSelect: (LocalDate) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial.toString()) }
    Editor("Choose date", dismiss, { onSelect(LocalDate.parse(text)) }) { Field("Date (YYYY-MM-DD)", text, { text = it }); Text("Dates use the local calendar, independent of time zone.") }
}
@Composable fun NutritionText(n: Nutrition) {
    Text("${n.calories.pretty()} cal • P ${n.protein.pretty()} g • C ${n.carbs.pretty()} g • F ${n.fat.pretty()} g", style = MaterialTheme.typography.bodyMedium)
}
@Composable fun ActionRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}
