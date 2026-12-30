package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.Normalizer
import java.util.Locale

@Entity(
    tableName = "locations",
    indices = [Index(value = ["name"], unique = true)]
)
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "almirahs",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["locationName"])
    ]
)
data class AlmirahEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val locationName: String = "",
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shelves",
    indices = [Index(value = ["label"], unique = true)]
)
data class ShelfEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["title"]),
        Index(value = ["author"]),
        Index(value = ["publisher"]),
        Index(value = ["isbn"]),
        Index(value = ["genres"]),
        Index(value = ["language"]),
        Index(value = ["series"]),
        Index(value = ["locationName"]),
        Index(value = ["almirahName"]),
        Index(value = ["shelfLabel"]),
        Index(value = ["createdAt"]),
        Index(value = ["updatedAt"])
    ]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String = "",
    val publisher: String = "",
    val volume: String = "",
    val series: String = "",
    val language: String = "",
    val isbn: String = "",
    val genres: String = "",
    val format: String = "",
    val locationName: String = "",
    val almirahName: String = "",
    val shelfLabel: String = "",
    val coverPath: String = "",
    val thumbnailPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    /**
     * Normalized duplicate fingerprint used to prevent duplicate CSV/backup imports.
     */
    fun duplicateKey(): String {
        val normTitle = SearchNormalizer.normalize(title).trim().replace(Regex("\\s+"), " ")
        val normAuthor = SearchNormalizer.normalize(author).trim().replace(Regex("\\s+"), " ")
        val normIsbn = isbn.trim().lowercase(Locale.ROOT).replace(Regex("[^0-9a-z]"), "")
        val normVol = SearchNormalizer.normalize(volume).trim().replace(Regex("\\s+"), " ")
        return if (normIsbn.length >= 10) {
            "isbn:$normIsbn|v:$normVol|t:$normTitle"
        } else {
            "t:$normTitle|a:$normAuthor|v:$normVol"
        }
    }

    /**
     * Matches all whitespace-separated query tokens simultaneously across all searchable fields.
     * Supports partial words, multi-word queries, Bengali Unicode equivalence (NFC / nukta),
     * zero-width characters, and hyphen-insensitive ISBN matching.
     */
    fun matchesTokens(tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val normalizedIsbnCompact = isbn.filter { it.isLetterOrDigit() }
        val haystack = SearchNormalizer.normalize(
            buildString {
                append(title).append(' ')
                append(author).append(' ')
                append(publisher).append(' ')
                append(volume).append(' ')
                append(series).append(' ')
                append(language).append(' ')
                append(isbn).append(' ')
                if (normalizedIsbnCompact.isNotEmpty()) {
                    append(normalizedIsbnCompact).append(' ')
                }
                append(genres).append(' ')
                append(format).append(' ')
                append(locationName).append(' ')
                if (almirahName.isNotBlank()) {
                    append("almirah ").append(almirahName).append(' ')
                }
                if (shelfLabel.isNotBlank()) {
                    append("shelf ").append(shelfLabel)
                }
            }
        )
        return tokens.all { token ->
            if (haystack.contains(token)) {
                true
            } else {
                val compactToken = token.filter { it.isLetterOrDigit() }
                compactToken.length >= 4 &&
                    normalizedIsbnCompact.isNotEmpty() &&
                    normalizedIsbnCompact.lowercase(Locale.ROOT).contains(compactToken)
            }
        }
    }
}

object SearchNormalizer {
    private val zeroWidthRegex = Regex("[\\u200B\\u200C\\u200D\\uFEFF]")
    private val trailingPunctRegex = Regex("^[,.;:!?\"'()\\[\\]{}]+|[,.;:!?\"'()\\[\\]{}]+$")

    /**
     * Normalizes text for reliable case-insensitive, Unicode-safe search across
     * English and Bengali metadata (unifies precomposed/decomposed nukta variants).
     */
    fun normalize(raw: String): String {
        if (raw.isEmpty()) return ""
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return nfc
            .replace(zeroWidthRegex, "")
            // Unify Bengali nukta forms so CSV imports & Android keyboard input always match
            .replace("\u09AF\u09BC", "\u09DF") // য + ় -> য়
            .replace("\u09A1\u09BC", "\u09DC") // ড + ় -> ড়
            .replace("\u09A2\u09BC", "\u09DD") // ঢ + ় -> ঢ়
            .lowercase(Locale.ROOT)
    }

