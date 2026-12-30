package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BookEntity
import com.example.data.storage.SavedCoverPair
import com.example.ui.components.BookCoverView
import com.example.ui.components.CreateOrEditAlmirahDialog
import com.example.ui.components.CreateOrRenameTextDialog
import com.example.ui.components.GlassCard
import com.example.ui.viewmodel.LibraryUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookEditorScreen(
    existingBook: BookEntity?,
    uiState: LibraryUiState,
    defaultLocation: String,
    onImportCoverPhoto: suspend (Uri) -> SavedCoverPair?,
    onCreateCameraUri: () -> Pair<Uri, java.io.File>,
    onDeleteUnsavedCover: (fullPath: String, thumbnailPath: String) -> Unit = { _, _ -> },
    onDeleteTempCameraFile: (String) -> Unit = {},
    onPhotoError: (String) -> Unit = {},
    onAddLocation: (String, (String) -> Unit) -> Unit,
    onAddAlmirah: (String, String, String, (String) -> Unit) -> Unit,
    onAddShelf: (String, (String) -> Unit) -> Unit,
    onSave: (BookEntity, previousCoverPath: String, previousThumbPath: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEditing = existingBook != null
    val scope = rememberCoroutineScope()
    val originalCoverPath = existingBook?.coverPath ?: ""
    val originalThumbPath = existingBook?.thumbnailPath ?: ""
    val bookKey = existingBook?.id ?: -1L

    var title by rememberSaveable(bookKey) { mutableStateOf(existingBook?.title ?: "") }
    var author by rememberSaveable(bookKey) { mutableStateOf(existingBook?.author ?: "") }
    var publisher by rememberSaveable(bookKey) { mutableStateOf(existingBook?.publisher ?: "") }
    var volume by rememberSaveable(bookKey) { mutableStateOf(existingBook?.volume ?: "") }
    var series by rememberSaveable(bookKey) { mutableStateOf(existingBook?.series ?: "") }
    var language by rememberSaveable(bookKey) { mutableStateOf(existingBook?.language ?: "") }
    var isbn by rememberSaveable(bookKey) { mutableStateOf(existingBook?.isbn ?: "") }
    var genres by rememberSaveable(bookKey) { mutableStateOf(existingBook?.genres ?: "") }
    var format by rememberSaveable(bookKey) { mutableStateOf(existingBook?.format ?: "") }
    var locationName by rememberSaveable(bookKey) {
        mutableStateOf(existingBook?.locationName ?: defaultLocation)
    }
    var almirahName by rememberSaveable(bookKey) { mutableStateOf(existingBook?.almirahName ?: "") }
    var shelfLabel by rememberSaveable(bookKey) { mutableStateOf(existingBook?.shelfLabel ?: "") }

    var coverPath by rememberSaveable(bookKey) { mutableStateOf(originalCoverPath) }
    var thumbnailPath by rememberSaveable(bookKey) { mutableStateOf(originalThumbPath) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var titleError by rememberSaveable(bookKey) { mutableStateOf(false) }

    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    var showNewLocationDialog by remember { mutableStateOf(false) }
    var showNewAlmirahDialog by remember { mutableStateOf(false) }
    var showNewShelfDialog by remember { mutableStateOf(false) }

    val handleCancel: () -> Unit = {
        if (coverPath.isNotBlank() && coverPath != originalCoverPath) {
            onDeleteUnsavedCover(coverPath, thumbnailPath)
        }
        pendingCameraFilePath?.let { onDeleteTempCameraFile(it) }
        pendingCameraUriString = null
        pendingCameraFilePath = null
        onCancel()
    }

    BackHandler(onBack = handleCancel)

    val applyImportedCover: (SavedCoverPair) -> Unit = { pair ->
        // Delete any previously selected unsaved cover so no orphan image leaks on disk
        if (coverPath.isNotBlank() && coverPath != originalCoverPath && coverPath != pair.fullPath) {
            onDeleteUnsavedCover(coverPath, thumbnailPath)
        }
        coverPath = pair.fullPath
        thumbnailPath = pair.thumbnailPath
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val pair = onImportCoverPhoto(uri)
                if (pair != null) {
                    applyImportedCover(pair)
                } else {
                    onPhotoError("Could not read that image. Please try a different photo.")
                }
                isProcessingPhoto = false
            }
        }
    }

    // Zero-permission system Camera capture via FileProvider
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        val tempFilePath = pendingCameraFilePath
        pendingCameraUriString = null
        pendingCameraFilePath = null
        if (success && uriStr != null) {
            scope.launch {
                isProcessingPhoto = true
                val pair = onImportCoverPhoto(Uri.parse(uriStr))
                tempFilePath?.let { onDeleteTempCameraFile(it) }
                if (pair != null) {
                    applyImportedCover(pair)
                } else {
                    onPhotoError("Could not process captured photo. Please try again.")
                }
                isProcessingPhoto = false
            }
        } else {
            tempFilePath?.let { onDeleteTempCameraFile(it) }
        }
    }

    val performSave = {
        if (isProcessingPhoto) {
            Unit
        } else if (title.trim().isEmpty()) {
            titleError = true
        } else {
            val entity = BookEntity(
                id = existingBook?.id ?: 0L,
                title = title.trim(),
                author = author.trim(),
                publisher = publisher.trim(),
                volume = volume.trim(),
                series = series.trim(),
                language = language.trim(),
                isbn = isbn.trim(),
                genres = genres.trim(),
                format = format.trim(),
                locationName = locationName.trim(),
                almirahName = almirahName.trim(),
                shelfLabel = shelfLabel.trim(),
                coverPath = coverPath,
                thumbnailPath = thumbnailPath,
                createdAt = existingBook?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            onSave(
                entity,
                existingBook?.coverPath ?: "",
                existingBook?.thumbnailPath ?: ""
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isEditing) "Edit Book" else "Add New Book",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleCancel, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = performSave,
                        enabled = !isProcessingPhoto,
                        modifier = Modifier.testTag("editor_save_top_button")
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cover Photo Picker Glass Card
            GlassCard(
                shape = MaterialTheme.shapes.large,
                cornerRadius = 22.dp,
                elevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookCoverView(
                        title = title.ifBlank { "New Book" },
                        author = author,
                        imagePath = thumbnailPath.ifBlank { coverPath },
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(0.72f),
                        shape = RoundedCornerShape(10.dp),
                        compact = true
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isProcessingPhoto) "Processing photo…" else "Book Cover Photo",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Stored offline in compressed local storage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isProcessingPhoto,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_pick_gallery_button")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    val (uri, file) = onCreateCameraUri()
                                    pendingCameraUriString = uri.toString()
                                    pendingCameraFilePath = file.absolutePath
                                    cameraLauncher.launch(uri)
                                },
                                enabled = !isProcessingPhoto,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_take_photo_button")
                            ) {
                                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Camera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (coverPath.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    if (coverPath != originalCoverPath) {
                                        onDeleteUnsavedCover(coverPath, thumbnailPath)
                                    }
                                    coverPath = ""
                                    thumbnailPath = ""
                                },
                                modifier = Modifier.testTag("editor_remove_photo_button")
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Remove Photo", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Core Book Metadata
            SectionHeading("Book Information")

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (titleError && it.isNotBlank()) titleError = false
                },
                label = { Text("Title *") },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text("Please enter a book title") }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )

            OutlinedTextField(
                value = author,
                onValueChange = { author = it },
                label = { Text("Author") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_author_input")
            )

            OutlinedTextField(
                value = publisher,
                onValueChange = { publisher = it },
                label = { Text("Publisher") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = series,
                    onValueChange = { series = it },
                    label = { Text("Series") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = volume,
                    onValueChange = { volume = it },
                    label = { Text("Volume") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = language,
                    onValueChange = { language = it },
                    label = { Text("Language") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = format,
                    onValueChange = { format = it },
                    label = { Text("Format") },
                    placeholder = { Text("Hardcover") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = isbn,
                onValueChange = { isbn = it },
                label = { Text("ISBN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = genres,
                onValueChange = { genres = it },
                label = { Text("Genre(s)") },
                placeholder = { Text("e.g., Poetry, Classic, History") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Dynamic Physical Location Section
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeading("Physical Location (Location → Almirah → Shelf)")

            DynamicDropdownSelector(
                label = "Location",
                value = locationName,
                options = uiState.facets.locations,
                onSelected = { locationName = it },
                onCreateNew = { showNewLocationDialog = true },
                createLabel = "New Location",
                testTag = "editor_location_field"
            )

            DynamicDropdownSelector(
                label = "Almirah Number",
                value = almirahName,
                options = uiState.facets.almirahs,
                onSelected = { almirahName = it },
                onCreateNew = { showNewAlmirahDialog = true },
                createLabel = "New Almirah",
                testTag = "editor_almirah_field"
            )

            DynamicDropdownSelector(
                label = "Shelf Number / Label",
                value = shelfLabel,
                options = uiState.facets.shelves,
                onSelected = { shelfLabel = it },
                onCreateNew = { showNewShelfDialog = true },
                createLabel = "New Shelf",
                testTag = "editor_shelf_field"
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = performSave,
                enabled = !isProcessingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("editor_save_button")
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isEditing) "Save Changes" else "Add Book to Library")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showNewLocationDialog) {
        CreateOrRenameTextDialog(
            title = "New Location",
            label = "Location Name",
            placeholder = "e.g., Main Library",
            confirmText = "Add",
            onDismiss = { showNewLocationDialog = false },
            onConfirm = { newLoc ->
                onAddLocation(newLoc) { created -> locationName = created }
                showNewLocationDialog = false
            }
        )
    }

    if (showNewAlmirahDialog) {
        CreateOrEditAlmirahDialog(
            title = "New Almirah",
            initialLocation = locationName.ifBlank { defaultLocation },
            availableLocations = uiState.facets.locations,
            confirmText = "Create",
            onDismiss = { showNewAlmirahDialog = false },
            onConfirm = { name, loc, desc ->
                onAddAlmirah(name, loc, desc) { created ->
                    almirahName = created
                    if (loc.isNotBlank()) locationName = loc
                }
                showNewAlmirahDialog = false
            }
        )
    }

    if (showNewShelfDialog) {
        CreateOrRenameTextDialog(
            title = "Create Shelf Label",
            label = "Shelf Label",
            placeholder = "e.g., Q5, Q6, Q7, Top",
            supportingText = "Shelf labels are stored dynamically and can be reused across any almirah.",
            confirmText = "Create",
            onDismiss = { showNewShelfDialog = false },
            onConfirm = { label ->
                onAddShelf(label) { created -> shelfLabel = created }
                showNewShelfDialog = false
            }
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DynamicDropdownSelector(
    label: String,
    value: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    onCreateNew: () -> Unit,
    createLabel: String,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { onSelected(it) },
                label = { Text(label) },
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
                    .testTag(testTag)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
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
                            Text(createLabel, color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        expanded = false
                        onCreateNew()
                    }
                )
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onSelected(option)
                            expanded = false
                        }
                    )
                }
            }
        }

        Surface(
            onClick = onCreateNew,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .size(52.dp)
                .testTag("${testTag}_add_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = createLabel,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}
