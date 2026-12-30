package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AlmirahEntity
import com.example.data.local.AlmirahSummary
import com.example.data.local.BookEntity
import com.example.data.local.NaturalComparator
import com.example.ui.components.BookGridCard
import com.example.ui.components.BulkAssignAlmirahDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CreateOrEditAlmirahDialog
import com.example.ui.components.CreateOrRenameTextDialog
import com.example.ui.components.EmptyAlmirahsState
import com.example.ui.components.EmptySearchState
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.viewmodel.LibraryUiState

private const val UNASSIGNED_KEY = "__UNASSIGNED__"

@Composable
fun AlmirahsScreen(
    uiState: LibraryUiState,
    defaultLocation: String,
    onBookClick: (BookEntity) -> Unit,
    onAddAlmirah: (name: String, location: String, description: String) -> Unit,
    onRenameAlmirah: (AlmirahEntity, String, String, String) -> Unit,
    onDeleteAlmirah: (AlmirahEntity) -> Unit,
    onAddShelf: (String) -> Unit,
    onRenameShelf: (String, String) -> Unit,
    onDeleteShelf: (String) -> Unit,
    onAddLocation: (String) -> Unit,
    onRenameLocation: (String, String) -> Unit,
    onDeleteLocation: (String) -> Unit,
    onBulkAssignAlmirah: (bookIds: List<Long>, almirahName: String, newLocation: String?, newShelf: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedAlmirahKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateAlmirah by remember { mutableStateOf(false) }
    var editingAlmirah by remember { mutableStateOf<AlmirahEntity?>(null) }
    var deletingAlmirah by remember { mutableStateOf<AlmirahEntity?>(null) }
    var showShelfManager by remember { mutableStateOf(false) }
    var bulkAssignIds by remember { mutableStateOf<List<Long>?>(null) }

    BackHandler(enabled = selectedAlmirahKey != null) {
        selectedAlmirahKey = null
    }

    AnimatedContent(
        targetState = selectedAlmirahKey,
        transitionSpec = {
            val enteringDetail = targetState != null && initialState == null
            val slideIn = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            ) { width -> if (enteringDetail) width / 8 else -width / 8 }
            val slideOut = slideOutHorizontally(tween(200)) { width ->
                if (enteringDetail) -width / 10 else width / 10
            }
            (fadeIn(tween(240)) + slideIn) togetherWith (fadeOut(tween(180)) + slideOut)
        },
        label = "almirah_transition",
        modifier = modifier.fillMaxSize()
    ) { activeKey ->
        if (activeKey == null) {
            AlmirahOverviewContent(
                uiState = uiState,
                onSelectAlmirah = { selectedAlmirahKey = it },
                onCreateAlmirah = { showCreateAlmirah = true },
                onManageShelves = { showShelfManager = true },
                onEditAlmirah = { editingAlmirah = it },
                onDeleteAlmirah = { deletingAlmirah = it },
                onBulkAssignUnassigned = {
                    bulkAssignIds = uiState.allBooks.filter { it.almirahName.isBlank() }.map { it.id }
                }
            )
        } else {
            val isUnassigned = activeKey == UNASSIGNED_KEY
            val summary = if (isUnassigned) null else uiState.almirahSummaries.find {
                it.almirah.name.equals(activeKey, ignoreCase = true)
            }
            val booksInside = if (isUnassigned) {
                uiState.allBooks.filter { it.almirahName.isBlank() }
            } else {
                uiState.allBooks.filter { it.almirahName.equals(activeKey, ignoreCase = true) }
            }.sortedWith { a, b -> NaturalComparator.compare(a.title, b.title) }

            AlmirahDetailContent(
                title = if (isUnassigned) "Unassigned Books" else summary?.almirah?.name ?: activeKey,
                subtitle = if (isUnassigned) {
                    "Books without an almirah yet — select books or assign all at once"
                } else {
                    listOfNotNull(
                        summary?.almirah?.locationName?.takeIf { it.isNotBlank() },
                        summary?.almirah?.description?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { "Physical bookcase" }
                },
                books = booksInside,
                onBack = { selectedAlmirahKey = null },
                onBookClick = onBookClick,
                onBulkMoveBooks = { ids -> bulkAssignIds = ids },
                onEditAlmirah = summary?.almirah?.takeIf { it.id > 0 }?.let { alm -> { editingAlmirah = alm } },
                onDeleteAlmirah = summary?.almirah?.takeIf { it.id > 0 }?.let { alm -> { deletingAlmirah = alm } }
            )
        }
    }

    if (showCreateAlmirah) {
        CreateOrEditAlmirahDialog(
            title = "New Almirah",
            initialLocation = defaultLocation,
            availableLocations = uiState.facets.locations,
            confirmText = "Create",
            onDismiss = { showCreateAlmirah = false },
            onConfirm = { name, location, desc ->
                onAddAlmirah(name, location, desc)
                showCreateAlmirah = false
            }
        )
    }

    editingAlmirah?.let { alm ->
        CreateOrEditAlmirahDialog(
            title = "Edit Almirah",
            initialName = alm.name,
            initialLocation = alm.locationName,
            initialDescription = alm.description,
            availableLocations = uiState.facets.locations,
            confirmText = "Update",
            onDismiss = { editingAlmirah = null },
            onConfirm = { name, location, desc ->
                val oldKey = alm.name
                onRenameAlmirah(alm, name, location, desc)
                if (selectedAlmirahKey.equals(oldKey, ignoreCase = true)) {
                    selectedAlmirahKey = name
                }
                editingAlmirah = null
            }
        )
    }

    deletingAlmirah?.let { alm ->
        val count = uiState.almirahSummaries.find { it.almirah.name.equals(alm.name, ignoreCase = true) }?.totalBooks ?: 0
        ConfirmDeleteDialog(
            title = "Delete \"${alm.name}\"?",
            message = if (count > 0) {
                "This almirah currently holds $count book(s). Deleting it will keep all your books safely and mark their almirah as Unassigned."
            } else {
                "Remove empty almirah \"${alm.name}\" from your library?"
            },
            confirmLabel = "Delete Almirah",
            onDismiss = { deletingAlmirah = null },
            onConfirm = {
                onDeleteAlmirah(alm)
                if (selectedAlmirahKey.equals(alm.name, ignoreCase = true)) {
                    selectedAlmirahKey = null
                }
                deletingAlmirah = null
            }
        )
    }

    if (showShelfManager) {
        ShelfAndLocationManagerSheet(
            uiState = uiState,
            onAddShelf = onAddShelf,
            onRenameShelf = onRenameShelf,
            onDeleteShelf = onDeleteShelf,
            onAddLocation = onAddLocation,
            onRenameLocation = onRenameLocation,
            onDeleteLocation = onDeleteLocation,
            onDismiss = { showShelfManager = false }
        )
    }

    bulkAssignIds?.takeIf { it.isNotEmpty() }?.let { ids ->
        BulkAssignAlmirahDialog(
            bookCount = ids.size,
            availableAlmirahs = uiState.facets.almirahs,
            availableLocations = uiState.facets.locations,
            availableShelves = uiState.facets.shelves,
            defaultLocation = defaultLocation,
            onDismiss = { bulkAssignIds = null },
            onConfirm = { almirahName, newLoc, newShelf ->
                onBulkAssignAlmirah(ids, almirahName, newLoc, newShelf)
                bulkAssignIds = null
            }
        )
    }
}

@Composable
private fun AlmirahOverviewContent(
    uiState: LibraryUiState,
    onSelectAlmirah: (String) -> Unit,
    onCreateAlmirah: () -> Unit,
    onManageShelves: () -> Unit,
    onEditAlmirah: (AlmirahEntity) -> Unit,
    onDeleteAlmirah: (AlmirahEntity) -> Unit,
    onBulkAssignUnassigned: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_almirah_banner)
    } else null

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateAlmirah,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 84.dp)
                    .testTag("add_almirah_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add new almirah")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 172.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Architectural walnut header banner
            item {
                val bannerGlass = LocalGlassPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Transparent)
                ) {
                    AsyncImage(
                        model = R.drawable.img_almirah_banner,
                        contentDescription = "Dark walnut library shelving",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xD914100D),
                                        Color(0x9914100D),
                                        Color(0x6614100D)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Physical Locations",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD9B67C)
                            )
                            Text(
                                text = "Almirahs",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color(0xFFF3ECE0)
                            )
                        }
                        Text(
                            text = "${uiState.almirahSummaries.size} almirahs • ${uiState.facets.shelves.size} shelf labels • ${uiState.allBooks.size} books",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFE4D5BC)
                        )
                    }
                }
            }

            // Quick actions bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateAlmirah,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("almirahs_new_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Almirah")
                    }
                    OutlinedButton(
                        onClick = onManageShelves,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manage_shelves_button")
                    ) {
                        Icon(Icons.Outlined.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shelves")
                    }
                }
            }

            if (uiState.almirahSummaries.isEmpty() && uiState.unassignedBookCount == 0) {
                item {
                    EmptyAlmirahsState(onAddAlmirah = onCreateAlmirah)
                }
            } else {
                items(
                    items = uiState.almirahSummaries,
                    key = { "alm_${it.almirah.name.lowercase(Locale.ROOT)}" }
                ) { summary ->
                    AlmirahCard(
                        summary = summary,
                        onClick = { onSelectAlmirah(summary.almirah.name) },
                        onEdit = if (summary.almirah.id > 0) {
                            { onEditAlmirah(summary.almirah) }
                        } else null,
                        onDelete = if (summary.almirah.id > 0) {
                            { onDeleteAlmirah(summary.almirah) }
                        } else null,
                        modifier = Modifier.animateItem(
                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            placementSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                        )
                    )
                }

                if (uiState.unassignedBookCount > 0) {
                    item {
                        UnassignedBooksCard(
                            count = uiState.unassignedBookCount,
                            shelfLabels = uiState.allBooks
                                .filter { it.almirahName.isBlank() }
                                .groupBy { it.shelfLabel.ifBlank { "No Shelf" } }
                                .map { it.key to it.value.size }
                                .sortedWith { a, b -> NaturalComparator.compare(a.first, b.first) },
                            onClick = { onSelectAlmirah(UNASSIGNED_KEY) },
                            onAssignAll = onBulkAssignUnassigned
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlmirahCard(
    summary: AlmirahSummary,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    GlassCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        cornerRadius = 22.dp,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("almirah_card_${summary.almirah.name}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.almirah.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val meta = listOfNotNull(
                        summary.almirah.locationName.takeIf { it.isNotBlank() },
                        "${summary.totalBooks} book(s)"
                    ).joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (onEdit != null || onDelete != null) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Almirah options")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            onEdit?.let { edit ->
                                DropdownMenuItem(
                                    text = { Text("Rename / Edit") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        edit()
                                    }
                                )
                            }
                            onDelete?.let { del ->
                                DropdownMenuItem(
                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        del()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (summary.shelfCounts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    summary.shelfCounts.forEach { sc ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "${sc.shelfLabel}: ${sc.bookCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "No books placed in this almirah yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnassignedBooksCard(
    count: Int,
    shelfLabels: List<Pair<String, Int>>,
    onClick: () -> Unit,
    onAssignAll: () -> Unit
) {
    GlassCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        cornerRadius = 22.dp,
        elevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unassigned_books_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Unassigned Almirah",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count book(s) need an almirah assignment. Assign all at once or open to move by shelf.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (shelfLabels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    shelfLabels.forEach { (shelf, n) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "$shelf: $n",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAssignAll,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("unassigned_bulk_assign_button")
                ) {
                    Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Assign Almirah")
                }
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Browse")
                }
            }
        }
    }
}

@Composable
private fun AlmirahDetailContent(
    title: String,
    subtitle: String,
    books: List<BookEntity>,
    onBack: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
    onBulkMoveBooks: (List<Long>) -> Unit,
    onEditAlmirah: (() -> Unit)?,
    onDeleteAlmirah: (() -> Unit)?
) {
    var selectedShelf by rememberSaveable(title) { mutableStateOf<String?>(null) }
    var selectionMode by remember(title) { mutableStateOf(false) }
    var selectedIds by remember(title) { mutableStateOf<Set<Long>>(emptySet()) }

    val shelves = remember(books) {
        books
            .groupBy { it.shelfLabel.ifBlank { "No Shelf" } }
            .map { it.key to it.value.size }
            .sortedWith { a, b -> NaturalComparator.compare(a.first, b.first) }
    }

    LaunchedEffect(shelves) {
        if (selectedShelf != null && shelves.none { it.first == selectedShelf }) {
            selectedShelf = null
        }
    }

    val displayedBooks = remember(books, selectedShelf) {
        if (selectedShelf == null) books
        else books.filter { it.shelfLabel.ifBlank { "No Shelf" } == selectedShelf }
    }

    val visibleSelectedIds = remember(selectedIds, displayedBooks) {
        val visibleSet = displayedBooks.map { it.id }.toSet()
        selectedIds.intersect(visibleSet)
    }

    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    val glass = LocalGlassPalette.current
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (selectionMode) {
                Surface(
                    color = if (glass.isDark) Color(0xEB151D28) else Color(0xF0FFFFFF),
                    border = BorderStroke(0.75.dp, glass.borderHighlight.copy(alpha = if (glass.isDark) 0.35f else 0.9f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 86.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${visibleSelectedIds.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (selectedShelf != null) "Shelf: $selectedShelf" else "All shelves",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                val toMove = visibleSelectedIds.toList()
                                onBulkMoveBooks(toMove)
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                            enabled = visibleSelectedIds.isNotEmpty(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bulk_move_selected_button")
                        ) {
                            Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Move")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val columnCount = when {
                maxWidth >= 900.dp -> 4
                maxWidth >= 620.dp -> 3
                else -> 2
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 112.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (selectionMode) {
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    } else {
                                        onBack()
                                    }
                                },
                                modifier = Modifier.testTag("almirah_back_button")
                            ) {
                                Icon(
                                    if (selectionMode) Icons.Outlined.Close else Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = if (selectionMode) "Cancel selection" else "Back to almirahs"
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selectionMode) "Select Books" else title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = if (selectionMode) {
                                        "Tap books to include or tap Select All"
                                    } else subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selectionMode) {
                                val allVisibleSelected = displayedBooks.isNotEmpty() &&
                                    visibleSelectedIds.size == displayedBooks.size
                                TextButton(
                                    onClick = {
                                        selectedIds = if (allVisibleSelected) {
                                            emptySet()
                                        } else {
                                            displayedBooks.map { it.id }.toSet()
                                        }
                                    },
                                    modifier = Modifier.testTag("select_all_books_button")
                                ) {
                                    Text(if (allVisibleSelected) "Clear" else "Select All")
                                }
                            } else {
                                if (displayedBooks.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            selectionMode = true
                                            selectedIds = emptySet()
                                        },
                                        modifier = Modifier.testTag("toggle_select_books_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Checklist,
                                            contentDescription = "Select books to move in bulk"
                                        )
                                    }
                                }
                                onEditAlmirah?.let { edit ->
                                    IconButton(onClick = edit) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit almirah")
                                    }
                                }
                                onDeleteAlmirah?.let { del ->
                                    IconButton(onClick = del) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete almirah",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        if (!selectionMode && displayedBooks.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    onBulkMoveBooks(displayedBooks.map { it.id })
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("move_all_visible_button")
                            ) {
                                Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (selectedShelf != null) {
                                        "Move All ${displayedBooks.size} on \"$selectedShelf\""
                                    } else {
                                        "Move All ${displayedBooks.size} Books to Almirah"
                                    }
                                )
                            }
                        }

                        if (shelves.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedShelf == null,
                                        onClick = { selectedShelf = null },
                                        label = { Text("All (${books.size})") }
                                    )
                                }
                                items(shelves, key = { it.first }) { (shelf, count) ->
                                    FilterChip(
                                        selected = selectedShelf == shelf,
                                        onClick = {
                                            selectedShelf = if (selectedShelf == shelf) null else shelf
                                        },
                                        label = { Text("$shelf ($count)") }
                                    )
                                }
                            }
                        }
                    }
                }

                if (displayedBooks.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptySearchState(
                            title = "No Books Here",
                            subtitle = "Add a book or edit an existing book to move it onto this shelf."
                        )
                    }
                } else {
                    items(displayedBooks, key = { it.id }) { book ->
                        val isSelected = book.id in selectedIds
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                placementSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                            )
                        ) {
                            BookGridCard(
                                book = book,
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSelected) selectedIds - book.id else selectedIds + book.id
                                    } else {
                                        onBookClick(book)
                                    }
                                }
                            )
                            if (selectionMode) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(14.dp)
                                        .size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfAndLocationManagerSheet(
    uiState: LibraryUiState,
    onAddShelf: (String) -> Unit,
    onRenameShelf: (String, String) -> Unit,
    onDeleteShelf: (String) -> Unit,
    onAddLocation: (String) -> Unit,
    onRenameLocation: (String, String) -> Unit,
    onDeleteLocation: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableStateOf(0) } // 0 = Shelves, 1 = Locations
    var showAddShelf by remember { mutableStateOf(false) }
    var renamingShelf by remember { mutableStateOf<String?>(null) }
    var showAddLocation by remember { mutableStateOf(false) }
    var renamingLocation by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (glass.isDark) Color(0xEC141B26) else Color(0xF0FAFBFD),
        scrimColor = glass.scrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dynamic Labels", style = MaterialTheme.typography.headlineSmall)
                TextButton(
                    onClick = { if (tab == 0) showAddShelf = true else showAddLocation = true },
                    modifier = Modifier.testTag("manager_add_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (tab == 0) "New Shelf" else "New Location")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("Shelves (${uiState.shelves.size})") }
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("Locations (${uiState.locations.size})") }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (tab == 0) {
                val countsByShelf = remember(uiState.allBooks) {
                    uiState.allBooks.groupingBy { it.shelfLabel.lowercase(Locale.ROOT) }.eachCount()
                }
                if (uiState.shelves.isEmpty()) {
                    Text(
                        "No dynamic shelf labels yet. Create labels like Q1, Q5, Q8, Top, or Reference.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(uiState.shelves, key = { it.id }) { shelf ->
                            val usedCount = countsByShelf[shelf.label.lowercase(Locale.ROOT)] ?: 0
                            ManagedLabelRow(
                                icon = Icons.Outlined.AutoStories,
                                title = shelf.label,
                                subtitle = "$usedCount book(s) • reusable across all almirahs",
                                canDelete = usedCount == 0,
                                onRename = { renamingShelf = shelf.label },
                                onDelete = { onDeleteShelf(shelf.label) }
                            )
                        }
                    }
                }
            } else {
                val countsByLoc = remember(uiState.allBooks) {
                    uiState.allBooks.groupingBy { it.locationName.lowercase(Locale.ROOT) }.eachCount()
                }
                if (uiState.locations.isEmpty()) {
                    Text(
                        "No library locations yet. Add locations like Main Library, Study Room, or Bedroom Shelf.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(uiState.locations, key = { it.id }) { loc ->
                            val usedCount = countsByLoc[loc.name.lowercase(Locale.ROOT)] ?: 0
                            ManagedLabelRow(
                                icon = Icons.Outlined.LocationOn,
                                title = loc.name,
                                subtitle = "$usedCount book(s)",
                                canDelete = usedCount == 0,
                                onRename = { renamingLocation = loc.name },
                                onDelete = { onDeleteLocation(loc.name) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddShelf) {
        CreateOrRenameTextDialog(
            title = "Create Shelf Label",
            label = "Shelf Label",
            placeholder = "e.g., Q5, Q6, Top Shelf",
            supportingText = "Shelf labels can be reused across any almirah.",
            confirmText = "Create",
            onDismiss = { showAddShelf = false },
            onConfirm = { label ->
                onAddShelf(label)
                showAddShelf = false
            }
        )
    }

    renamingShelf?.let { oldLabel ->
        CreateOrRenameTextDialog(
            title = "Rename Shelf \"$oldLabel\"",
            label = "New Shelf Label",
            initialValue = oldLabel,
            supportingText = "Updates every book assigned to this shelf.",
            confirmText = "Rename",
            onDismiss = { renamingShelf = null },
            onConfirm = { newLabel ->
                onRenameShelf(oldLabel, newLabel)
                renamingShelf = null
            }
        )
    }

    if (showAddLocation) {
        CreateOrRenameTextDialog(
            title = "Add Location",
            label = "Location Name",
            placeholder = "e.g., Main Library, Upstairs Study",
            confirmText = "Add",
            onDismiss = { showAddLocation = false },
            onConfirm = { name ->
                onAddLocation(name)
                showAddLocation = false
            }
        )
    }

    renamingLocation?.let { oldName ->
        CreateOrRenameTextDialog(
            title = "Rename Location",
            label = "New Location Name",
            initialValue = oldName,
            supportingText = "Updates every almirah and book at this location.",
            confirmText = "Rename",
            onDismiss = { renamingLocation = null },
            onConfirm = { newName ->
                onRenameLocation(oldName, newName)
                renamingLocation = null
            }
        )
    }
}

@Composable
private fun ManagedLabelRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    canDelete: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Outlined.Edit, contentDescription = "Rename $title")
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete unused $title",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
