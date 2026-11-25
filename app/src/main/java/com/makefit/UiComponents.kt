@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.makefit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun DialogSystemBars() {
    val view = LocalView.current
    val dark = isSystemInDarkTheme()
    SideEffect {
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
}

@Composable
fun Editor(title: String, onDismiss: () -> Unit, onSave: suspend () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = { if (!saving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text("Enter your details, then save.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 2.dp) {
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
                            Button(enabled = !saving, modifier = Modifier.weight(1f).heightIn(min = 48.dp), onClick = {
                                saving = true
                                error = null
                                scope.launch {
                                    try { onSave(); onDismiss() }
                                    catch (e: CancellationException) { throw e }
                                    catch (e: Exception) { error = e.message ?: "Could not save. Please try again." }
                                    finally { saving = false }
                                }
                            }) {
                                if (saving) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (saving) "Saving…" else "Save")
                            }
                        }
                    }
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

@Composable fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true, keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text, capitalizeFirst: Boolean = false, error: String? = null) {
    // Only offer capitalization once per field, not again after the user deletes it.
    // Existing text is left alone, including when editing a saved item.
    var capitalizeNext by rememberSaveable { mutableStateOf(value.isEmpty()) }
    OutlinedTextField(value = value, onValueChange = { text ->
        val updated = if (capitalizeFirst && capitalizeNext && text.isNotEmpty()) {
            capitalizeNext = false
            text.replaceFirstChar { it.titlecase() }
        } else text
        onChange(updated)
    }, label = { Text(label) }, modifier = modifier.fillMaxWidth(), singleLine = singleLine,
        isError = error != null,
        supportingText = error?.let { message -> { Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = if (capitalizeFirst) androidx.compose.ui.text.input.KeyboardCapitalization.Sentences else androidx.compose.ui.text.input.KeyboardCapitalization.None,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default
        ),
        shape = RoundedCornerShape(12.dp))
}
@Composable fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, integer: Boolean = false) {
    var visited by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val valid = if (integer) value.toIntOrNull() != null else value.toDoubleOrNull()?.isFinite() == true
    Field(label, value, onChange, modifier.onFocusChanged {
        if (it.isFocused) visited = true
        focused = it.isFocused
    }, keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal,
        error = if (visited && !focused && value.isNotBlank() && !valid) {
            if (integer) "Enter a whole number." else "Enter a valid number."
        } else null)
}

@Composable fun PageHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}
@Composable fun Choices(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { contentDescription = label }, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
            Text(selected, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
        }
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
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("$label: $initial") }
    if (open) DateEditor(initial, { open = false }, onSelect)
}
@Composable fun DateEditor(initial: LocalDate, dismiss: () -> Unit, onSelect: (LocalDate) -> Unit) {
    CalendarDateDialog(initial, onDismiss = dismiss, onSelect = { onSelect(it); dismiss() })
}
@Composable fun NutritionText(n: Nutrition) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${n.calories.pretty()} cal", style = MaterialTheme.typography.titleMedium)
        Text("P ${n.protein.pretty()} g • C ${n.carbs.pretty()} g • F ${n.fat.pretty()} g", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun ActionRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}
