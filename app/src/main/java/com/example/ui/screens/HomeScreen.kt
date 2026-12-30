package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.BookFilter
import com.example.data.local.BookSortOption
import com.example.ui.components.BookGridCard
import com.example.ui.components.EmptyLibraryState
import com.example.ui.components.EmptySearchState
import com.example.ui.components.FilterSortSheet
import com.example.ui.components.glassPanel
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun HomeScreen(
    homeQuery: String,
    uiState: LibraryUiState,
    onQueryChange: (String) -> Unit,
    onSortChange: (BookSortOption) -> Unit,
    onFilterChange: (BookFilter) -> Unit,
    onClearFilters: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
    onAddBook: () -> Unit,
    onImportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val focusManager = LocalFocusManager.current
    var showSortFilterSheet by remember { mutableStateOf(false) }
    var sheetInitialTab by remember { mutableIntStateOf(0) }
    val resultsReady = uiState.homeQuery == homeQuery

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            AnimatedVisibility(
                visible = uiState.allBooks.isNotEmpty(),
                enter = scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                FloatingActionButton(
                    onClick = onAddBook,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 84.dp)
                        .testTag("home_add_book_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add new book"
                    )
                }
            }
        }
    ) { innerPadding ->
        if (uiState.isLoaded && uiState.allBooks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyLibraryState(
                    onImportCsv = onImportCsv,
                    onAddBook = onAddBook
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Pinned header + search bar OUTSIDE LazyVerticalGrid so keyboard focus is never lost
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val logoPreview = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_sanchaita_logo)
                            } else null
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                modifier = Modifier.size(44.dp)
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
                            Column {
                                Text(
                                    text = "Sanchaita",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                val countLabel = if (uiState.filter.isActive || homeQuery.isNotBlank()) {
                                    "${uiState.filteredBooks.size} of ${uiState.allBooks.size} volumes"
                                } else {
                                    "${uiState.allBooks.size} volumes • offline"
                                }
                                Text(
                                    text = countLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    sheetInitialTab = 0
                                    showSortFilterSheet = true
                                },
                                modifier = Modifier.testTag("home_sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapVert,
                                    contentDescription = "Sort books",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            IconButton(
                                onClick = {
                                    sheetInitialTab = 1
                                    showSortFilterSheet = true
                                },
                                modifier = Modifier.testTag("home_filter_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.filter.isActive) {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Text(uiState.filter.activeCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FilterList,
                                        contentDescription = "Filter books",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }

                    // Prominent frosted-glass synchronous search bar pinned above the scrolling grid
                    OutlinedTextField(
                        value = homeQuery,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                "Search title, author, ISBN, shelf, almirah…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (homeQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier.testTag("home_search_clear_button")
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = if (glass.isDark) Color(0x38FFFFFF) else Color(0xCCFFFFFF),
                            unfocusedContainerColor = if (glass.isDark) Color(0x22FFFFFF) else Color(0x99FFFFFF),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = glass.borderHighlight.copy(alpha = if (glass.isDark) 0.35f else 0.9f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            AssistChip(
                                onClick = {
                                    sheetInitialTab = 0
                                    showSortFilterSheet = true
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.SwapVert,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(uiState.sortOption.label) },
                                modifier = Modifier.testTag("home_sort_chip")
                            )
                        }
                        items(uiState.facets.almirahs.take(8), key = { "alm_$it" }) { almirah ->
                            val selected = almirah in uiState.filter.almirahs
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        uiState.filter.almirahs - almirah
                                    } else {
                                        uiState.filter.almirahs + almirah
                                    }
                                    onFilterChange(uiState.filter.copy(almirahs = next))
                                },
                                label = { Text(almirah) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.filter.isActive,
                        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        ActiveFiltersStrip(
                            filter = uiState.filter,
                            onFilterChange = onFilterChange,
                            onClearAll = onClearFilters
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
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
                            bottom = 172.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_books_grid")
                    ) {
                        if (resultsReady && uiState.filteredBooks.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                val subtitle = when {
                                    homeQuery.isNotBlank() && uiState.filter.isActive ->
                                        "No books matched \"${homeQuery.trim()}\" within your active filters."
                                    homeQuery.isNotBlank() ->
                                        "No books matched \"${homeQuery.trim()}\". Try another keyword or partial word."
                                    else ->
                                        "No books matched the active filters."
                                }
                                EmptySearchState(
                                    title = "No Books Found",
                                    subtitle = subtitle,
                                    onClearAction = {
                                        onQueryChange("")
                                        onClearFilters()
                                    },
                                    clearLabel = "Reset View"
                                )
                            }
                        } else {
                            items(
                                items = uiState.filteredBooks,
                                key = { it.id },
                                contentType = { "book_card" }
                            ) { book ->
                                BookGridCard(
                                    book = book,
                                    onClick = { onBookClick(book) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        placementSpec = spring(
                                            dampingRatio = 0.84f,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        fadeOutSpec = spring(stiffness = Spring.StiffnessMedium)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortFilterSheet) {
        FilterSortSheet(
            currentSort = uiState.sortOption,
            currentFilter = uiState.filter,
            facets = uiState.facets,
            initialTab = sheetInitialTab,
            onSortSelected = onSortChange,
            onFilterChanged = onFilterChange,
            onClearFilters = onClearFilters,
            onDismiss = { showSortFilterSheet = false }
        )
    }
}

@Composable
private fun ActiveFiltersStrip(
    filter: BookFilter,
    onFilterChange: (BookFilter) -> Unit,
    onClearAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(shape = MaterialTheme.shapes.small, cornerRadius = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filter.locations.toList(), key = { "fl_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(locations = filter.locations - v)) }
                }
                items(filter.almirahs.toList(), key = { "fa_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(almirahs = filter.almirahs - v)) }
                }
                items(filter.shelves.toList(), key = { "fs_$it" }) { v ->
                    RemovableFilterPill(label = "Shelf $v") { onFilterChange(filter.copy(shelves = filter.shelves - v)) }
                }
                items(filter.authors.toList(), key = { "fau_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(authors = filter.authors - v)) }
                }
                items(filter.genres.toList(), key = { "fg_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(genres = filter.genres - v)) }
                }
                items(filter.languages.toList(), key = { "fla_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(languages = filter.languages - v)) }
                }
                items(filter.formats.toList(), key = { "ff_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(formats = filter.formats - v)) }
                }
                items(filter.publishers.toList(), key = { "fp_$it" }) { v ->
                    RemovableFilterPill(label = v) { onFilterChange(filter.copy(publishers = filter.publishers - v)) }
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            TextButton(
                onClick = onClearAll,
                modifier = Modifier.testTag("home_clear_filters_button")
            ) {
                Text("Clear")
            }
        }
    }
}

@Composable
private fun RemovableFilterPill(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon = {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove $label filter",
                modifier = Modifier.size(16.dp)
            )
        }
    )
}
