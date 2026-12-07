package com.makefit

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ImportFoodsSection(
    onImport: suspend (List<Food>) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var jsonText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }

    Section(
        "Import foods",
        icon = Icons.Outlined.UploadFile,
        iconTint = MaterialTheme.colorScheme.primary,
        headerBand = true
    ) {
        Text(
            "Paste a JSON array of foods to add to your food library. Photos are not included, and existing foods are not edited.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Prompt instructions", FOOD_IMPORT_PROMPT_INSTRUCTIONS)
                        )
                        onMessage("Prompt instructions copied to clipboard.")
                    } else {
                        onMessage("Could not access clipboard.")
                    }
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Prompt instructions",
                    style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline)
                )
            }
            if (jsonText.isNotEmpty()) {
                CardActionButton(
                    "Clear",
                    onClick = {
                        jsonText = ""
                        error = null
                    },
                    enabled = !importing
                )
            }
        }
        OutlinedTextField(
            value = jsonText,
            onValueChange = {
                jsonText = it
                error = null
            },
            label = { Text("Foods JSON") },
            placeholder = { Text("[{\"name\": \"Rolled Oats\", ...}]") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            minLines = 4,
            maxLines = 10,
            isError = error != null,
            enabled = !importing,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Default
            ),
            shape = RoundedCornerShape(12.dp)
        )
        error?.let { message ->
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
            )
        }
        Button(
            onClick = {
                val parsed = try {
                    parseFoodImportJson(jsonText)
                } catch (e: Exception) {
                    error = e.message ?: "Invalid foods JSON."
                    return@Button
                }
                importing = true
                error = null
                scope.launch {
                    try {
                        onImport(parsed)
                        jsonText = ""
                        val count = parsed.size
                        onMessage("Imported $count ${if (count == 1) "food" else "foods"}.")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "Could not import foods. Please try again."
                    } finally {
                        importing = false
                    }
                }
            },
            enabled = !importing,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            if (importing) {
                CircularProgressIndicator(
                    Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(if (importing) "Importing…" else "Import to library")
        }
        Text(
            "Imported foods are added as new items. Edit or delete existing foods from the food library.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
