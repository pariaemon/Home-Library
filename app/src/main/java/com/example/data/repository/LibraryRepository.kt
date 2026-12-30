package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AlmirahEntity
import com.example.data.local.BookEntity
import com.example.data.local.LibraryDao
import com.example.data.local.LocationEntity
import com.example.data.local.ShelfEntity
import com.example.data.preferences.ThemePreferences
import com.example.data.storage.BackupManager
import com.example.data.storage.BackupReport
import com.example.data.storage.CoverImageManager
import com.example.data.storage.CsvEngine
import com.example.data.storage.CsvImportReport
import com.example.data.storage.RestoreMode
import com.example.data.storage.SavedCoverPair
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LibraryRepository(
    private val context: Context,
    private val dao: LibraryDao,
    val coverImageManager: CoverImageManager,
    val themePreferences: ThemePreferences
) {
    val allBooks: Flow<List<BookEntity>> = dao.observeAllBooks()
    val allLocations: Flow<List<LocationEntity>> = dao.observeLocations()
    val allAlmirahs: Flow<List<AlmirahEntity>> = dao.observeAlmirahs()
    val allShelves: Flow<List<ShelfEntity>> = dao.observeShelves()
    val bookCount: Flow<Int> = dao.observeBookCount()
    val themeMode: Flow<ThemeMode> = themePreferences.themeMode
    val defaultLocation: Flow<String> = themePreferences.defaultLocation
    val lastImportSummary: Flow<String> = themePreferences.lastImportSummary
    val lastBackupTimestamp: Flow<String> = themePreferences.lastBackupTimestamp

    suspend fun getBookById(id: Long): BookEntity? = dao.getBookById(id)

    suspend fun saveBook(book: BookEntity, previousCoverPath: String = "", previousThumbPath: String = ""): Long {
        val now = System.currentTimeMillis()
        ensurePhysicalRegistry(book.locationName, book.almirahName, book.shelfLabel)

        val cleaned = book.copy(
            title = book.title.trim(),
            author = book.author.trim(),
            publisher = book.publisher.trim(),
            volume = book.volume.trim(),
            series = book.series.trim(),
            language = book.language.trim(),
            isbn = book.isbn.trim(),
            genres = book.genres.trim(),
            format = book.format.trim(),
            locationName = book.locationName.trim(),
            almirahName = book.almirahName.trim(),
            shelfLabel = book.shelfLabel.trim(),
            updatedAt = now,
            createdAt = if (book.id == 0L) now else book.createdAt
        )

        val id = if (cleaned.id == 0L) {
            dao.insertBook(cleaned)
        } else {
            dao.updateBook(cleaned)
            cleaned.id
        }

        // Remove superseded image files after DB write succeeds
        if (previousCoverPath.isNotBlank() && previousCoverPath != cleaned.coverPath) {
            coverImageManager.deleteCoverPair(previousCoverPath, previousThumbPath)
        }
        return id
    }

    suspend fun deleteBook(book: BookEntity) {
        dao.deleteBook(book)
        coverImageManager.deleteCoverPair(book.coverPath, book.thumbnailPath)
    }

    suspend fun saveCoverPhoto(uri: Uri): SavedCoverPair? = coverImageManager.saveCoverFromUri(uri)

    fun deleteCoverPair(fullPath: String, thumbnailPath: String) {
        coverImageManager.deleteCoverPair(fullPath, thumbnailPath)
    }

    fun deleteTempCameraFile(filePath: String) {
        coverImageManager.deleteTempCameraFile(filePath)
    }

    // --- Dynamic Locations ---
    suspend fun addLocation(name: String): Result<String> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Location name cannot be empty"))
        if (dao.findLocationByName(trimmed) != null) {
            return Result.failure(IllegalArgumentException("Location \"$trimmed\" already exists"))
        }
        dao.insertLocation(LocationEntity(name = trimmed))
        return Result.success(trimmed)
    }

    suspend fun renameLocation(oldName: String, newName: String): Result<String> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Location name cannot be empty"))
        if (!oldName.equals(trimmed, ignoreCase = true) && dao.findLocationByName(trimmed) != null) {
            return Result.failure(IllegalArgumentException("Location \"$trimmed\" already exists"))
        }
        dao.renameLocationAtomically(oldName, trimmed)
        return Result.success(trimmed)
    }

    suspend fun deleteLocationIfUnused(name: String): Result<Unit> {
        val count = dao.countBooksInLocation(name)
        if (count > 0) {
            return Result.failure(IllegalStateException("Cannot delete \"$name\" because $count book(s) use it."))
        }
        dao.deleteLocationByName(name)
        return Result.success(Unit)
    }

    // --- Dynamic Almirahs ---
    suspend fun addAlmirah(name: String, locationName: String, description: String = ""): Result<String> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Almirah name cannot be empty"))
        if (dao.findAlmirahByName(trimmed) != null) {
            return Result.failure(IllegalArgumentException("\"$trimmed\" already exists"))
        }
        val loc = locationName.trim()
        if (loc.isNotEmpty()) {
            dao.insertLocation(LocationEntity(name = loc))
        }
        val existingCount = dao.getAllAlmirahsOnce().size
        dao.insertAlmirah(
            AlmirahEntity(
                name = trimmed,
                locationName = loc,
                description = description.trim(),
                sortOrder = existingCount
            )
        )
        return Result.success(trimmed)
    }

    suspend fun renameAlmirah(
        almirah: AlmirahEntity,
        newName: String,
        newLocation: String,
        description: String
    ): Result<String> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Almirah name cannot be empty"))
        val existing = dao.findAlmirahByName(trimmed)
        if (existing != null && existing.id != almirah.id) {
            return Result.failure(IllegalArgumentException("\"$trimmed\" already exists"))
        }
        dao.renameAlmirahAtomically(almirah.id, almirah.name, trimmed, newLocation, description)
        return Result.success(trimmed)
    }

    suspend fun deleteAlmirah(almirah: AlmirahEntity) {
        dao.deleteAlmirahAndUnassignBooks(almirah)
    }

    // --- Dynamic Shelves ---
    suspend fun addShelf(label: String): Result<String> {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Shelf label cannot be empty"))
        if (dao.findShelfByLabel(trimmed) != null) {
            return Result.failure(IllegalArgumentException("Shelf \"$trimmed\" already exists"))
        }
        dao.insertShelf(ShelfEntity(label = trimmed))
        return Result.success(trimmed)
    }

    suspend fun renameShelf(oldLabel: String, newLabel: String): Result<String> {
        val trimmed = newLabel.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Shelf label cannot be empty"))
        if (!oldLabel.equals(trimmed, ignoreCase = true) && dao.findShelfByLabel(trimmed) != null) {
            return Result.failure(IllegalArgumentException("Shelf \"$trimmed\" already exists"))
        }
        dao.renameShelfAtomically(oldLabel, trimmed)
        return Result.success(trimmed)
    }

    suspend fun deleteShelfIfUnused(label: String): Result<Unit> {
        val count = dao.countBooksOnShelf(label)
        if (count > 0) {
            return Result.failure(IllegalStateException("Cannot delete shelf \"$label\" because $count book(s) use it."))
        }
        dao.deleteShelfByLabel(label)
        return Result.success(Unit)
    }

    private suspend fun ensurePhysicalRegistry(locationName: String, almirahName: String, shelfLabel: String) {
        val loc = locationName.trim()
        val alm = almirahName.trim()
        val shelf = shelfLabel.trim()
        if (loc.isNotEmpty() && dao.findLocationByName(loc) == null) {
            dao.insertLocation(LocationEntity(name = loc))
        }
        if (alm.isNotEmpty() && dao.findAlmirahByName(alm) == null) {
            val nextOrder = dao.getAllAlmirahsOnce().size
            dao.insertAlmirah(AlmirahEntity(name = alm, locationName = loc, sortOrder = nextOrder))
        }
        if (shelf.isNotEmpty() && dao.findShelfByLabel(shelf) == null) {
            dao.insertShelf(ShelfEntity(label = shelf))
        }
    }

    /**
     * Bulk-updates the almirah (and optionally location / shelf) for any number of books,
     * chunking IDs in batches of 500 to stay safely below SQLite's bind-parameter limit.
     */
    suspend fun bulkAssignAlmirah(
        bookIds: List<Long>,
        almirahName: String,
        newLocation: String? = null,
        newShelf: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedAlmirah = almirahName.trim()
            if (trimmedAlmirah.isEmpty()) {
                throw IllegalArgumentException("Please enter or select an almirah name")
            }
            if (bookIds.isEmpty()) return@runCatching 0

            val loc = newLocation?.trim()?.takeIf { it.isNotEmpty() }
            val shelf = newShelf?.trim()?.takeIf { it.isNotEmpty() }

            ensurePhysicalRegistry(
                locationName = loc.orEmpty(),
                almirahName = trimmedAlmirah,
                shelfLabel = shelf.orEmpty()
            )

            val now = System.currentTimeMillis()
            bookIds.distinct().chunked(500).forEach { chunk ->
                when {
                    loc != null && shelf != null -> dao.updateAlmirahLocationAndShelfForBookIds(
                        chunk, trimmedAlmirah, loc, shelf, now
                    )
                    loc != null -> dao.updateAlmirahAndLocationForBookIds(
                        chunk, trimmedAlmirah, loc, now
                    )
                    shelf != null -> dao.updateAlmirahAndShelfForBookIds(
                        chunk, trimmedAlmirah, shelf, now
                    )
                    else -> dao.updateAlmirahForBookIds(chunk, trimmedAlmirah, now)
                }
            }
            bookIds.distinct().size
        }
    }

    // --- CSV Import & Export ---
    suspend fun importCsvFromUri(uri: Uri, defaultLocation: String): Result<CsvImportReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: throw IllegalStateException("Could not open selected CSV file")
                importCsvText(rawText, defaultLocation)
            }
        }

    suspend fun importCsvText(rawCsv: String, defaultLocation: String): CsvImportReport =
        withContext(Dispatchers.IO) {
            val parseResult = CsvEngine.parseBooks(rawCsv, defaultLocation = defaultLocation)
            val existingKeys = dao.getAllBooksOnce().map { it.duplicateKey() }.toMutableSet()
            val toInsert = mutableListOf<BookEntity>()
            var duplicateCount = 0

            val existingShelves = dao.getAllShelvesOnce().map { it.label.lowercase(Locale.ROOT) }.toMutableSet()
            val existingAlmirahs = dao.getAllAlmirahsOnce().map { it.name.lowercase(Locale.ROOT) }.toMutableSet()
            val existingLocations = dao.getAllLocationsOnce().map { it.name.lowercase(Locale.ROOT) }.toMutableSet()

            var newShelves = 0
            var newAlmirahs = 0
            var nextAlmirahOrder = existingAlmirahs.size

            parseResult.books.forEach { book ->
                val key = book.duplicateKey()
                if (key in existingKeys) {
                    duplicateCount++
                } else {
                    existingKeys.add(key)
                    toInsert.add(book)

                    val loc = book.locationName.trim()
                    if (loc.isNotEmpty() && existingLocations.add(loc.lowercase(Locale.ROOT))) {
                        dao.insertLocation(LocationEntity(name = loc))
                    }
                    val alm = book.almirahName.trim()
                    if (alm.isNotEmpty() && existingAlmirahs.add(alm.lowercase(Locale.ROOT))) {
                        dao.insertAlmirah(
                            AlmirahEntity(
                                name = alm,
                                locationName = loc,
                                sortOrder = nextAlmirahOrder++
                            )
                        )
                        newAlmirahs++
                    }
                    val shelf = book.shelfLabel.trim()
                    if (shelf.isNotEmpty() && existingShelves.add(shelf.lowercase(Locale.ROOT))) {
                        dao.insertShelf(ShelfEntity(label = shelf))
                        newShelves++
                    }
                }
            }

            val insertedIds = if (toInsert.isNotEmpty()) {
                dao.insertBooks(toInsert)
            } else {
                emptyList()
            }

            val timestamp = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date())
            val summary = "$timestamp: ${toInsert.size} imported, $duplicateCount duplicates skipped, ${parseResult.rejectedRows.size} rejected"
            themePreferences.setLastImportSummary(summary)

            CsvImportReport(
                totalRows = parseResult.totalDataRows,
                importedCount = toInsert.size,
                duplicateCount = duplicateCount,
                rejectedRows = parseResult.rejectedRows,
                newShelvesCreated = newShelves,
                newAlmirahsCreated = newAlmirahs,
                importedBookIds = insertedIds
            )
        }

    suspend fun exportCsvToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val books = dao.getAllBooksOnce()
            val csv = CsvEngine.exportBooksToCsv(books)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not write to selected file")
            books.size
        }
    }

    // --- Full ZIP Backup & Restore ---
    suspend fun exportFullBackupToUri(uri: Uri): Result<BackupReport> = withContext(Dispatchers.IO) {
        runCatching {
            val locations = dao.getAllLocationsOnce()
            val almirahs = dao.getAllAlmirahsOnce()
            val shelves = dao.getAllShelvesOnce()
            val books = dao.getAllBooksOnce()

            val report = context.contentResolver.openOutputStream(uri)?.use { out ->
                BackupManager.writeFullBackupZip(out, locations, almirahs, shelves, books)
            } ?: throw IllegalStateException("Could not create backup file")

            val stamp = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date())
            themePreferences.setLastBackupTimestamp(stamp)
            report
        }
    }

    suspend fun restoreFullBackupFromUri(uri: Uri, mode: RestoreMode): Result<BackupReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = context.contentResolver.openInputStream(uri)?.use { input ->
                    BackupManager.readFullBackupZip(input, coverImageManager)
                } ?: throw IllegalStateException("Could not open selected backup file")

                if (mode == RestoreMode.REPLACE) {
                    val previousBooks = dao.getAllBooksOnce()
                    val retainedCovers = payload.books.mapNotNull { it.coverPath.takeIf(String::isNotBlank) }.toSet()
                    val retainedThumbs = payload.books.mapNotNull { it.thumbnailPath.takeIf(String::isNotBlank) }.toSet()

                    dao.replaceEntireLibrary(
                        locations = payload.locations,
                        almirahs = payload.almirahs,
                        shelves = payload.shelves,
                        books = payload.books
                    )

                    previousBooks.forEach { old ->
                        val coverToDelete = old.coverPath.takeIf { it.isNotBlank() && it !in retainedCovers }.orEmpty()
                        val thumbToDelete = old.thumbnailPath.takeIf { it.isNotBlank() && it !in retainedThumbs }.orEmpty()
                        if (coverToDelete.isNotEmpty() || thumbToDelete.isNotEmpty()) {
                            coverImageManager.deleteCoverPair(coverToDelete, thumbToDelete)
                        }
                    }

                    BackupReport(
                        booksCount = payload.books.size,
                        almirahsCount = payload.almirahs.size,
                        shelvesCount = payload.shelves.size,
                        photosCount = payload.photosRestored,
                        message = "Replaced library with ${payload.books.size} books, ${payload.almirahs.size} almirahs, ${payload.shelves.size} shelves, and ${payload.photosRestored} photos."
                    )
                } else {
                    payload.locations.forEach { dao.insertLocation(it) }
                    payload.almirahs.forEach { dao.insertAlmirah(it) }
                    payload.shelves.forEach { dao.insertShelf(it) }

                    val existingKeys = dao.getAllBooksOnce().map { it.duplicateKey() }.toMutableSet()
                    val newBooks = mutableListOf<BookEntity>()
                    val skippedBooks = mutableListOf<BookEntity>()
                    payload.books.forEach { book ->
                        val key = book.duplicateKey()
                        if (key in existingKeys) {
                            skippedBooks.add(book)
                        } else {
                            existingKeys.add(key)
                            newBooks.add(book)
                        }
                    }

                    val keptCovers = newBooks.mapNotNull { it.coverPath.takeIf(String::isNotBlank) }.toSet()
                    val keptThumbs = newBooks.mapNotNull { it.thumbnailPath.takeIf(String::isNotBlank) }.toSet()
                    skippedBooks.forEach { skipped ->
                        val coverToDelete = skipped.coverPath.takeIf { it.isNotBlank() && it !in keptCovers }.orEmpty()
                        val thumbToDelete = skipped.thumbnailPath.takeIf { it.isNotBlank() && it !in keptThumbs }.orEmpty()
                        if (coverToDelete.isNotEmpty() || thumbToDelete.isNotEmpty()) {
                            coverImageManager.deleteCoverPair(coverToDelete, thumbToDelete)
                        }
                    }

                    if (newBooks.isNotEmpty()) {
                        dao.insertBooks(newBooks)
                    }
                    val skipped = skippedBooks.size
                    val mergedPhotos = keptCovers.size
                    BackupReport(
                        booksCount = newBooks.size,
                        almirahsCount = payload.almirahs.size,
                        shelvesCount = payload.shelves.size,
                        photosCount = mergedPhotos,
                        message = "Merged ${newBooks.size} new books ($skipped duplicates skipped) and restored $mergedPhotos cover photos."
                    )
                }
            }
        }

    suspend fun setThemeMode(mode: ThemeMode) = themePreferences.setThemeMode(mode)

    suspend fun setDefaultLocation(location: String) {
        val trimmed = location.trim()
        if (trimmed.isNotEmpty()) {
            addLocation(trimmed)
        }
        themePreferences.setDefaultLocation(trimmed)
    }
}
