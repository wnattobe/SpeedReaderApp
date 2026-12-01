package com.speedreader.app.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.speedreader.app.domain.model.Book
import com.speedreader.app.presentation.theme.AppElevation
import com.speedreader.app.presentation.theme.AppSpacing
import java.io.File

@Composable
private fun BookCoverImage(coverPath: String?, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (coverPath == null) {
            BookCoverPlaceholder()
        } else {
            SubcomposeAsyncImage(
                model = File(coverPath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { BookCoverPlaceholder() },
                error = { BookCoverPlaceholder() }
            )
        }
    }
}

@Composable
private fun BookCoverPlaceholder() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Filled.AutoStories,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(32.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookShelfCard(
    book: Book,
    coverPath: String?,
    author: String?,
    list: Boolean,
    large: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val shape = MaterialTheme.shapes.large
    Card(
        modifier = Modifier.fillMaxWidth().clip(shape).combinedClickable(
            role = Role.Button,
            onClickLabel = book.openActionLabel(),
            onLongClickLabel = "İlerlemeyi sıfırla",
            onClick = onClick,
            onLongClick = onLongClick
        ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.card)
    ) {
        if (list) {
            Row(
                Modifier.fillMaxWidth().padding(AppSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookCoverImage(coverPath, Modifier.width(60.dp).aspectRatio(0.7f))
                BookCardDetails(book, author, Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        } else {
            Column(Modifier.padding(if (large) AppSpacing.md else AppSpacing.sm)) {
                BookCoverImage(coverPath, Modifier.fillMaxWidth().aspectRatio(if (large) 0.72f else 0.68f))
                Spacer(Modifier.height(AppSpacing.sm))
                BookCardDetails(book, author, compact = !large, titleMinLines = 2)
            }
        }
    }
}

@Composable
internal fun RecentHeroCard(
    book: Book,
    coverPath: String?,
    author: String?,
    onContinueReading: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(Modifier.padding(AppSpacing.lg), verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
            Text(
                if (book.progressPercent >= 100) "Tamamlanan kitap" else "Kaldığın yer",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookCoverImage(coverPath, Modifier.width(72.dp).aspectRatio(0.7f))
                BookCardDetails(book, author, Modifier.weight(1f), highlighted = true)
            }
            Button(
                onClick = onContinueReading,
                modifier = Modifier.fillMaxWidth().heightIn(min = AppSpacing.touchTarget)
            ) {
                Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.sm))
                Text(book.openActionLabel())
            }
        }
    }
}

@Composable
private fun BookCardDetails(
    book: Book,
    author: String?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    titleMinLines: Int = 1,
    highlighted: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val supportingColor = if (highlighted) colors.onPrimaryContainer else colors.onSurfaceVariant
    val metadataColor = if (highlighted) colors.onPrimaryContainer else colors.primary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Text(
            book.title,
            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            minLines = titleMinLines,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (author != null) {
            Text(
                author,
                style = MaterialTheme.typography.bodySmall,
                color = supportingColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val progress = book.progressPercent.coerceIn(0, 100)
        val status = if (book.hasSavedPosition) "%$progress" else "Yeni"
        Text(
            "${book.format} · $status",
            style = MaterialTheme.typography.labelMedium,
            color = metadataColor
        )
        if (book.hasSavedPosition) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(AppSpacing.xs).clip(MaterialTheme.shapes.extraSmall),
                color = metadataColor,
                trackColor = if (highlighted) colors.onPrimaryContainer.copy(alpha = 0.18f) else colors.outlineVariant
            )
        }
    }
}

private fun Book.openActionLabel() = when {
    progressPercent >= 100 -> "Yeniden aç"
    hasSavedPosition -> "Okumaya devam et"
    else -> "Okumaya başla"
}
