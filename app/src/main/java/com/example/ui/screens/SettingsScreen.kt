package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.storage.RestoreMode
import com.example.ui.components.CreateOrRenameTextDialog
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun SettingsScreen(
    uiState: LibraryUiState,
    themeMode: ThemeMode,
    defaultLocation: String,
    lastImportSummary: String,
    lastBackupTimestamp: String,
    storageInfo: Pair<Int, Long>,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDefaultLocationChanged: (String) -> Unit,
    onImportCsv: () -> Unit,
    onExportCsv: () -> Unit,
    onExportFullBackup: () -> Unit,
    onRestoreBackupRequest: (RestoreMode) -> Unit,
    onAddShelf: (String) -> Unit,
    onRenameShelf: (String, String) -> Unit,
    onDeleteShelf: (String) -> Unit,
    onAddLocation: (String) -> Unit,
    onRenameLocation: (String, String) -> Unit,
    onDeleteLocation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDefaultLocationDialog by remember { mutableStateOf(false) }
    var showRestoreModeDialog by remember { mutableStateOf(false) }
    var showReplaceWarning by remember { mutableStateOf(false) }
    var showLabelManager by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val logoPreview = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_sanchaita_logo)
                    } else null
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.size(56.dp)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_sanchaita_logo,
                            contentDescription = "Sanchaita Home Library logo",
                            placeholder = logoPreview,
                            error = logoPreview,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .padding(2.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "100% Offline • Local SQLite Storage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Appearance / Theme
            item {
                SettingsSectionCard(title = "Appearance", icon = Icons.Outlined.DarkMode) {
                    ThemeMode.entries.forEachIndexed { idx, mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onThemeModeSelected(mode) }
                                .padding(vertical = 8.dp)
                                .testTag("theme_option_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = themeMode == mode,
                                onClick = { onThemeModeSelected(mode) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when (mode) {
                                        ThemeMode.DARK -> "Translucent smoked glass over deep slate & champagne brass"
                                        ThemeMode.LIGHT -> "Luminous frosted glass over pearl ivory & misty sky"
                                        ThemeMode.SYSTEM -> "Matches your Android device appearance"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < ThemeMode.entries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }

            // Library Organization
            item {
                SettingsSectionCard(title = "Organization", icon = Icons.Outlined.AutoStories) {
                    SettingsActionRow(
                        icon = Icons.Outlined.LocationOn,
                        title = "Default Library Location",
                        subtitle = defaultLocation.ifBlank { "Not set" },
                        onClick = { showDefaultLocationDialog = true },
                        testTag = "settings_default_location"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Outlined.AutoStories,
                        title = "Manage Dynamic Shelves & Locations",
                        subtitle = "${uiState.shelves.size} shelf labels • ${uiState.locations.size} locations",
                        onClick = { showLabelManager = true },
                        testTag = "settings_manage_labels"
                    )
                }
            }

            // Data & Backup
            item {
                SettingsSectionCard(title = "CSV & Offline Backup", icon = Icons.Outlined.Backup) {
                    SettingsActionRow(
                        icon = Icons.Outlined.UploadFile,
                        title = "Import Books from CSV",
                        subtitle = "Duplicate-safe import preserving BookShelf labels & metadata",
                        onClick = onImportCsv,
                        testTag = "settings_import_csv"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Outlined.Download,
                        title = "Export Library as CSV",
                        subtitle = "Save all ${uiState.allBooks.size} books to a spreadsheet file",
                        onClick = onExportCsv,
                        testTag = "settings_export_csv"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Outlined.Backup,
                        title = "Create Full Backup (.zip)",
                        subtitle = "Includes books, almirahs, shelves, locations & all cover photos",
                        onClick = onExportFullBackup,
                        testTag = "settings_export_backup"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Outlined.Restore,
                        title = "Restore from Backup (.zip)",
                        subtitle = "Merge new items or replace library from a previous archive",
                        onClick = { showRestoreModeDialog = true },
                        testTag = "settings_restore_backup"
                    )

                    if (lastImportSummary.isNotBlank() || lastBackupTimestamp.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (lastImportSummary.isNotBlank()) {
                                    Text(
                                        text = "Last CSV import: $lastImportSummary",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (lastBackupTimestamp.isNotBlank()) {
                                    Text(
                                        text = "Last ZIP backup: $lastBackupTimestamp",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Local Storage Summary
            item {
                val (photoCount, bytes) = storageInfo
                val mb = bytes / (1024.0 * 1024.0)
                val formattedMb = if (mb < 0.01 && bytes > 0) "< 0.01 MB" else String.format(java.util.Locale.US, "%.2f MB", mb)

                SettingsSectionCard(title = "Local Storage", icon = Icons.Outlined.Storage) {
                    StorageStatRow("Total Books", uiState.allBooks.size.toString())
                    StorageStatRow("Almirahs", uiState.almirahSummaries.size.toString())
                    StorageStatRow("Dynamic Shelf Labels", uiState.shelves.size.toString())
                    StorageStatRow("Local Cover Photos", "$photoCount ($formattedMb)")
                    StorageStatRow("Internet Permission", "None (Disabled)")
                }
            }
        }
    }

    if (showDefaultLocationDialog) {
        CreateOrRenameTextDialog(
            title = "Default Library Location",
            label = "Location Name",
            initialValue = defaultLocation,
            placeholder = "e.g., Main Library",
            supportingText = "Applied automatically when adding new books or importing CSV rows without a Location column.",
            confirmText = "Save",
            onDismiss = { showDefaultLocationDialog = false },
            onConfirm = { newLoc ->
                onDefaultLocationChanged(newLoc)
                showDefaultLocationDialog = false
            }
        )
    }

    if (showRestoreModeDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreModeDialog = false },
            title = { Text("Restore Backup Mode", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose how to restore your Sanchaita Library backup archive (.zip):",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showRestoreModeDialog = false
                            onRestoreBackupRequest(RestoreMode.MERGE)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Merge (Skip Duplicates)")
                    }
                    OutlinedButton(
                        onClick = {
                            showRestoreModeDialog = false
                            showReplaceWarning = true
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Replace Existing Library")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showRestoreModeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showReplaceWarning) {
        AlertDialog(
            onDismissRequest = { showReplaceWarning = false },
            title = { Text("Replace All Data?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "This will permanently replace all ${uiState.allBooks.size} currently stored book(s), almirahs, and shelves with the contents of the selected backup file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReplaceWarning = false
                        onRestoreBackupRequest(RestoreMode.REPLACE)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Select Backup & Replace")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceWarning = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLabelManager) {
        ShelfAndLocationManagerSheet(
            uiState = uiState,
            onAddShelf = onAddShelf,
            onRenameShelf = onRenameShelf,
            onDeleteShelf = onDeleteShelf,
            onAddLocation = onAddLocation,
            onRenameLocation = onRenameLocation,
            onDeleteLocation = onDeleteLocation,
            onDismiss = { showLabelManager = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    GlassCard(
        shape = MaterialTheme.shapes.large,
        cornerRadius = 22.dp,
        elevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val glass = LocalGlassPalette.current
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = glass.pillFill,
            border = BorderStroke(0.75.dp, glass.borderHighlight.copy(alpha = if (glass.isDark) 0.25f else 0.85f)),
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(9.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StorageStatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
