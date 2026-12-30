package com.example.data.storage

import com.example.data.local.AlmirahEntity
import com.example.data.local.BookEntity
import com.example.data.local.LocationEntity
import com.example.data.local.ShelfEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class RestoreMode {
    MERGE,
    REPLACE
}

data class BackupPayload(
    val locations: List<LocationEntity>,
    val almirahs: List<AlmirahEntity>,
    val shelves: List<ShelfEntity>,
    val books: List<BookEntity>,
    val photosRestored: Int,
    val exportedAt: String
)

data class BackupReport(
    val booksCount: Int,
    val almirahsCount: Int,
    val shelvesCount: Int,
    val photosCount: Int,
    val message: String
)

object BackupManager {

    private const val FORMAT_VERSION = 1
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val CSV_ENTRY = "library.csv"
    private const val COVERS_PREFIX = "covers/"
    private const val THUMBS_PREFIX = "thumbnails/"

    suspend fun writeFullBackupZip(
        outputStream: OutputStream,
        locations: List<LocationEntity>,
        almirahs: List<AlmirahEntity>,
        shelves: List<ShelfEntity>,
        books: List<BookEntity>
    ): BackupReport = withContext(Dispatchers.IO) {
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val root = JSONObject()
        root.put("version", FORMAT_VERSION)
        root.put("app", "Sanchaita Library")
        root.put("exportedAt", exportedAt)

        val locArr = JSONArray()
        locations.forEach { loc ->
            locArr.put(JSONObject().apply {
                put("name", loc.name)
                put("createdAt", loc.createdAt)
            })
        }
        root.put("locations", locArr)

        val almArr = JSONArray()
        almirahs.forEach { alm ->
            almArr.put(JSONObject().apply {
                put("name", alm.name)
                put("locationName", alm.locationName)
                put("description", alm.description)
                put("sortOrder", alm.sortOrder)
                put("createdAt", alm.createdAt)
            })
        }
        root.put("almirahs", almArr)

        val shelfArr = JSONArray()
        shelves.forEach { shelf ->
            shelfArr.put(JSONObject().apply {
                put("label", shelf.label)
                put("createdAt", shelf.createdAt)
            })
        }
        root.put("shelves", shelfArr)

        val filesToZip = linkedMapOf<String, File>()
        val booksArr = JSONArray()
        var photoCount = 0

        books.forEach { book ->
            val coverFile = book.coverPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
            val thumbFile = book.thumbnailPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }

            val coverEntry = coverFile?.let { "$COVERS_PREFIX${it.name}" } ?: ""
            val thumbEntry = thumbFile?.let { "$THUMBS_PREFIX${it.name}" } ?: ""

            if (coverFile != null) {
                filesToZip[coverEntry] = coverFile
                photoCount++
            }
            if (thumbFile != null) {
                filesToZip[thumbEntry] = thumbFile
            }

            booksArr.put(JSONObject().apply {
                put("title", book.title)
                put("author", book.author)
                put("publisher", book.publisher)
                put("volume", book.volume)
                put("series", book.series)
                put("language", book.language)
                put("isbn", book.isbn)
                put("genres", book.genres)
                put("format", book.format)
                put("locationName", book.locationName)
                put("almirahName", book.almirahName)
                put("shelfLabel", book.shelfLabel)
                put("coverEntry", coverEntry)
                put("thumbEntry", thumbEntry)
                put("createdAt", book.createdAt)
                put("updatedAt", book.updatedAt)
            })
        }
        root.put("books", booksArr)

        ZipOutputStream(outputStream.buffered()).use { zip ->
            // Write manifest JSON
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            // Write readable CSV mirror
            val csvBytes = CsvEngine.exportBooksToCsv(books).toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(CSV_ENTRY))
            zip.write(csvBytes)
            zip.closeEntry()

