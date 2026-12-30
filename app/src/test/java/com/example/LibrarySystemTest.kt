package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlmirahEntity
import com.example.data.local.BookEntity
import com.example.data.local.LibraryDatabase
import com.example.data.local.LocationEntity
import com.example.data.local.NaturalComparator
import com.example.data.local.SearchNormalizer
import com.example.data.local.ShelfEntity
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.LibraryRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.CoverImageManager
import com.example.data.storage.CsvEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibrarySystemTest {

    private lateinit var context: Context
    private lateinit var db: LibraryDatabase
    private lateinit var repository: LibraryRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LibraryRepository(
            context = context,
            dao = db.libraryDao(),
            coverImageManager = CoverImageManager(context),
            themePreferences = ThemePreferences(context)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `csv import parses 263 books handles dynamic shelves rejects bad rows and prevents duplicates`() = runTest {
        val sb = StringBuilder()
        sb.append("\uFEFFTitle,Author,Publisher,Volume,Series,Language,ISBN,Genres,Format,BookShelf\r\n")
        for (i in 1..263) {
            val shelf = when {
                i % 10 == 0 -> "Q7"
                i % 7 == 0 -> "Reference"
                i % 3 == 0 -> "Q${(i % 6) + 1}"
                else -> ""
            }
            val title = if (i == 5) "\"Sanchaita, Collected Works\"" else "Book Title $i"
            sb.append("$title,Author $i,Publisher $i,${if (i % 4 == 0) "2" else ""},Series A,Bengali,978000000${String.format("%04d", i)},Poetry,Hardcover,$shelf\r\n")
        }
        // Add one malformed row missing Title
        sb.append(",Orphan Author,Pub,,,English,,Essay,Paperback,Q1\r\n")

        val report1 = repository.importCsvText(sb.toString(), defaultLocation = "Main Library")
        assertEquals(264, report1.totalRows)
        assertEquals(263, report1.importedCount)
        assertEquals(0, report1.duplicateCount)
        assertEquals(1, report1.rejectedRows.size)
        assertEquals(263, repository.allBooks.first().size)

        // Verify quoted comma preserved and dynamic shelves created
        val allBooks = repository.allBooks.first()
        assertTrue(allBooks.any { it.title == "Sanchaita, Collected Works" })
        val shelfLabels = repository.allShelves.first().map { it.label }.toSet()
        assertTrue("Q7" in shelfLabels)
        assertTrue("Reference" in shelfLabels)

        // Re-importing same CSV should skip all 263 duplicates
        val report2 = repository.importCsvText(sb.toString(), defaultLocation = "Main Library")
        assertEquals(0, report2.importedCount)
        assertEquals(263, report2.duplicateCount)
        assertEquals(263, repository.allBooks.first().size)
    }

    @Test
    fun `add edit move between dynamic almirahs and shelves and delete book`() = runTest {
        // Create Almirah 1, Almirah 5, Q1, Q5
        repository.addAlmirah("Almirah 1", "Main Library")
        repository.addAlmirah("Almirah 5", "Main Library")
        repository.addShelf("Q1")
        repository.addShelf("Q5")

        val newId = repository.saveBook(
            BookEntity(
                title = "Gitanjali",
                author = "Rabindranath Tagore",
                publisher = "Visva-Bharati",
                language = "Bengali",
                genres = "Poetry",
                locationName = "Main Library",
                almirahName = "Almirah 1",
                shelfLabel = "Q1"
            )
        )
        assertTrue(newId > 0)

        val fetched = repository.getBookById(newId)
        assertNotNull(fetched)
        assertEquals("Almirah 1", fetched!!.almirahName)
        assertEquals("Q1", fetched.shelfLabel)

        // Move book to Almirah 5 / Q5
        repository.saveBook(
            fetched.copy(almirahName = "Almirah 5", shelfLabel = "Q5")
        )
        val moved = repository.getBookById(newId)!!
        assertEquals("Almirah 5", moved.almirahName)
        assertEquals("Q5", moved.shelfLabel)

        // Rename shelf Q5 -> Q5-Top and verify atomic propagation to books
        repository.renameShelf("Q5", "Q5-Top")
        assertEquals("Q5-Top", repository.getBookById(newId)!!.shelfLabel)

        // Delete Almirah 5 -> book stays intact as Unassigned
        val alm5 = repository.allAlmirahs.first().first { it.name == "Almirah 5" }
        repository.deleteAlmirah(alm5)
        assertEquals("", repository.getBookById(newId)!!.almirahName)

        // Delete book permanently
        repository.deleteBook(repository.getBookById(newId)!!)
        assertEquals(0, repository.allBooks.first().size)
    }

    @Test
    fun `search multi-word matching and natural sorting work properly`() {
        val b1 = BookEntity(title = "Pather Panchali", author = "Bibhutibhushan Bandyopadhyay", almirahName = "Almirah 2", shelfLabel = "Q2", isbn = "9781234567890", locationName = "Main Library")
        val b2 = BookEntity(title = "Chokher Bali", author = "Rabindranath Tagore", almirahName = "Almirah 10", shelfLabel = "Q10", isbn = "9780987654321", locationName = "Study")

        assertTrue(b1.matchesTokens(listOf("bibhuti", "q2")))
        assertTrue(b2.matchesTokens(listOf("tagore", "almirah", "10")))
        assertFalse(b1.matchesTokens(listOf("tagore", "pather")))

        // Natural comparison puts Q2 before Q10 and Almirah 2 before Almirah 10
        assertTrue(NaturalComparator.compare("Q2", "Q10") < 0)
        assertTrue(NaturalComparator.compare("Almirah 2", "Almirah 10") < 0)
    }

    @Test
    fun `full zip backup and restore preserves metadata locations shelves and cover files`() = runTest {
        val coverMgr = CoverImageManager(context)
        val fakeCover = File(coverMgr.coversDir, "cover_test.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val fakeThumb = File(coverMgr.thumbnailsDir, "cover_test_thumb.jpg").apply { writeBytes(byteArrayOf(5, 6, 7)) }

        val out = ByteArrayOutputStream()
        val report = BackupManager.writeFullBackupZip(
            outputStream = out,
            locations = listOf(LocationEntity(name = "Main Library")),
            almirahs = listOf(AlmirahEntity(name = "Almirah 1", locationName = "Main Library")),
            shelves = listOf(ShelfEntity(label = "Q5")),
            books = listOf(
                BookEntity(
                    title = "Backup Test Book",
                    author = "Test Author",
                    locationName = "Main Library",
                    almirahName = "Almirah 1",
                    shelfLabel = "Q5",
                    coverPath = fakeCover.absolutePath,
                    thumbnailPath = fakeThumb.absolutePath
                )
            )
        )
        assertEquals(1, report.booksCount)
        assertEquals(1, report.photosCount)

        // Delete original files to verify restore recreates them
        fakeCover.delete()
        fakeThumb.delete()

        val payload = BackupManager.readFullBackupZip(
            inputStream = ByteArrayInputStream(out.toByteArray()),
            coverImageManager = coverMgr
        )
        assertEquals(1, payload.books.size)
        assertEquals("Backup Test Book", payload.books.first().title)
        assertEquals("Q5", payload.shelves.first().label)
        assertEquals(1, payload.photosRestored)
        assertTrue(File(payload.books.first().coverPath).exists())
        assertTrue(File(payload.books.first().thumbnailPath).exists())

        // CSV round-trip
        val csv = CsvEngine.exportBooksToCsv(payload.books)
        val parsed = CsvEngine.parseBooks(csv)
        assertEquals(1, parsed.books.size)
        assertEquals("Q5", parsed.books.first().shelfLabel)
        assertEquals("Almirah 1", parsed.books.first().almirahName)
    }

    @Test
    fun `manifest has no internet permission`() {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("INTERNET permission must not be present", "android.permission.INTERNET" in permissions)
    }

    @Test
    fun `bulk assign almirah moves imported csv books safely in chunks while preserving shelf labels`() = runTest {
        val sb = StringBuilder()
        sb.append("Title,Author,BookShelf\r\n")
        for (i in 1..605) {
            sb.append("Imported Book $i,Author $i,Q${(i % 6) + 1}\r\n")
        }
        val report = repository.importCsvText(sb.toString(), defaultLocation = "Main Library")
        assertEquals(605, report.importedCount)
        assertEquals(605, report.importedBookIds.size)

        // Initially all books have no almirah
        assertTrue(repository.allBooks.first().all { it.almirahName.isEmpty() })

        // Bulk assign all 605 books (tests >500 chunking) to Almirah 3 keeping existing shelf labels
        val result = repository.bulkAssignAlmirah(
            bookIds = report.importedBookIds,
            almirahName = "Almirah 3",
            newLocation = null,
            newShelf = null
        )
        assertTrue(result.isSuccess)
        assertEquals(605, result.getOrNull())

        val after = repository.allBooks.first()
        assertTrue(after.all { it.almirahName == "Almirah 3" })
        assertTrue(after.any { it.shelfLabel == "Q1" })
        assertTrue(after.any { it.shelfLabel == "Q6" })
        assertTrue(repository.allAlmirahs.first().any { it.name == "Almirah 3" })

        // Move just Q1 books to Almirah 5 with a new location override
        val q1Ids = after.filter { it.shelfLabel == "Q1" }.map { it.id }
        val moveQ1 = repository.bulkAssignAlmirah(
            bookIds = q1Ids,
            almirahName = "Almirah 5",
            newLocation = "Study Room",
            newShelf = "Top"
        )
        assertTrue(moveQ1.isSuccess)
        val refreshed = repository.allBooks.first().filter { it.id in q1Ids }
        assertTrue(refreshed.all { it.almirahName == "Almirah 5" && it.locationName == "Study Room" && it.shelfLabel == "Top" })
    }

    @Test
    fun `search normalizer matches bengali nukta variants hyphenless isbns shelf prefixes and punctuation`() {
        val bengaliBook = BookEntity(
            title = "সঞ্চ\u09AF\u09BCিতা", // decomposed য + nukta
            author = "রবীন্দ্রনাথ ঠাকুর",
            isbn = "978-0-14-312774-1",
            almirahName = "Almirah 2",
            shelfLabel = "Q2",
            locationName = "Main Library"
        )
        // Query with precomposed য় (U+09DF) must match decomposed য + ় (U+09AF U+09BC)
        val bengaliQuery = SearchNormalizer.tokenize("সঞ্চ\u09DFিতা")
        assertTrue(bengaliBook.matchesTokens(bengaliQuery))

        // Hyphen-stripped ISBN search
        assertTrue(bengaliBook.matchesTokens(SearchNormalizer.tokenize("9780143127741")))
        assertTrue(bengaliBook.matchesTokens(SearchNormalizer.tokenize("014312")))

        // Prefixes & trailing punctuation
        assertTrue(bengaliBook.matchesTokens(SearchNormalizer.tokenize("shelf q2")))
        assertTrue(bengaliBook.matchesTokens(SearchNormalizer.tokenize("almirah 2,")))
        assertTrue(bengaliBook.matchesTokens(SearchNormalizer.tokenize("রবীন্দ্রনাথ, q2")))

        // Non-matching token fails
        assertFalse(bengaliBook.matchesTokens(SearchNormalizer.tokenize("সঞ্চয়িতা q9")))

        // Zero-width chars stripped safely
        val zwBook = BookEntity(title = "Gitanjali\u200B", author = "Rabindranath Tagore")
        assertTrue(zwBook.matchesTokens(SearchNormalizer.tokenize("gitanjali tagore")))
    }

    @Test
    fun `unclosed quote in csv is reported as malformed row instead of swallowing file`() {
        val badCsv = """
            Title,Author,BookShelf
            "Valid Book",Tagore,Q1
            "Unclosed Title,Someone,Q2
            Another Line,Author X,Q3
        """.trimIndent()

        val result = CsvEngine.parseBooks(badCsv)
        assertEquals(1, result.books.size)
        assertEquals("Valid Book", result.books.first().title)
        assertEquals(1, result.rejectedRows.size)
        assertEquals(3, result.rejectedRows.first().rowNumber)
        assertTrue(result.rejectedRows.first().reason.contains("unclosed quote", ignoreCase = true))
    }

    @Test
    fun `bengali nukta variants are detected as duplicates on csv re-import`() = runTest {
        val csv1 = "Title,Author,BookShelf\r\nসঞ্চ\u09AF\u09BCিতা,রবীন্দ্রনাথ ঠাকুর,Q1\r\n"
        val csv2 = "Title,Author,BookShelf\r\nসঞ্চ\u09DFিতা,রবীন্দ্রনাথ ঠাকুর,Q2\r\n"

        val report1 = repository.importCsvText(csv1, defaultLocation = "Main Library")
        assertEquals(1, report1.importedCount)

        val report2 = repository.importCsvText(csv2, defaultLocation = "Main Library")
        assertEquals(0, report2.importedCount)
        assertEquals(1, report2.duplicateCount)
        assertEquals(1, repository.allBooks.first().size)
    }

    @Test
    fun `book filter matches case insensitively across all metadata fields`() {
        val book = BookEntity(
            title = "Test",
            author = "Rabindranath Tagore",
            publisher = "Visva-Bharati",
            language = "English",
            format = "Hardcover",
            genres = "Poetry, Classic",
            locationName = "Main Library",
            almirahName = "Almirah 1",
            shelfLabel = "Q1"
        )
        val filter = com.example.data.local.BookFilter(
            locations = setOf("main library"),
            almirahs = setOf("almirah 1"),
            shelves = setOf("q1"),
            authors = setOf("rabindranath tagore"),
            languages = setOf("english"),
            formats = setOf("hardcover"),
            publishers = setOf("visva-bharati"),
            genres = setOf("classic")
        )
        assertTrue(filter.matches(book))
    }

    @Test
    fun `casing only almirah rename propagates to books`() = runTest {
        repository.addAlmirah("almirah 1", "Main Library")
        val id = repository.saveBook(
            BookEntity(title = "Gitanjali", almirahName = "almirah 1", locationName = "Main Library")
        )
        val alm = repository.allAlmirahs.first().first { it.name == "almirah 1" }
        val result = repository.renameAlmirah(alm, "Almirah 1", "Main Library", "Ground floor")
        assertTrue(result.isSuccess)
        assertEquals("Almirah 1", repository.getBookById(id)!!.almirahName)
    }

    @Test
    fun `corrupt zip without manifest does not pollute covers dir and photos count reflects references`() = runTest {
        val coverMgr = CoverImageManager(context)
        coverMgr.clearAllCovers()

        val corruptOut = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(corruptOut).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("covers/evil.jpg"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
        }

        val failed = runCatching {
            BackupManager.readFullBackupZip(ByteArrayInputStream(corruptOut.toByteArray()), coverMgr)
        }
        assertTrue("Expected corrupt zip to fail", failed.isFailure)
        assertEquals("Corrupt zip must not leak files into coversDir", 0, coverMgr.getCoverCount())

        // Zip containing an unreferenced cover alongside 1 valid book with no cover should report 0 restored photos
        val validOut = ByteArrayOutputStream()
        val manifest = """{"version":1,"books":[{"title":"No Cover Book","coverEntry":""}]}"""
        java.util.zip.ZipOutputStream(validOut).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry("covers/unreferenced.jpg"))
            zip.write(byteArrayOf(9, 8, 7))
            zip.closeEntry()
        }

        val payload = BackupManager.readFullBackupZip(ByteArrayInputStream(validOut.toByteArray()), coverMgr)
        assertEquals(1, payload.books.size)
        assertEquals(0, payload.photosRestored)
        assertEquals(0, coverMgr.getCoverCount())
    }

    @Test
    fun `delete cover pair enforces directory boundary and camera temp file cleanup works`() {
        val coverMgr = CoverImageManager(context)
        val siblingDir = File(context.filesDir, "covers_sibling").apply { mkdirs() }
        val siblingFile = File(siblingDir, "keep_me.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            coverMgr.deleteCoverPair(siblingFile.absolutePath, "")
            assertTrue("Sibling directory file must not be deleted", siblingFile.exists())
        } finally {
            siblingDir.deleteRecursively()
        }

        val (_, tempCam) = coverMgr.createCameraCaptureUri()
        tempCam.writeBytes(byteArrayOf(4, 5, 6))
        assertTrue(tempCam.exists())
        coverMgr.deleteTempCameraFile(tempCam.absolutePath)
        assertFalse(tempCam.exists())
    }
}
