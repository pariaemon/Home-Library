package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlmirahEntity
import com.example.data.local.AlmirahSummary
import com.example.data.local.BookEntity
import com.example.data.local.BookFilter
import com.example.data.local.BookSortOption
import com.example.data.local.FilterFacets
import com.example.data.local.LocationEntity
import com.example.data.local.NaturalComparator
import com.example.data.local.SearchNormalizer
import com.example.data.local.ShelfCount
import com.example.data.local.ShelfEntity
import com.example.data.repository.LibraryRepository
import com.example.data.storage.BackupReport
import com.example.data.storage.CsvImportReport
import com.example.data.storage.RestoreMode
import com.example.data.storage.SavedCoverPair
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

data class LibraryUiState(
    val allBooks: List<BookEntity> = emptyList(),
    val filteredBooks: List<BookEntity> = emptyList(),
    val searchResults: List<BookEntity> = emptyList(),
    val locations: List<LocationEntity> = emptyList(),
    val almirahs: List<AlmirahEntity> = emptyList(),
    val shelves: List<ShelfEntity> = emptyList(),
    val almirahSummaries: List<AlmirahSummary> = emptyList(),
    val unassignedBookCount: Int = 0,
    val facets: FilterFacets = FilterFacets(),
    val homeQuery: String = "",
    val searchQuery: String = "",
    val sortOption: BookSortOption = BookSortOption.TITLE_ASC,
    val filter: BookFilter = BookFilter(),
    val isLoaded: Boolean = false
)

