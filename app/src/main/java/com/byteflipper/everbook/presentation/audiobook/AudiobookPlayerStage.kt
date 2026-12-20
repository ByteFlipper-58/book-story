/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark
import com.byteflipper.everbook.domain.audiobook.AudiobookChapter
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.common.AsyncCoverImage
import com.byteflipper.everbook.presentation.reader.formatTtsDuration

internal enum class AudiobookCenterMode { COVER, CHAPTERS, BOOKMARKS }

@Composable
internal fun AudiobookPlayerHeader(
    bookTitle: String,
    authorText: String,
    centerMode: AudiobookCenterMode,
    showChaptersTab: Boolean,
    compact: Boolean,
    onSelectCenterMode: (AudiobookCenterMode) -> Unit,
    onFiles: () -> Unit,
    onOpenBookInfo: () -> Unit,
    onNavigateBack: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val density = LocalDensity.current
        var leftWidth by remember { mutableIntStateOf(0) }
        var rightWidth by remember { mutableIntStateOf(0) }
        val measuredEdge = with(density) { maxOf(leftWidth, rightWidth).toDp() }
        val edgePadding = if (leftWidth > 0 || rightWidth > 0) {
            maxOf(measuredEdge + 6.dp, 48.dp)
        } else {
            if (compact) 96.dp else 108.dp
        }
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.align(Alignment.CenterStart).onSizeChanged { leftWidth = it.width }) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.size(if (compact) 36.dp else 40.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_arrow_down_rounded_24px),
                        contentDescription = stringResource(R.string.audio_minimize),
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                AudioFilesButton(onFiles)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = edgePadding)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenBookInfo)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = bookTitle,
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200,
                            repeatDelayMillis = 1800
                        )
                )
                if (authorText.isNotBlank()) {
                    Text(
                        text = authorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 1200,
                                repeatDelayMillis = 1800
                            )
                    )
                }
            }

            AudiobookModeSwitcher(
                centerMode = centerMode,
                showChaptersTab = showChaptersTab,
                onSelectCenterMode = onSelectCenterMode,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .onSizeChanged { rightWidth = it.width }
            )
        }
    }
}

@Composable
internal fun AudiobookLandscapeHeader(
    bookTitle: String,
    authorText: String,
    compact: Boolean,
    onFiles: () -> Unit,
    onOpenBookInfo: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AudioFilesButton(onFiles)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenBookInfo)
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = bookTitle,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1200,
                        repeatDelayMillis = 1800
                    )
            )
            if (authorText.isNotBlank()) {
                Text(
                    text = authorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200,
                            repeatDelayMillis = 1800
                        )
                )
            }
        }
    }
}

@Composable
internal fun AudiobookModeSwitcher(
    centerMode: AudiobookCenterMode,
    showChaptersTab: Boolean,
    onSelectCenterMode: (AudiobookCenterMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
        modifier = modifier
    ) {
        val visibleModes = remember(showChaptersTab) {
            if (showChaptersTab) {
                listOf(
                    AudiobookCenterMode.COVER,
                    AudiobookCenterMode.CHAPTERS,
                    AudiobookCenterMode.BOOKMARKS
                )
            } else {
                listOf(
                    AudiobookCenterMode.COVER,
                    AudiobookCenterMode.BOOKMARKS
                )
            }
        }
        val targetIndex = visibleModes.indexOf(centerMode).coerceAtLeast(0)
        val selectionOffset by animateDpAsState(
            targetValue = (targetIndex * 32).dp,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 450f),
            label = "audiobook_center_mode_thumb"
        )
        Box(Modifier.padding(3.dp)) {
            Box(
                Modifier
                    .offset(x = selectionOffset)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderModeChip(
                    selected = centerMode == AudiobookCenterMode.COVER,
                    iconRes = R.drawable.ic_headphones,
                    contentDesc = stringResource(R.string.tts_fullscreen_mode_cover),
                    onClick = { onSelectCenterMode(AudiobookCenterMode.COVER) }
                )
                if (showChaptersTab) {
                    HeaderModeChip(
                        selected = centerMode == AudiobookCenterMode.CHAPTERS,
                        iconRes = R.drawable.ic_menu_rounded_24px,
                        contentDesc = stringResource(R.string.chapters),
                        onClick = { onSelectCenterMode(AudiobookCenterMode.CHAPTERS) }
                    )
                }
                HeaderModeChip(
                    selected = centerMode == AudiobookCenterMode.BOOKMARKS,
                    iconRes = R.drawable.ic_bookmark_rounded_24px,
                    contentDesc = stringResource(R.string.audiobook_bookmarks_tab),
                    onClick = { onSelectCenterMode(AudiobookCenterMode.BOOKMARKS) }
                )
            }
        }
    }
}

@Composable
private fun HeaderModeChip(
    selected: Boolean,
    iconRes: Int,
    contentDesc: String,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.94f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 450f),
        label = "audiobook_mode_icon_scale"
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "audiobook_mode_icon_fg"
    )
    Surface(
        onClick = onClick,
        modifier = Modifier.size(30.dp),
        shape = CircleShape,
        color = Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDesc,
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                tint = foreground
            )
        }
    }
}