            // Write photos & thumbnails
            filesToZip.forEach { (entryName, file) ->
                zip.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { fis -> fis.copyTo(zip) }
                zip.closeEntry()
            }
        }

        BackupReport(
            booksCount = books.size,
            almirahsCount = almirahs.size,
            shelvesCount = shelves.size,
            photosCount = photoCount,
            message = "Backed up ${books.size} books, ${almirahs.size} almirahs, ${shelves.size} shelves, and $photoCount cover photos."
        )
    }

    suspend fun readFullBackupZip(
        inputStream: InputStream,
        coverImageManager: CoverImageManager
    ): BackupPayload = withContext(Dispatchers.IO) {
        val stagingRoot = File(
            coverImageManager.coversDir.parentFile ?: coverImageManager.coversDir,
            "restore_stage_${System.nanoTime()}"
        ).apply { mkdirs() }
        val stagedCoversDir = File(stagingRoot, "covers").apply { mkdirs() }
        val stagedThumbsDir = File(stagingRoot, "thumbnails").apply { mkdirs() }

        var manifestJson: String? = null
        val stagedCoverMap = mutableMapOf<String, File>()
        val stagedThumbMap = mutableMapOf<String, File>()

        try {
            ZipInputStream(inputStream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val entryName = entry.name
                    try {
                        when {
                            entry.isDirectory -> Unit
                            entryName == MANIFEST_ENTRY -> {
                                val bos = ByteArrayOutputStream()
                                zip.copyTo(bos)
                                manifestJson = bos.toString(Charsets.UTF_8.name())
                            }
                            entryName.startsWith(COVERS_PREFIX) -> {
                                val safeName = File(entryName).name
                                if (isSafeEntryFileName(safeName)) {
                                    val target = File(stagedCoversDir, safeName)
                                    FileOutputStream(target).use { out -> zip.copyTo(out) }
                                    stagedCoverMap[entryName] = target
                                }
                            }
                            entryName.startsWith(THUMBS_PREFIX) -> {
                                val safeName = File(entryName).name
                                if (isSafeEntryFileName(safeName)) {
                                    val target = File(stagedThumbsDir, safeName)
                                    FileOutputStream(target).use { out -> zip.copyTo(out) }
                                    stagedThumbMap[entryName] = target
                                }
                            }
                        }
                    } finally {
                        zip.closeEntry()
                    }
                    entry = zip.nextEntry
                }
            }

            val jsonText = manifestJson
                ?: throw IllegalArgumentException("Invalid backup archive: missing manifest.json")
            val root = JSONObject(jsonText)
            val exportedAt = root.optString("exportedAt", "")

            val locations = mutableListOf<LocationEntity>()
            root.optJSONArray("locations")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name").trim()
                    if (name.isNotEmpty()) {
                        locations.add(
                            LocationEntity(
                                name = name,
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val almirahs = mutableListOf<AlmirahEntity>()
            root.optJSONArray("almirahs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name").trim()
                    if (name.isNotEmpty()) {
                        almirahs.add(
                            AlmirahEntity(
                                name = name,
                                locationName = obj.optString("locationName").trim(),
                                description = obj.optString("description").trim(),
                                sortOrder = obj.optInt("sortOrder", i),
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val shelves = mutableListOf<ShelfEntity>()
            root.optJSONArray("shelves")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val label = obj.optString("label").trim()
                    if (label.isNotEmpty()) {
                        shelves.add(
                            ShelfEntity(
                                label = label,
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val committedCovers = mutableMapOf<String, String>()
            val committedThumbs = mutableMapOf<String, String>()
            val referencedPhotos = mutableSetOf<String>()
            val books = mutableListOf<BookEntity>()

            root.optJSONArray("books")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val title = obj.optString("title").trim()
                    if (title.isEmpty()) continue
                    val coverEntry = obj.optString("coverEntry", "")
                    val thumbEntry = obj.optString("thumbEntry", "")

                    val finalCoverPath = if (coverEntry.isNotEmpty() && coverEntry in stagedCoverMap) {
                        committedCovers.getOrPut(coverEntry) {
                            commitStagedFile(stagedCoverMap.getValue(coverEntry), coverImageManager.coversDir).absolutePath
                        }.also { referencedPhotos.add(it) }
                    } else ""

                    val finalThumbPath = if (thumbEntry.isNotEmpty() && thumbEntry in stagedThumbMap) {
                        committedThumbs.getOrPut(thumbEntry) {
                            commitStagedFile(stagedThumbMap.getValue(thumbEntry), coverImageManager.thumbnailsDir).absolutePath
                        }
                    } else ""

                    books.add(
                        BookEntity(
                            title = title,
                            author = obj.optString("author", ""),
                            publisher = obj.optString("publisher", ""),
                            volume = obj.optString("volume", ""),
                            series = obj.optString("series", ""),
                            language = obj.optString("language", ""),
                            isbn = obj.optString("isbn", ""),
                            genres = obj.optString("genres", ""),
                            format = obj.optString("format", ""),
                            locationName = obj.optString("locationName", ""),
                            almirahName = obj.optString("almirahName", ""),
                            shelfLabel = obj.optString("shelfLabel", ""),
                            coverPath = finalCoverPath,
                            thumbnailPath = finalThumbPath,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            BackupPayload(
                locations = locations,
                almirahs = almirahs,
                shelves = shelves,
                books = books,
                photosRestored = referencedPhotos.size,
                exportedAt = exportedAt
            )
        } finally {
            runCatching { stagingRoot.deleteRecursively() }
        }
    }

    private fun isSafeEntryFileName(name: String): Boolean =
        name.isNotBlank() && name != "." && name != ".." && !name.contains('/') && !name.contains('\\')

    private fun commitStagedFile(staged: File, destDir: File): File {
        var dest = File(destDir, staged.name)
        if (dest.exists()) {
            val dot = staged.name.lastIndexOf('.')
            val base = if (dot > 0) staged.name.substring(0, dot) else staged.name
            val ext = if (dot > 0) staged.name.substring(dot) else ""
            dest = File(destDir, "${base}_r${System.nanoTime().toString().takeLast(6)}$ext")
        }
        if (!staged.renameTo(dest)) {
            FileInputStream(staged).use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
        }
        return dest
    }
}
