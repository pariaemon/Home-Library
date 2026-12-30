package com.example.data.storage

import com.example.data.local.BookEntity
import java.io.StringWriter
import java.util.Locale

data class RejectedCsvRow(
    val rowNumber: Int,
    val reason: String,
    val preview: String
)

data class CsvParseResult(
    val books: List<BookEntity>,
    val rejectedRows: List<RejectedCsvRow>,
    val detectedColumns: List<String>,
    val totalDataRows: Int
)

data class CsvImportReport(
    val totalRows: Int,
    val importedCount: Int,
    val duplicateCount: Int,
    val rejectedRows: List<RejectedCsvRow>,
    val newShelvesCreated: Int,
    val newAlmirahsCreated: Int,
    val importedBookIds: List<Long> = emptyList()
)

object CsvEngine {

    /**
     * Parses CSV content following RFC 4180 (handles quoted fields, escaped quotes,
     * embedded commas, embedded newlines, CRLF/LF, and UTF-8 BOM).
     * Does NOT invent missing data and does NOT hardcode shelf names or almirah numbers.
     */
    fun parseBooks(
        rawContent: String,
        defaultLocation: String = ""
    ): CsvParseResult {
        val cleaned = rawContent.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return CsvParseResult(
                books = emptyList(),
                rejectedRows = listOf(RejectedCsvRow(1, "CSV file is empty", "")),
                detectedColumns = emptyList(),
                totalDataRows = 0
            )
        }

        val parsed = parseRfc4180Rows(cleaned)
        val rows = parsed.rows
        if (rows.isEmpty()) {
            val emptyRejected = if (parsed.unclosedQuoteLine != null) {
                listOf(
                    RejectedCsvRow(
                        rowNumber = parsed.unclosedQuoteLine,
                        reason = "Malformed row: unclosed quote",
                        preview = parsed.unclosedPreview
                    )
                )
            } else {
                listOf(RejectedCsvRow(1, "No readable rows found", ""))
            }
            return CsvParseResult(
                books = emptyList(),
                rejectedRows = emptyRejected,
                detectedColumns = emptyList(),
                totalDataRows = 0
            )
        }

        val headerRow = rows.first()
        val headerIndex = mutableMapOf<String, Int>()
        headerRow.forEachIndexed { idx, col ->
            val key = normalizeHeader(col)
            if (key.isNotEmpty() && key !in headerIndex) {
                headerIndex[key] = idx
            }
        }

        val titleIdx = findColumn(headerIndex, "title", "booktitle", "name")
        if (titleIdx == null) {
            return CsvParseResult(
                books = emptyList(),
                rejectedRows = listOf(
                    RejectedCsvRow(
                        rowNumber = 1,
                        reason = "Missing required 'Title' column header",
                        preview = headerRow.joinToString(", ").take(120)
                    )
                ),
                detectedColumns = headerRow.map { it.trim() },
                totalDataRows = (rows.size - 1).coerceAtLeast(0)
            )
        }

        val authorIdx = findColumn(headerIndex, "author", "authors", "writer")
        val publisherIdx = findColumn(headerIndex, "publisher", "publication")
        val volumeIdx = findColumn(headerIndex, "volume", "vol")
        val seriesIdx = findColumn(headerIndex, "series")
        val languageIdx = findColumn(headerIndex, "language", "lang")
        val isbnIdx = findColumn(headerIndex, "isbn", "isbn13", "isbn10")
        val genresIdx = findColumn(headerIndex, "genres", "genre", "category", "categories")
        val formatIdx = findColumn(headerIndex, "format", "binding", "edition")
        val shelfIdx = findColumn(headerIndex, "bookshelf", "shelf", "shelfnumber", "shelflabel")
        val almirahIdx = findColumn(headerIndex, "almirah", "almirahnumber", "almirahname", "cabinet", "cupboard")
        val locationIdx = findColumn(headerIndex, "location", "librarylocation", "room")

        val books = mutableListOf<BookEntity>()
        val rejected = mutableListOf<RejectedCsvRow>()
        val now = System.currentTimeMillis()
        val dataRows = rows.drop(1)

