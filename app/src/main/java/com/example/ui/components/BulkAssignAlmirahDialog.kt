package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Dialog allowing users to bulk-move multiple books (e.g., all CSV-imported books,
 * unassigned books, or selected books on a shelf) to an existing or newly created Almirah.
 * Preserves each book's existing Shelf label and Location unless the user opts to override them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkAssignAlmirahDialog(
    bookCount: Int,
    availableAlmirahs: List<String>,
    availableLocations: List<String>,
    availableShelves: List<String>,
    defaultLocation: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (almirahName: String, newLocation: String?, newShelf: String?) -> Unit
) {
    var almirahName by remember { mutableStateOf(availableAlmirahs.firstOrNull().orEmpty()) }
    var almirahExpanded by remember { mutableStateOf(false) }

    var overrideLocation by remember { mutableStateOf(false) }
    var locationName by remember { mutableStateOf(defaultLocation) }
    var locationExpanded by remember { mutableStateOf(false) }

    var overrideShelf by remember { mutableStateOf(false) }
    var shelfLabel by remember { mutableStateOf("") }
    var shelfExpanded by remember { mutableStateOf(false) }

    var showCreateAlmirah by remember { mutableStateOf(false) }

    val trimmedAlmirah = almirahName.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Move $bookCount Book${if (bookCount == 1) "" else "s"}",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = subtitle
                        ?: "Assign these books to an almirah. Existing shelf labels stay unchanged unless you choose to replace them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Almirah selector with inline Create button
                ExposedDropdownMenuBox(
                    expanded = almirahExpanded,
                    onExpandedChange = { almirahExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = almirahName,
                        onValueChange = { almirahName = it },
                        label = { Text("Target Almirah *") },
                        placeholder = { Text("e.g., Almirah 1") },
                        singleLine = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = almirahExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                            .fillMaxWidth()
                            .testTag("bulk_almirah_input")
                    )
                    ExposedDropdownMenu(
                        expanded = almirahExpanded,
                        onDismissRequest = { almirahExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Create New Almirah", color = MaterialTheme.colorScheme.primary)
                                }
                            },
                            onClick = {
                                almirahExpanded = false
                                showCreateAlmirah = true
                            }
                        )
                        availableAlmirahs.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    almirahName = option
                                    almirahExpanded = false
                                }
                            )
                        }
                    }
                }

                // Optional Location override
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = overrideLocation,
                                onCheckedChange = { overrideLocation = it }
                            )
                            Text(
                                text = "Also update Location",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (overrideLocation) {
                            ExposedDropdownMenuBox(
                                expanded = locationExpanded,
                                onExpandedChange = { locationExpanded = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 4.dp, bottom = 6.dp)
                            ) {
                                OutlinedTextField(
                                    value = locationName,
                                    onValueChange = { locationName = it },
                                    label = { Text("Location") },
                                    placeholder = { Text("e.g., Main Library") },
                                    singleLine = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryEditable)
                                        .fillMaxWidth()
                                )
                                if (availableLocations.isNotEmpty()) {
                                    ExposedDropdownMenu(
                                        expanded = locationExpanded,
                                        onDismissRequest = { locationExpanded = false }
                                    ) {
                                        availableLocations.forEach { loc ->
                                            DropdownMenuItem(
                                                text = { Text(loc) },
                                                onClick = {
                                                    locationName = loc
                                                    locationExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Optional Shelf override (OFF by default to preserve CSV BookShelf values)
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = overrideShelf,
                                onCheckedChange = { overrideShelf = it }
                            )
                            Text(
                                text = "Also change Shelf label",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (overrideShelf) {
                            ExposedDropdownMenuBox(
                                expanded = shelfExpanded,
                                onExpandedChange = { shelfExpanded = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 4.dp, bottom = 6.dp)
                            ) {
                                OutlinedTextField(
                                    value = shelfLabel,
                                    onValueChange = { shelfLabel = it },
                                    label = { Text("Shelf Label") },
                                    placeholder = { Text("e.g., Q1, Q5, Top") },
                                    singleLine = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = shelfExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryEditable)
                                        .fillMaxWidth()
                                )
                                if (availableShelves.isNotEmpty()) {
                                    ExposedDropdownMenu(
                                        expanded = shelfExpanded,
                                        onDismissRequest = { shelfExpanded = false }
                                    ) {
                                        availableShelves.forEach { shelf ->
                                            DropdownMenuItem(
                                                text = { Text(shelf) },
                                                onClick = {
                                                    shelfLabel = shelf
                                                    shelfExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val locArg = if (overrideLocation) locationName.trim().takeIf { it.isNotEmpty() } else null
                    val shelfArg = if (overrideShelf) shelfLabel.trim().takeIf { it.isNotEmpty() } else null
                    onConfirm(trimmedAlmirah, locArg, shelfArg)
                },
                enabled = trimmedAlmirah.isNotEmpty() &&
                    (!overrideShelf || shelfLabel.trim().isNotEmpty()) &&
                    (!overrideLocation || locationName.trim().isNotEmpty()),
                modifier = Modifier.testTag("bulk_almirah_confirm_button")
            ) {
                Text("Move Books")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showCreateAlmirah) {
        CreateOrRenameTextDialog(
            title = "New Almirah",
            label = "Almirah Name / Number",
            placeholder = "e.g., Almirah 1, Almirah 5",
            confirmText = "Use",
            onDismiss = { showCreateAlmirah = false },
            onConfirm = { newName ->
                almirahName = newName
                showCreateAlmirah = false
            }
        )
    }
}