@Composable
internal fun AudiobookCenterStage(
    centerMode: AudiobookCenterMode,
    book: Book,
    playing: Boolean,
    chapters: List<AudiobookChapter>,
    currentChapterIndex: Int,
    bookmarks: List<AudiobookBookmark>,
    compactHeight: Boolean,
    landscape: Boolean = false,
    explicitCoverSide: Dp? = null,
    onSelectMode: (AudiobookCenterMode) -> Unit,
    onSelectChapter: (Int) -> Unit,
    onJumpToBookmark: (AudiobookBookmark) -> Unit,
    onEditBookmark: (AudiobookBookmark) -> Unit,
    onDeleteBookmark: (Int) -> Unit
) {
    AnimatedContent(
        targetState = centerMode,
        transitionSpec = {
            val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
            (fadeIn(tween(240, delayMillis = 30)) +
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { direction * it / 8 } +
                scaleIn(tween(300), initialScale = 0.97f)) togetherWith
                (fadeOut(tween(160)) +
                    slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -direction * it / 10 })
        },
        modifier = Modifier.fillMaxSize(),
        label = "audiobook_center_stage"
    ) { mode ->
        when (mode) {
            AudiobookCenterMode.COVER -> AudiobookCoverStage(
                book = book,
                playing = playing,
                compactHeight = compactHeight,
                landscape = landscape,
                explicitCoverSide = explicitCoverSide,
                onTapCover = {
                    if (chapters.size > 1) {
                        onSelectMode(AudiobookCenterMode.CHAPTERS)
                    } else {
                        onSelectMode(AudiobookCenterMode.BOOKMARKS)
                    }
                }
            )

            AudiobookCenterMode.CHAPTERS -> AudiobookChaptersStage(
                chapters = chapters,
                currentChapterIndex = currentChapterIndex,
                onSelectChapter = { idx ->
                    onSelectChapter(idx)
                    onSelectMode(AudiobookCenterMode.COVER)
                }
            )

            AudiobookCenterMode.BOOKMARKS -> AudiobookBookmarksStage(
                bookmarks = bookmarks,
                onJump = { bm ->
                    onJumpToBookmark(bm)
                    onSelectMode(AudiobookCenterMode.COVER)
                },
                onEdit = onEditBookmark,
                onDelete = onDeleteBookmark
            )
        }
    }
}

@Composable
private fun AudiobookCoverStage(
    book: Book,
    playing: Boolean,
    compactHeight: Boolean,
    landscape: Boolean,
    explicitCoverSide: Dp?,
    onTapCover: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "audiobook_cover_scale"
    )
    val elevation by animateDpAsState(
        targetValue = if (playing) 16.dp else 6.dp,
        animationSpec = tween(250),
        label = "audiobook_cover_elevation"
    )
    val corner by animateDpAsState(
        targetValue = if (playing) 28.dp else 20.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "audiobook_cover_corner"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = if (landscape) Alignment.Center else BiasAlignment(0f, -0.05f)
        ) {
            val side = explicitCoverSide ?: if (landscape) {
                minOf(
                    (maxWidth * 0.92f).coerceAtLeast(48.dp),
                    (maxHeight * 0.90f).coerceAtLeast(48.dp),
                    340.dp
                )
            } else {
                minOf(
                    (maxWidth * 0.86f).coerceAtLeast(48.dp),
                    (maxHeight * 0.90f).coerceAtLeast(48.dp),
                    if (compactHeight) 236.dp else 296.dp
                )
            }
            val coverShape = RoundedCornerShape(corner)
            Surface(
                onClick = onTapCover,
                shape = coverShape,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(side)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = elevation,
                        shape = coverShape,
                        ambientColor = MaterialTheme.colorScheme.primary,
                        spotColor = MaterialTheme.colorScheme.primary
                    )
            ) {
                if (book.coverImage != null) {
                    AsyncCoverImage(
                        uri = book.coverImage,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    )
                                )
                            )
                            .padding(if (side < 180.dp) 14.dp else 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_headphones),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                modifier = Modifier.size((side * 0.24f).coerceIn(36.dp, 64.dp))
                            )
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        if (!landscape) {
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AudiobookChaptersStage(
    chapters: List<AudiobookChapter>,
    currentChapterIndex: Int,
    onSelectChapter: (Int) -> Unit
) {
    if (chapters.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.no_chapters),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(currentChapterIndex, chapters.size) {
        if (currentChapterIndex in chapters.indices) {
            listState.animateScrollToItem((currentChapterIndex - 1).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(chapters, key = { idx, ch -> "${ch.id}_$idx" }) { index, chapter ->
            val selected = index == currentChapterIndex
            Surface(
                onClick = { onSelectChapter(index) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (chapter.durationMs > 0L) {
                            Text(
                                text = formatTtsDuration(chapter.durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Text(
                        text = formatTtsDuration(chapter.bookStartMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudiobookBookmarksStage(
    bookmarks: List<AudiobookBookmark>,
    onJump: (AudiobookBookmark) -> Unit,
    onEdit: (AudiobookBookmark) -> Unit,
    onDelete: (Int) -> Unit
) {
    if (bookmarks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bookmark_add),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = stringResource(R.string.audiobook_bookmarks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(bookmarks, key = { it.id }) { bookmark ->
            Surface(
                onClick = { onJump(bookmark) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = formatTtsDuration(bookmark.bookPositionMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bookmark.chapterTitle.ifBlank {
                                stringResource(R.string.bookmark)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!bookmark.note.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = bookmark.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { onEdit(bookmark) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit_rounded_24px),
                            contentDescription = stringResource(R.string.edit_annotation),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { onDelete(bookmark.id) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete_rounded_24px),
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