        dataRows.forEachIndexed { offset, row ->
            val rowNum = offset + 2 // 1-based including header
            // Skip completely blank trailing lines silently
            if (row.all { it.isBlank() }) return@forEachIndexed

            val title = row.cellAt(titleIdx).trim()
            if (title.isEmpty()) {
                rejected.add(
                    RejectedCsvRow(
                        rowNumber = rowNum,
                        reason = "Missing required Title",
                        preview = row.joinToString(" | ").take(100)
                    )
                )
                return@forEachIndexed
            }

            val rowLocation = row.cellAt(locationIdx).trim()
                .ifEmpty { defaultLocation.trim() }

            val shelfLabel = row.cellAt(shelfIdx).trim()
            val almirahName = row.cellAt(almirahIdx).trim()

            books.add(
                BookEntity(
                    title = title,
                    author = row.cellAt(authorIdx).trim(),
                    publisher = row.cellAt(publisherIdx).trim(),
                    volume = row.cellAt(volumeIdx).trim(),
                    series = row.cellAt(seriesIdx).trim(),
                    language = row.cellAt(languageIdx).trim(),
                    isbn = row.cellAt(isbnIdx).trim(),
                    genres = row.cellAt(genresIdx).trim(),
                    format = row.cellAt(formatIdx).trim(),
                    locationName = rowLocation,
                    almirahName = almirahName,
                    shelfLabel = shelfLabel,
                    createdAt = now + offset,
                    updatedAt = now + offset
                )
            )
        }

        if (parsed.unclosedQuoteLine != null) {
            rejected.add(
                RejectedCsvRow(
                    rowNumber = parsed.unclosedQuoteLine,
                    reason = "Malformed row: unclosed quote (check quotes in this row)",
                    preview = parsed.unclosedPreview
                )
            )
        }

        val countedDataRows = dataRows.count { r -> r.any { it.isNotBlank() } } +
            if (parsed.unclosedQuoteLine != null && parsed.unclosedQuoteLine > 1) 1 else 0

        return CsvParseResult(
            books = books,
            rejectedRows = rejected,
            detectedColumns = headerRow.map { it.trim() },
            totalDataRows = countedDataRows
        )
    }

    /**
     * Exports the full catalogue to RFC 4180 CSV preserving original column names
     * plus Location and Almirah for lossless CSV round-trips.
     */
    fun exportBooksToCsv(books: List<BookEntity>): String {
        val writer = StringWriter()
        writer.append(
            "Title,Author,Publisher,Volume,Series,Language,ISBN,Genres,Format,BookShelf,Almirah,Location\r\n"
        )
        books.forEach { book ->
            val fields = listOf(
                book.title,
                book.author,
                book.publisher,
                book.volume,
                book.series,
                book.language,
                book.isbn,
                book.genres,
                book.format,
                book.shelfLabel,
                book.almirahName,
                book.locationName
            )
            writer.append(fields.joinToString(",") { escapeCsv(it) })
            writer.append("\r\n")
        }
        return writer.toString()
    }

    private data class Rfc4180ParseOutput(
        val rows: List<List<String>>,
        val unclosedQuoteLine: Int? = null,
        val unclosedPreview: String = ""
    )

    private fun parseRfc4180Rows(input: String): Rfc4180ParseOutput {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var quoteStartLine = 1
        var lineNumber = 1
        var i = 0
        val length = input.length

        while (i < length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < length && input[i + 1] == '"') {
                        currentField.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                        i++
                        continue
                    }
                } else {
                    if (ch == '\r') {
                        if (i + 1 < length && input[i + 1] == '\n') {
                            currentField.append("\r\n")
                            i += 2
                        } else {
                            currentField.append(ch)
                            i++
                        }
                        lineNumber++
                    } else if (ch == '\n') {
                        currentField.append(ch)
                        lineNumber++
                        i++
                    } else {
                        currentField.append(ch)
                        i++
                    }
                    continue
                }
            } else {
                when (ch) {
                    '"' -> {
                        inQuotes = true
                        quoteStartLine = lineNumber
                        i++
                    }
                    ',' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        i++
                    }
                    '\r' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        lineNumber++
                        if (i + 1 < length && input[i + 1] == '\n') {
                            i += 2
                        } else {
                            i++
                        }
                    }
                    '\n' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        lineNumber++
                        i++
                    }
                    else -> {
                        currentField.append(ch)
                        i++
                    }
                }
            }
        }

        if (inQuotes) {
            val previewParts = currentRow + currentField.toString().lineSequence().firstOrNull().orEmpty()
            return Rfc4180ParseOutput(
                rows = rows,
                unclosedQuoteLine = quoteStartLine,
                unclosedPreview = previewParts.joinToString(" | ").take(100)
            )
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            rows.add(currentRow)
        }

        return Rfc4180ParseOutput(rows = rows)
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private fun findColumn(headerMap: Map<String, Int>, vararg aliases: String): Int? {
        for (alias in aliases) {
            val normalized = normalizeHeader(alias)
            if (normalized in headerMap) return headerMap[normalized]
        }
        return null
    }

    private fun List<String>.cellAt(index: Int?): String =
        if (index != null && index in indices) this[index] else ""

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