class LibraryViewModel(
    private val repository: LibraryRepository
) : ViewModel() {

    private val _homeQuery = MutableStateFlow("")
    val homeQuery: StateFlow<String> = _homeQuery.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(BookSortOption.TITLE_ASC)
    private val _filter = MutableStateFlow(BookFilter())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _csvImportReport = MutableStateFlow<CsvImportReport?>(null)
    val csvImportReport: StateFlow<CsvImportReport?> = _csvImportReport.asStateFlow()

    private val _backupReport = MutableStateFlow<BackupReport?>(null)
    val backupReport: StateFlow<BackupReport?> = _backupReport.asStateFlow()

    private val _storageInfo = MutableStateFlow(Pair(0, 0L))
    val storageInfo: StateFlow<Pair<Int, Long>> = _storageInfo.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val themeMode: StateFlow<ThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

    val defaultLocation: StateFlow<String> = repository.defaultLocation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Main Library")

    val lastImportSummary: StateFlow<String> = repository.lastImportSummary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val lastBackupTimestamp: StateFlow<String> = repository.lastBackupTimestamp
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    // Precompute summaries & filter facets only when DB tables change (never on every keystroke)
    private val libraryBaseFlow = combine(
        repository.allBooks,
        repository.allLocations,
        repository.allAlmirahs,
        repository.allShelves
    ) { books, locations, almirahs, shelves ->
        LibraryBaseBundle(
            books = books,
            locations = locations.sortedWith { a, b -> NaturalComparator.compare(a.name, b.name) },
            almirahs = almirahs.sortedWith { a, b -> NaturalComparator.compare(a.name, b.name) },
            shelves = shelves.sortedWith { a, b -> NaturalComparator.compare(a.label, b.label) },
            almirahSummaries = buildAlmirahSummaries(almirahs, books),
            unassignedBookCount = books.count { it.almirahName.isBlank() },
            facets = buildFacets(books, locations, almirahs, shelves)
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<LibraryUiState> = combine(
        libraryBaseFlow,
        combine(_homeQuery, _searchQuery, _sortOption, _filter) { hq, sq, sort, filt ->
            QueryBundle(hq, sq, sort, filt)
        }
    ) { base, q ->
        val homeTokens = SearchNormalizer.tokenize(q.homeQuery)
        val filtered = sortBooks(
            base.books.filter { book -> q.filter.matches(book) && book.matchesTokens(homeTokens) },
            q.sortOption
        )

        val searchTokens = SearchNormalizer.tokenize(q.searchQuery)
        val searchHits = if (searchTokens.isEmpty()) {
            emptyList()
        } else {
            sortBooks(
                base.books.filter { book -> book.matchesTokens(searchTokens) },
                q.sortOption
            )
        }

        LibraryUiState(
            allBooks = base.books,
            filteredBooks = filtered,
            searchResults = searchHits,
            locations = base.locations,
            almirahs = base.almirahs,
            shelves = base.shelves,
            almirahSummaries = base.almirahSummaries,
            unassignedBookCount = base.unassignedBookCount,
            facets = base.facets,
            homeQuery = q.homeQuery,
            searchQuery = q.searchQuery,
            sortOption = q.sortOption,
            filter = q.filter,
            isLoaded = true
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUiState())

    init {
        refreshStorageInfo()
    }

    fun setHomeQuery(query: String) {
        _homeQuery.value = query
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: BookSortOption) {
        _sortOption.value = option
    }

    fun updateFilter(filter: BookFilter) {
        _filter.value = filter
    }

    fun clearFilters() {
        _filter.value = BookFilter()
    }

    fun toggleLocationFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(locations = cur.locations.toggle(value))
    }

    fun toggleAlmirahFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(almirahs = cur.almirahs.toggle(value))
    }

    fun toggleShelfFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(shelves = cur.shelves.toggle(value))
    }

    fun toggleAuthorFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(authors = cur.authors.toggle(value))
    }

    fun toggleGenreFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(genres = cur.genres.toggle(value))
    }

    fun toggleLanguageFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(languages = cur.languages.toggle(value))
    }

    fun toggleFormatFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(formats = cur.formats.toggle(value))
    }

    fun togglePublisherFilter(value: String) {
        val cur = _filter.value
        _filter.value = cur.copy(publishers = cur.publishers.toggle(value))
    }

    fun saveBook(
        book: BookEntity,
        previousCoverPath: String = "",
        previousThumbPath: String = "",
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val isNew = book.id == 0L
            runCatching {
                repository.saveBook(book, previousCoverPath, previousThumbPath)
            }.onSuccess { id ->
                refreshStorageInfo()
                emitMessage(if (isNew) "Added \"${book.title.trim()}\"" else "Saved changes to \"${book.title.trim()}\"")
                onSaved(id)
            }.onFailure { err ->
                emitMessage("Could not save book: ${err.message ?: "Storage error"}")
            }
        }
    }

    fun deleteBook(book: BookEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.deleteBook(book)
            }.onSuccess {
                refreshStorageInfo()
                emitMessage("Deleted \"${book.title}\"")
                onDeleted()
            }.onFailure { err ->
                emitMessage("Could not delete book: ${err.message ?: "Storage error"}")
            }
        }
    }

    fun bulkAssignAlmirah(
        bookIds: List<Long>,
        almirahName: String,
        newLocation: String? = null,
        newShelf: String? = null,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.bulkAssignAlmirah(bookIds, almirahName, newLocation, newShelf)
                .onSuccess { count ->
                    emitMessage("Moved $count book(s) to \"${almirahName.trim()}\"")
                    onComplete()
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Could not move books")
                }
        }
    }

    suspend fun importCoverPhoto(uri: Uri): SavedCoverPair? {
        return repository.saveCoverPhoto(uri)
    }

    fun createCameraCaptureUri() = repository.coverImageManager.createCameraCaptureUri()

    fun deleteUnsavedCoverPair(fullPath: String, thumbnailPath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCoverPair(fullPath, thumbnailPath)
        }
    }

    fun deleteTempCameraFile(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTempCameraFile(filePath)
        }
    }

    fun showMessage(message: String) {
        emitMessage(message)
    }

    // --- Dynamic Locations ---
    fun addLocation(name: String, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.addLocation(name)
                .onSuccess {
                    emitMessage("Created location \"$it\"")
                    onSuccess(it)
                }
                .onFailure { emitMessage(it.message ?: "Could not add location") }
        }
    }

    fun renameLocation(oldName: String, newName: String) {
        viewModelScope.launch {
            repository.renameLocation(oldName, newName)
                .onSuccess { emitMessage("Renamed location to \"$it\"") }
                .onFailure { emitMessage(it.message ?: "Could not rename location") }
        }
    }

    fun deleteLocation(name: String) {
        viewModelScope.launch {
            repository.deleteLocationIfUnused(name)
                .onSuccess { emitMessage("Deleted location \"$name\"") }
                .onFailure { emitMessage(it.message ?: "Location is still in use") }
        }
    }

    // --- Dynamic Almirahs ---
    fun addAlmirah(name: String, locationName: String, description: String = "", onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.addAlmirah(name, locationName, description)
                .onSuccess {
                    emitMessage("Created \"$it\"")
                    onSuccess(it)
                }
                .onFailure { emitMessage(it.message ?: "Could not add almirah") }
        }
    }

    fun renameAlmirah(almirah: AlmirahEntity, newName: String, newLocation: String, description: String) {
        viewModelScope.launch {
            repository.renameAlmirah(almirah, newName, newLocation, description)
                .onSuccess { emitMessage("Updated \"$it\"") }
                .onFailure { emitMessage(it.message ?: "Could not update almirah") }
        }
    }

    fun deleteAlmirah(almirah: AlmirahEntity) {
        viewModelScope.launch {
            repository.deleteAlmirah(almirah)
            emitMessage("Removed \"${almirah.name}\" (books marked unassigned)")
        }
    }

    // --- Dynamic Shelves ---
    fun addShelf(label: String, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.addShelf(label)
                .onSuccess {
                    emitMessage("Created shelf \"$it\"")
                    onSuccess(it)
                }
                .onFailure { emitMessage(it.message ?: "Could not add shelf") }
        }
    }

    fun renameShelf(oldLabel: String, newLabel: String) {
        viewModelScope.launch {
            repository.renameShelf(oldLabel, newLabel)
                .onSuccess { emitMessage("Renamed shelf to \"$it\"") }
                .onFailure { emitMessage(it.message ?: "Could not rename shelf") }
        }
    }

    fun deleteShelf(label: String) {
        viewModelScope.launch {
            repository.deleteShelfIfUnused(label)
                .onSuccess { emitMessage("Deleted unused shelf \"$label\"") }
                .onFailure { emitMessage(it.message ?: "Shelf is still in use") }
        }
    }

    // --- CSV & Full Backup ---
    fun importCsv(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.importCsvFromUri(uri, defaultLocation = defaultLocation.value)
                    .onSuccess { report ->
                        _csvImportReport.value = report
                        refreshStorageInfo()
                    }
                    .onFailure { err ->
                        emitMessage("CSV import failed: ${err.message ?: "Unknown error"}")
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.exportCsvToUri(uri)
                    .onSuccess { count -> emitMessage("Exported $count books to CSV") }
                    .onFailure { err -> emitMessage("CSV export failed: ${err.message ?: "Unknown error"}") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportFullBackup(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.exportFullBackupToUri(uri)
                    .onSuccess { report -> _backupReport.value = report }
                    .onFailure { err -> emitMessage("Backup failed: ${err.message ?: "Unknown error"}") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreFullBackup(uri: Uri, mode: RestoreMode) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.restoreFullBackupFromUri(uri, mode)
                    .onSuccess { report ->
                        _backupReport.value = report
                        refreshStorageInfo()
                    }
                    .onFailure { err -> emitMessage("Restore failed: ${err.message ?: "Invalid backup archive"}") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun dismissCsvReport() {
        _csvImportReport.value = null
    }

    fun dismissBackupReport() {
        _backupReport.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDefaultLocation(location: String) {
        viewModelScope.launch {
            repository.setDefaultLocation(location)
            emitMessage("Default location updated")
        }
    }

    fun refreshStorageInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repository.coverImageManager.getCoverCount()
            val bytes = repository.coverImageManager.getTotalStorageBytes()
            _storageInfo.value = count to bytes
        }
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private fun Set<String>.toggle(value: String): Set<String> =
        if (value in this) this - value else this + value

    private fun buildAlmirahSummaries(
        almirahs: List<AlmirahEntity>,
        books: List<BookEntity>
    ): List<AlmirahSummary> {
        val booksByAlmirah = books
            .filter { it.almirahName.isNotBlank() }
            .groupBy { it.almirahName.lowercase(Locale.ROOT) }

        val registeredNames = almirahs.map { it.name.lowercase(Locale.ROOT) }.toSet()
        val synthetic = booksByAlmirah.keys
            .filter { it !in registeredNames }
            .map { key ->
                val displayName = booksByAlmirah[key]?.firstOrNull()?.almirahName ?: key
                val safeNegativeId = -(abs(displayName.hashCode().toLong()) + 1L)
                AlmirahEntity(id = safeNegativeId, name = displayName)
            }

        return (almirahs + synthetic)
            .sortedWith { a, b -> NaturalComparator.compare(a.name, b.name) }
            .map { almirah ->
                val inside = booksByAlmirah[almirah.name.lowercase(Locale.ROOT)].orEmpty()
                val shelfCounts = inside
                    .groupBy { it.shelfLabel.ifBlank { "No Shelf" } }
                    .map { (shelf, list) -> ShelfCount(shelfLabel = shelf, bookCount = list.size) }
                    .sortedWith { a, b -> NaturalComparator.compare(a.shelfLabel, b.shelfLabel) }
                AlmirahSummary(
                    almirah = almirah,
                    totalBooks = inside.size,
                    shelfCounts = shelfCounts
                )
            }
    }

    private fun buildFacets(
        books: List<BookEntity>,
        locations: List<LocationEntity>,
        almirahs: List<AlmirahEntity>,
        shelves: List<ShelfEntity>
    ): FilterFacets {
        val allLocations = (locations.map { it.name } + books.map { it.locationName })
            .map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(NaturalComparator)
        val allAlmirahs = (almirahs.map { it.name } + books.map { it.almirahName })
            .map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(NaturalComparator)
        val allShelves = (shelves.map { it.label } + books.map { it.shelfLabel })
            .map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.ROOT) }
            .sortedWith(NaturalComparator)
        val authors = books.map { it.author.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
        val genres = books.flatMap { it.genres.split(',', ';', '/') }
            .map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
        val languages = books.map { it.language.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
        val formats = books.map { it.format.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
        val publishers = books.map { it.publisher.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(String.CASE_INSENSITIVE_ORDER)

        return FilterFacets(
            locations = allLocations,
            almirahs = allAlmirahs,
            shelves = allShelves,
            authors = authors,
            genres = genres,
            languages = languages,
            formats = formats,
            publishers = publishers
        )
    }

    private fun sortBooks(books: List<BookEntity>, option: BookSortOption): List<BookEntity> =
        when (option) {
            BookSortOption.TITLE_ASC -> books.sortedWith { a, b -> NaturalComparator.compare(a.title, b.title) }
            BookSortOption.TITLE_DESC -> books.sortedWith { a, b -> NaturalComparator.compare(b.title, a.title) }
            BookSortOption.AUTHOR_ASC -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.author, b.author) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.AUTHOR_DESC -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(b.author, a.author) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.PUBLISHER -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.publisher, b.publisher) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.GENRE -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.genres, b.genres) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.LANGUAGE -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.language, b.language) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.ISBN -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.isbn, b.isbn) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.ALMIRAH -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.almirahName, b.almirahName) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.shelfLabel, b.shelfLabel) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.SHELF -> books.sortedWith(
                Comparator<BookEntity> { a, b -> NaturalComparator.compare(a.shelfLabel, b.shelfLabel) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.almirahName, b.almirahName) }
                    .thenComparator { a, b -> NaturalComparator.compare(a.title, b.title) }
            )
            BookSortOption.RECENTLY_ADDED -> books.sortedByDescending { it.createdAt }
            BookSortOption.RECENTLY_EDITED -> books.sortedByDescending { it.updatedAt }
        }

    private data class LibraryBaseBundle(
        val books: List<BookEntity>,
        val locations: List<LocationEntity>,
        val almirahs: List<AlmirahEntity>,
        val shelves: List<ShelfEntity>,
        val almirahSummaries: List<AlmirahSummary>,
        val unassignedBookCount: Int,
        val facets: FilterFacets
    )

    private data class QueryBundle(
        val homeQuery: String,
        val searchQuery: String,
        val sortOption: BookSortOption,
        val filter: BookFilter
    )

    class Factory(private val repository: LibraryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository) as T
        }
    }
}
