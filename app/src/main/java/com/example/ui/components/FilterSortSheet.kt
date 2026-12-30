package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BookFilter
import com.example.data.local.BookSortOption
import com.example.data.local.FilterFacets
import com.example.ui.theme.LocalGlassPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSortSheet(
    currentSort: BookSortOption,
    currentFilter: BookFilter,
    facets: FilterFacets,
    initialTab: Int = 0, // 0 = Sort, 1 = Filter
    onSortSelected: (BookSortOption) -> Unit,
    onFilterChanged: (BookFilter) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var facetSearch by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (glass.isDark) Color(0xEC141B26) else Color(0xF0FAFBFD),
        scrimColor = glass.scrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Surface(
                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                shape = RoundedCornerShape(999.dp),
                color = glass.borderHighlight.copy(alpha = if (glass.isDark) 0.55f else 0.9f)
            ) {
                Spacer(modifier = Modifier.width(42.dp).height(4.dp))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            // Header + Clear Filters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sort & Filter",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (currentFilter.isActive) {
                    TextButton(
                        onClick = onClearFilters,
                        modifier = Modifier.testTag("sheet_clear_filters_button")
                    ) {
                        Text("Clear Filters (${currentFilter.activeCount})")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode switcher pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Sort By") },
                    modifier = Modifier.testTag("tab_sort")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = {
                        Text(
                            if (currentFilter.isActive) "Filter (${currentFilter.activeCount})"
                            else "Filter"
                        )
                    },
                    modifier = Modifier.testTag("tab_filter")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BookSortOption.entries.forEach { option ->
                            val isSelected = option == currentSort
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSortSelected(option) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                                } else null,
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("sort_${option.name.lowercase()}")
                            )
                        }
                    }
                } else {
                    val totalFacetCount = facets.locations.size + facets.almirahs.size +
                        facets.shelves.size + facets.authors.size + facets.genres.size +
                        facets.languages.size + facets.formats.size + facets.publishers.size
                    val q = facetSearch.trim()
                    fun List<String>.matching(): List<String> =
                        if (q.isEmpty()) this else filter { it.contains(q, ignoreCase = true) }

                    if (totalFacetCount > 15) {
                        OutlinedTextField(
                            value = facetSearch,
                            onValueChange = { facetSearch = it },
                            placeholder = { Text("Find filter option…") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (facetSearch.isNotEmpty()) {
                                    IconButton(onClick = { facetSearch = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Clear filter search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_facet_search_input")
                        )
                    }

                    val locations = facets.locations.matching()
                    val almirahs = facets.almirahs.matching()
                    val shelves = facets.shelves.matching()
                    val languages = facets.languages.matching()
                    val formats = facets.formats.matching()
                    val genres = facets.genres.matching()
                    val publishers = facets.publishers.matching()
                    val authors = facets.authors.matching()

                    if (locations.isNotEmpty()) {
                        FacetGroup(
                            title = "Location",
                            options = locations,
                            selected = currentFilter.locations,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(locations = currentFilter.locations.toggle(v)))
                            }
                        )
                    }
                    if (almirahs.isNotEmpty()) {
                        FacetGroup(
                            title = "Almirah",
                            options = almirahs,
                            selected = currentFilter.almirahs,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(almirahs = currentFilter.almirahs.toggle(v)))
                            }
                        )
                    }
                    if (shelves.isNotEmpty()) {
                        FacetGroup(
                            title = "Shelf",
                            options = shelves,
                            selected = currentFilter.shelves,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(shelves = currentFilter.shelves.toggle(v)))
                            }
                        )
                    }
                    if (languages.isNotEmpty()) {
                        FacetGroup(
                            title = "Language",
                            options = languages,
                            selected = currentFilter.languages,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(languages = currentFilter.languages.toggle(v)))
                            }
                        )
                    }
                    if (formats.isNotEmpty()) {
                        FacetGroup(
                            title = "Format",
                            options = formats,
                            selected = currentFilter.formats,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(formats = currentFilter.formats.toggle(v)))
                            }
                        )
                    }
                    if (genres.isNotEmpty()) {
                        FacetGroup(
                            title = "Genre",
                            options = genres,
                            selected = currentFilter.genres,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(genres = currentFilter.genres.toggle(v)))
                            }
                        )
                    }
                    if (publishers.isNotEmpty()) {
                        FacetGroup(
                            title = "Publisher",
                            options = publishers,
                            selected = currentFilter.publishers,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(publishers = currentFilter.publishers.toggle(v)))
                            }
                        )
                    }
                    if (authors.isNotEmpty()) {
                        FacetGroup(
                            title = "Author",
                            options = authors,
                            selected = currentFilter.authors,
                            onToggle = { v ->
                                onFilterChanged(currentFilter.copy(authors = currentFilter.authors.toggle(v)))
                            }
                        )
                    }
                    if (totalFacetCount == 0) {
                        Text(
                            text = "Add or import books to unlock dynamic filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (locations.isEmpty() && almirahs.isEmpty() && shelves.isEmpty() &&
                        languages.isEmpty() && formats.isEmpty() && genres.isEmpty() &&
                        publishers.isEmpty() && authors.isEmpty()
                    ) {
                        Text(
                            text = "No filter options match \"$q\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_apply_button")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacetGroup(
    title: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit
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
            options.forEach { option ->
                val isSelected = option in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(option) },
                    label = { Text(option) }
                )
            }
        }
    }
}

private fun Set<String>.toggle(value: String): Set<String> =
    if (value in this) this - value else this + value
