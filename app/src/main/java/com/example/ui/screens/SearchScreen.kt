package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.local.BookEntity
import com.example.ui.components.BookGridCard
import com.example.ui.components.EmptySearchState
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.viewmodel.LibraryUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    searchQuery: String,
    uiState: LibraryUiState,
    onQueryChange: (String) -> Unit,
    onBookClick: (BookEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val focusManager = LocalFocusManager.current
    val hasActiveQuery = searchQuery.isNotBlank()
    val resultsReady = uiState.searchQuery == searchQuery

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Pinned search header OUTSIDE LazyVerticalGrid so IME focus is never dropped
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Global Search",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Matches title, author, publisher, ISBN, genre, language, series, location, almirah, and shelf simultaneously.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Type any keyword or multiple words…") },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.testTag("global_search_clear_button")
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
                        .testTag("global_search_input")
                )

                if (hasActiveQuery && resultsReady) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.searchResults.size} matching volume(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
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
                        top = 6.dp,
                        bottom = 112.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("global_search_results_grid")
                ) {
                    if (!hasActiveQuery) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                if (uiState.facets.almirahs.isNotEmpty()) {
                                    QuickJumpGroup("Almirahs", uiState.facets.almirahs.take(10), onQueryChange)
                                }
                                if (uiState.facets.shelves.isNotEmpty()) {
                                    QuickJumpGroup("Shelves", uiState.facets.shelves.take(12), onQueryChange)
                                }
                                if (uiState.facets.languages.isNotEmpty()) {
                                    QuickJumpGroup("Languages", uiState.facets.languages.take(10), onQueryChange)
                                }
                                if (uiState.facets.genres.isNotEmpty()) {
                                    QuickJumpGroup("Genres", uiState.facets.genres.take(12), onQueryChange)
                                }
                                if (uiState.facets.authors.isNotEmpty()) {
                                    QuickJumpGroup("Authors", uiState.facets.authors.take(12), onQueryChange)
                                }
                                if (uiState.allBooks.isEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    EmptySearchState(
                                        title = "Library Is Empty",
                                        subtitle = "Import your CSV or add books on the Home tab to search instantly across every field."
                                    )
                                }
                            }
                        }
                    } else if (resultsReady && uiState.searchResults.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptySearchState(
                                title = "No Matching Books",
                                subtitle = "No book matched \"${searchQuery.trim()}\". Try a partial word, author, ISBN, almirah, or shelf label.",
                                onClearAction = { onQueryChange("") },
                                clearLabel = "Clear Search"
                            )
                        }
                    } else {
                        items(
                            items = uiState.searchResults,
                            key = { it.id },
                            contentType = { "search_book_card" }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickJumpGroup(
    title: String,
    items: List<String>,
    onPick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                AssistChip(
                    onClick = { onPick(item) },
                    label = { Text(item) }
                )
            }
        }
    }
}
