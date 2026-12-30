package com.example.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BookEntity
import com.example.data.storage.RestoreMode
import com.example.ui.components.BackupReportDialog
import com.example.ui.components.BookDetailSheet
import com.example.ui.components.BulkAssignAlmirahDialog
import com.example.ui.components.CsvImportReportDialog
import com.example.ui.components.GlassAmbientBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassFloatingBottomNav
import com.example.ui.screens.AlmirahsScreen
import com.example.ui.screens.BookEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.viewmodel.LibraryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LibraryDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    ALMIRAHS("almirahs", "Almirahs", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    SEARCH("search", "Search", Icons.Filled.Search, Icons.Outlined.Search),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun LibraryRootApp(
    viewModel: LibraryViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val homeQuery by viewModel.homeQuery.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val defaultLocation by viewModel.defaultLocation.collectAsStateWithLifecycle()
    val lastImportSummary by viewModel.lastImportSummary.collectAsStateWithLifecycle()
    val lastBackupTimestamp by viewModel.lastBackupTimestamp.collectAsStateWithLifecycle()
    val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val csvReport by viewModel.csvImportReport.collectAsStateWithLifecycle()
    val backupReport by viewModel.backupReport.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentDestination by rememberSaveable { mutableStateOf(LibraryDestination.HOME) }
    var selectedBookForDetail by remember { mutableStateOf<BookEntity?>(null) }
    var isEditingBook by remember { mutableStateOf(false) }
    var editingBookTarget by remember { mutableStateOf<BookEntity?>(null) }
    var pendingRestoreMode by remember { mutableStateOf(RestoreMode.MERGE) }
    var bulkAssignBookIds by remember { mutableStateOf<List<Long>?>(null) }

    // Keep detail sheet reactive to edits and auto-dismiss if the book was deleted/replaced
    val liveDetailBook = selectedBookForDetail?.let { sel ->
        uiState.allBooks.find { it.id == sel.id }
    }
    LaunchedEffect(uiState.isLoaded, selectedBookForDetail, liveDetailBook) {
        if (uiState.isLoaded && selectedBookForDetail != null && liveDetailBook == null) {
            selectedBookForDetail = null
        }
    }

    // SAF Launchers (100% offline, zero storage permissions needed)
    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCsv(uri)
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsv(uri)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportFullBackup(uri)
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFullBackup(uri, pendingRestoreMode)
        }
    }

    val launchCsvImport = {
        csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
    }
    val launchCsvExport = {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        csvExportLauncher.launch("sanchaita_library_$stamp.csv")
    }
    val launchBackupExport = {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        backupExportLauncher.launch("sanchaita_backup_$stamp.zip")
    }
    val launchBackupRestore: (RestoreMode) -> Unit = { mode ->
        pendingRestoreMode = mode
        backupRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
    }

    val glass = LocalGlassPalette.current

    GlassAmbientBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isEditingBook) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    BookEditorScreen(
                    existingBook = editingBookTarget,
                    uiState = uiState,
                    defaultLocation = defaultLocation,
                    onImportCoverPhoto = { uri -> viewModel.importCoverPhoto(uri) },
                    onCreateCameraUri = { viewModel.createCameraCaptureUri() },
                    onDeleteUnsavedCover = viewModel::deleteUnsavedCoverPair,
                    onDeleteTempCameraFile = viewModel::deleteTempCameraFile,
                    onPhotoError = viewModel::showMessage,
                    onAddLocation = { name, cb -> viewModel.addLocation(name, cb) },
                    onAddAlmirah = { name, loc, desc, cb -> viewModel.addAlmirah(name, loc, desc, cb) },
                    onAddShelf = { label, cb -> viewModel.addShelf(label, cb) },
                    onSave = { book, prevCover, prevThumb ->
                        viewModel.saveBook(book, prevCover, prevThumb) { savedId ->
                            isEditingBook = false
                            editingBookTarget = null
                            if (selectedBookForDetail?.id == savedId) {
                                selectedBookForDetail = book.copy(id = savedId)
                            }
                        }
                    },
                    onCancel = {
                        isEditingBook = false
                        editingBookTarget = null
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    snackbarHost = {
                        Box(
                            modifier = Modifier.padding(
                                bottom = if (useNavigationRail) 12.dp else 88.dp
                            )
                        ) {
                            SnackbarHost(snackbarHostState)
                        }
                    },
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        ) {
                            if (useNavigationRail) {
                                NavigationRail(
                                    containerColor = if (glass.isDark) Color(0x99121822) else Color(0xB8FFFFFF),
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                ) {
                                    LibraryDestination.entries.forEach { dest ->
                                        val selected = currentDestination == dest
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentDestination = dest },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            },
                                            label = { Text(dest.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = glass.pillSelectedFill,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("rail_${dest.route}")
                                        )
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = currentDestination,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    val slideIn = slideInHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = 0.88f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) { fullWidth ->
                                        if (forward) fullWidth / 10 else -fullWidth / 10
                                    }
                                    val slideOut = slideOutHorizontally(
                                        animationSpec = tween(220)
                                    ) { fullWidth ->
                                        if (forward) -fullWidth / 14 else fullWidth / 14
                                    }
                                    (fadeIn(tween(260)) + slideIn + scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = tween(260)
                                    )) togetherWith (fadeOut(tween(180)) + slideOut)
                                },
                                label = "main_tab_transition",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) { destination ->
                                when (destination) {
                                    LibraryDestination.HOME -> HomeScreen(
                                        homeQuery = homeQuery,
                                        uiState = uiState,
                                        onQueryChange = viewModel::setHomeQuery,
                                        onSortChange = viewModel::setSortOption,
                                        onFilterChange = viewModel::updateFilter,
                                        onClearFilters = viewModel::clearFilters,
                                        onBookClick = { selectedBookForDetail = it },
                                        onAddBook = {
                                            editingBookTarget = null
                                            isEditingBook = true
                                        },
                                        onImportCsv = launchCsvImport
                                    )

                                LibraryDestination.ALMIRAHS -> AlmirahsScreen(
                                    uiState = uiState,
                                    defaultLocation = defaultLocation,
                                    onBookClick = { selectedBookForDetail = it },
                                    onAddAlmirah = { name, loc, desc ->
                                        viewModel.addAlmirah(name, loc, desc)
                                    },
                                    onRenameAlmirah = viewModel::renameAlmirah,
                                    onDeleteAlmirah = viewModel::deleteAlmirah,
                                    onAddShelf = { label -> viewModel.addShelf(label) },
                                    onRenameShelf = viewModel::renameShelf,
                                    onDeleteShelf = viewModel::deleteShelf,
                                    onAddLocation = { name -> viewModel.addLocation(name) },
                                    onRenameLocation = viewModel::renameLocation,
                                    onDeleteLocation = viewModel::deleteLocation,
                                    onBulkAssignAlmirah = { ids, almirahName, newLoc, newShelf ->
                                        viewModel.bulkAssignAlmirah(ids, almirahName, newLoc, newShelf)
                                    }
                                )

                                LibraryDestination.SEARCH -> SearchScreen(
                                    searchQuery = searchQuery,
                                    uiState = uiState,
                                    onQueryChange = viewModel::setSearchQuery,
                                    onBookClick = { selectedBookForDetail = it }
                                )

                                LibraryDestination.SETTINGS -> SettingsScreen(
                                    uiState = uiState,
                                    themeMode = themeMode,
                                    defaultLocation = defaultLocation,
                                    lastImportSummary = lastImportSummary,
                                    lastBackupTimestamp = lastBackupTimestamp,
                                    storageInfo = storageInfo,
                                    onThemeModeSelected = viewModel::setThemeMode,
                                    onDefaultLocationChanged = viewModel::setDefaultLocation,
                                    onImportCsv = launchCsvImport,
                                    onExportCsv = launchCsvExport,
                                    onExportFullBackup = launchBackupExport,
                                    onRestoreBackupRequest = launchBackupRestore,
                                    onAddShelf = { label -> viewModel.addShelf(label) },
                                    onRenameShelf = viewModel::renameShelf,
                                    onDeleteShelf = viewModel::deleteShelf,
                                    onAddLocation = { name -> viewModel.addLocation(name) },
                                    onRenameLocation = viewModel::renameLocation,
                                    onDeleteLocation = viewModel::deleteLocation
                                )
                            }
                        }
                        }

                        if (!useNavigationRail) {
                            GlassFloatingBottomNav(
                                currentDestination = currentDestination,
                                onSelect = { currentDestination = it },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }

        // Expandable Book Detail Sheet
        if (!isEditingBook && liveDetailBook != null) {
            BookDetailSheet(
                book = liveDetailBook,
                onDismiss = { selectedBookForDetail = null },
                onEdit = { book ->
                    selectedBookForDetail = null
                    editingBookTarget = book
                    isEditingBook = true
                },
                onDelete = { book ->
                    viewModel.deleteBook(book) {
                        selectedBookForDetail = null
                    }
                }
            )
        }

        // Frosted Glass Busy Overlay during CSV import / ZIP backup / restore
        androidx.compose.animation.AnimatedVisibility(
            visible = isBusy,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.scrim),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    cornerRadius = 22.dp,
                    shape = RoundedCornerShape(22.dp),
                    strong = true,
                    elevation = 16.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = "Processing locally…",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
    }

    csvReport?.let { report ->
        CsvImportReportDialog(
            report = report,
            onDismiss = viewModel::dismissCsvReport,
            onAssignAlmirah = { ids ->
                viewModel.dismissCsvReport()
                bulkAssignBookIds = ids
            }
        )
    }

    bulkAssignBookIds?.takeIf { it.isNotEmpty() }?.let { ids ->
        BulkAssignAlmirahDialog(
            bookCount = ids.size,
            availableAlmirahs = uiState.facets.almirahs,
            availableLocations = uiState.facets.locations,
            availableShelves = uiState.facets.shelves,
            defaultLocation = defaultLocation,
            subtitle = "Move all ${ids.size} newly imported CSV book(s) to an almirah. Existing BookShelf labels stay preserved unless you choose to change them.",
            onDismiss = { bulkAssignBookIds = null },
            onConfirm = { almirahName, newLoc, newShelf ->
                viewModel.bulkAssignAlmirah(ids, almirahName, newLoc, newShelf)
                bulkAssignBookIds = null
            }
        )
    }

    backupReport?.let { report ->
        BackupReportDialog(
            report = report,
            onDismiss = viewModel::dismissBackupReport
        )
    }
}
