package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BookEntity
import com.example.ui.theme.LocalGlassPalette
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip

@Composable
fun BookGridCard(
    book: BookEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverPath = book.thumbnailPath.ifBlank { book.coverPath }
    val glass = LocalGlassPalette.current

    GlassCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        cornerRadius = 18.dp,
        elevation = if (glass.isDark) 4.dp else 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("book_card_${book.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            BookCoverView(
                title = book.title,
                author = book.author,
                imagePath = coverPath,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.74f),
                shape = RoundedCornerShape(12.dp),
                compact = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = book.author.ifBlank { "Unknown author" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Frosted mono location pill showing Almirah & Shelf
            val pillShape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(glass.pillSelectedFill.copy(alpha = if (glass.isDark) 0.52f else 0.72f))
                    .border(
                        width = 0.75.dp,
                        color = glass.borderHighlight.copy(alpha = if (glass.isDark) 0.25f else 0.8f),
                        shape = pillShape
                    )
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(11.dp)
                )
                val locationText = buildLocationBadge(book.almirahName, book.shelfLabel)
                Text(
                    text = locationText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun buildLocationBadge(almirah: String, shelf: String): String {
    val a = almirah.trim()
    val s = shelf.trim()
    return when {
        a.isNotEmpty() && s.isNotEmpty() -> "$a · $s"
        a.isNotEmpty() -> a
        s.isNotEmpty() -> "Shelf $s"
        else -> "Unassigned"
    }
}
