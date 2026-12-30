package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    // --- Books ---
    @Query("SELECT * FROM books ORDER BY title COLLATE NOCASE ASC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY id ASC")
    suspend fun getAllBooksOnce(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    fun observeBookById(id: Long): Flow<BookEntity?>

    @Query("SELECT COUNT(*) FROM books")
    fun observeBookCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<BookEntity>): List<Long>

    @Update
    suspend fun updateBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteBookById(id: Long)

    @Query("DELETE FROM books")
    suspend fun deleteAllBooks()

    @Query("UPDATE books SET almirahName = :almirahName, updatedAt = :updatedAt WHERE id IN (:bookIds)")
    suspend fun updateAlmirahForBookIds(bookIds: List<Long>, almirahName: String, updatedAt: Long)

    @Query("UPDATE books SET almirahName = :almirahName, locationName = :locationName, updatedAt = :updatedAt WHERE id IN (:bookIds)")
    suspend fun updateAlmirahAndLocationForBookIds(
        bookIds: List<Long>,
        almirahName: String,
        locationName: String,
        updatedAt: Long
    )

    @Query("UPDATE books SET almirahName = :almirahName, shelfLabel = :shelfLabel, updatedAt = :updatedAt WHERE id IN (:bookIds)")
    suspend fun updateAlmirahAndShelfForBookIds(
        bookIds: List<Long>,
        almirahName: String,
        shelfLabel: String,
        updatedAt: Long
    )

    @Query("UPDATE books SET almirahName = :almirahName, locationName = :locationName, shelfLabel = :shelfLabel, updatedAt = :updatedAt WHERE id IN (:bookIds)")
    suspend fun updateAlmirahLocationAndShelfForBookIds(
        bookIds: List<Long>,
        almirahName: String,
        locationName: String,
        shelfLabel: String,
        updatedAt: Long
    )

    // --- Locations ---
    @Query("SELECT * FROM locations ORDER BY name COLLATE NOCASE ASC")
    fun observeLocations(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllLocationsOnce(): List<LocationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLocation(location: LocationEntity): Long

    @Query("SELECT * FROM locations WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findLocationByName(name: String): LocationEntity?

    @Query("UPDATE locations SET name = :newName WHERE LOWER(name) = LOWER(:oldName)")
    suspend fun updateLocationName(oldName: String, newName: String)

    @Query("UPDATE books SET locationName = :newName WHERE LOWER(locationName) = LOWER(:oldName)")
    suspend fun updateBooksLocation(oldName: String, newName: String)

    @Query("UPDATE almirahs SET locationName = :newName WHERE LOWER(locationName) = LOWER(:oldName)")
    suspend fun updateAlmirahsLocation(oldName: String, newName: String)

    @Query("SELECT COUNT(*) FROM books WHERE LOWER(locationName) = LOWER(:name)")
    suspend fun countBooksInLocation(name: String): Int

    @Query("DELETE FROM locations WHERE LOWER(name) = LOWER(:name)")
    suspend fun deleteLocationByName(name: String)

    @Query("DELETE FROM locations")
    suspend fun deleteAllLocations()

    @Transaction
    suspend fun renameLocationAtomically(oldName: String, newName: String) {
        updateLocationName(oldName, newName)
        updateBooksLocation(oldName, newName)
        updateAlmirahsLocation(oldName, newName)
    }

    // --- Almirahs ---
    @Query("SELECT * FROM almirahs ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAlmirahs(): Flow<List<AlmirahEntity>>

    @Query("SELECT * FROM almirahs ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAllAlmirahsOnce(): List<AlmirahEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlmirah(almirah: AlmirahEntity): Long

    @Update
    suspend fun updateAlmirah(almirah: AlmirahEntity)

    @Query("SELECT * FROM almirahs WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findAlmirahByName(name: String): AlmirahEntity?

    @Query("UPDATE almirahs SET name = :newName, locationName = :newLocation, description = :description WHERE id = :id")
    suspend fun updateAlmirahFields(id: Long, newName: String, newLocation: String, description: String)

    @Query("UPDATE books SET almirahName = :newName WHERE LOWER(almirahName) = LOWER(:oldName)")
    suspend fun updateBooksAlmirah(oldName: String, newName: String)

    @Query("UPDATE books SET almirahName = '' WHERE LOWER(almirahName) = LOWER(:name)")
    suspend fun clearBooksAlmirah(name: String)

    @Query("DELETE FROM almirahs WHERE id = :id")
    suspend fun deleteAlmirahById(id: Long)

    @Query("DELETE FROM almirahs")
    suspend fun deleteAllAlmirahs()

    @Transaction
    suspend fun renameAlmirahAtomically(almirahId: Long, oldName: String, newName: String, newLocation: String, description: String) {
        if (newLocation.isNotBlank()) {
            insertLocation(LocationEntity(name = newLocation.trim()))
        }
        val trimmedName = newName.trim()
        updateAlmirahFields(almirahId, trimmedName, newLocation.trim(), description.trim())
        if (oldName != trimmedName) {
            updateBooksAlmirah(oldName, trimmedName)
        }
    }

    @Transaction
    suspend fun deleteAlmirahAndUnassignBooks(almirah: AlmirahEntity) {
        clearBooksAlmirah(almirah.name)
        deleteAlmirahById(almirah.id)
    }

    // --- Shelves ---
    @Query("SELECT * FROM shelves ORDER BY label COLLATE NOCASE ASC")
    fun observeShelves(): Flow<List<ShelfEntity>>

    @Query("SELECT * FROM shelves ORDER BY label COLLATE NOCASE ASC")
    suspend fun getAllShelvesOnce(): List<ShelfEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShelf(shelf: ShelfEntity): Long

    @Query("SELECT * FROM shelves WHERE LOWER(label) = LOWER(:label) LIMIT 1")
    suspend fun findShelfByLabel(label: String): ShelfEntity?

    @Query("UPDATE shelves SET label = :newLabel WHERE LOWER(label) = LOWER(:oldLabel)")
    suspend fun updateShelfLabel(oldLabel: String, newLabel: String)

    @Query("UPDATE books SET shelfLabel = :newLabel WHERE LOWER(shelfLabel) = LOWER(:oldLabel)")
    suspend fun updateBooksShelf(oldLabel: String, newLabel: String)

    @Query("SELECT COUNT(*) FROM books WHERE LOWER(shelfLabel) = LOWER(:label)")
    suspend fun countBooksOnShelf(label: String): Int

    @Query("DELETE FROM shelves WHERE LOWER(label) = LOWER(:label)")
    suspend fun deleteShelfByLabel(label: String)

    @Query("DELETE FROM shelves")
    suspend fun deleteAllShelves()

    @Transaction
    suspend fun renameShelfAtomically(oldLabel: String, newLabel: String) {
        updateShelfLabel(oldLabel, newLabel.trim())
        updateBooksShelf(oldLabel, newLabel.trim())
    }

    @Transaction
    suspend fun replaceEntireLibrary(
        locations: List<LocationEntity>,
        almirahs: List<AlmirahEntity>,
        shelves: List<ShelfEntity>,
        books: List<BookEntity>
    ) {
        deleteAllBooks()
        deleteAllAlmirahs()
        deleteAllShelves()
        deleteAllLocations()
        locations.forEach { insertLocation(it) }
        almirahs.forEach { insertAlmirah(it) }
        shelves.forEach { insertShelf(it) }
        if (books.isNotEmpty()) {
            insertBooks(books)
        }
    }
}