    fun tokenize(query: String): List<String> {
        val norm = normalize(query).trim()
        if (norm.isEmpty()) return emptyList()
        return norm
            .split(Regex("\\s+"))
            .map { part -> part.replace(trailingPunctRegex, "") }
            .filter { it.isNotEmpty() }
    }
}

enum class BookSortOption(val label: String) {
    TITLE_ASC("Title: A to Z"),
    TITLE_DESC("Title: Z to A"),
    AUTHOR_ASC("Author: A to Z"),
    AUTHOR_DESC("Author: Z to A"),
    PUBLISHER("Publisher"),
    GENRE("Genre"),
    LANGUAGE("Language"),
    ISBN("ISBN"),
    ALMIRAH("Almirah Number"),
    SHELF("Shelf Number"),
    RECENTLY_ADDED("Recently Added"),
    RECENTLY_EDITED("Recently Edited")
}

data class BookFilter(
    val locations: Set<String> = emptySet(),
    val almirahs: Set<String> = emptySet(),
    val shelves: Set<String> = emptySet(),
    val authors: Set<String> = emptySet(),
    val genres: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
    val formats: Set<String> = emptySet(),
    val publishers: Set<String> = emptySet()
) {
    val activeCount: Int
        get() = locations.size + almirahs.size + shelves.size + authors.size +
            genres.size + languages.size + formats.size + publishers.size

    val isActive: Boolean get() = activeCount > 0

    fun matches(book: BookEntity): Boolean {
        if (locations.isNotEmpty() && locations.none { it.equals(book.locationName.trim(), ignoreCase = true) }) return false
        if (almirahs.isNotEmpty() && almirahs.none { it.equals(book.almirahName.trim(), ignoreCase = true) }) return false
        if (shelves.isNotEmpty() && shelves.none { it.equals(book.shelfLabel.trim(), ignoreCase = true) }) return false
        if (authors.isNotEmpty() && authors.none { it.equals(book.author.trim(), ignoreCase = true) }) return false
        if (languages.isNotEmpty() && languages.none { it.equals(book.language.trim(), ignoreCase = true) }) return false
        if (formats.isNotEmpty() && formats.none { it.equals(book.format.trim(), ignoreCase = true) }) return false
        if (publishers.isNotEmpty() && publishers.none { it.equals(book.publisher.trim(), ignoreCase = true) }) return false
        if (genres.isNotEmpty()) {
            val bookGenres = book.genres.split(',', ';', '/')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (genres.none { selected -> bookGenres.any { it.equals(selected, ignoreCase = true) } || book.genres.trim().equals(selected, ignoreCase = true) }) {
                return false
            }
        }
        return true
    }
}

data class ShelfCount(
    val shelfLabel: String,
    val bookCount: Int
)

data class AlmirahSummary(
    val almirah: AlmirahEntity,
    val totalBooks: Int,
    val shelfCounts: List<ShelfCount>
)

data class FilterFacets(
    val locations: List<String> = emptyList(),
    val almirahs: List<String> = emptyList(),
    val shelves: List<String> = emptyList(),
    val authors: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val formats: List<String> = emptyList(),
    val publishers: List<String> = emptyList()
)

object NaturalComparator : Comparator<String> {
    private val chunkRegex = Regex("(\\d+|\\D+)")
    override fun compare(a: String, b: String): Int {
        val aBlank = a.isBlank()
        val bBlank = b.isBlank()
        if (aBlank && bBlank) return 0
        if (aBlank) return 1
        if (bBlank) return -1

        val aParts = chunkRegex.findAll(a.trim()).map { it.value }.toList()
        val bParts = chunkRegex.findAll(b.trim()).map { it.value }.toList()
        val min = minOf(aParts.size, bParts.size)
        for (i in 0 until min) {
            val ap = aParts[i]
            val bp = bParts[i]
            val aNum = ap.toLongOrNull()
            val bNum = bp.toLongOrNull()
            val diff = if (aNum != null && bNum != null) {
                aNum.compareTo(bNum)
            } else {
                ap.lowercase(Locale.ROOT).compareTo(bp.lowercase(Locale.ROOT))
            }
            if (diff != 0) return diff
        }
        return aParts.size.compareTo(bParts.size)
    }
}
