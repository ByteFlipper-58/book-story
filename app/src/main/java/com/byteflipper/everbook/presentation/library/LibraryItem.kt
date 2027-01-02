/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.library.book.SelectableBook
import com.byteflipper.everbook.domain.library.display.LibraryLayout
import com.byteflipper.everbook.domain.library.display.LibraryTitlePosition
import com.byteflipper.everbook.presentation.core.components.common.AsyncCoverImage
import com.byteflipper.everbook.presentation.core.components.common.CircularCheckbox
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.util.calculateProgress
import com.byteflipper.everbook.presentation.reader.formatTtsDuration
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius
import com.byteflipper.everbook.ui.theme.DefaultTransition

private val LibraryGridCoverShape = RoundedCornerShape(16.dp)
private val LibraryListCoverShape = RoundedCornerShape(10.dp)
private val LibraryDefaultListShape = RoundedCornerShape(SettingsCardOuterRadius)

@Composable
fun LibraryItem(
    book: SelectableBook,
    layout: LibraryLayout,
    listShape: RoundedCornerShape = LibraryDefaultListShape,
    hasSelectedItems: Boolean,
    titlePosition: LibraryTitlePosition,
    readButton: Boolean,
    showProgress: Boolean,
    selectBook: (select: Boolean?) -> Unit,
    navigateToBookInfo: () -> Unit,
    navigateToReader: () -> Unit
) {
    when (layout) {
        LibraryLayout.LIST -> LibraryListItem(
            book = book,
            shape = listShape,
            hasSelectedItems = hasSelectedItems,
            readButton = readButton,
            showProgress = showProgress,
            selectBook = selectBook,
            navigateToBookInfo = navigateToBookInfo,
            navigateToReader = navigateToReader
        )

        LibraryLayout.GRID -> LibraryGridItem(
            book = book,
            hasSelectedItems = hasSelectedItems,
            titlePosition = titlePosition,
            readButton = readButton,
            showProgress = showProgress,
            selectBook = selectBook,
            navigateToBookInfo = navigateToBookInfo,
            navigateToReader = navigateToReader
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryGridItem(
    book: SelectableBook,
    hasSelectedItems: Boolean,
    titlePosition: LibraryTitlePosition,
    readButton: Boolean,
    showProgress: Boolean,
    selectBook: (select: Boolean?) -> Unit,
    navigateToBookInfo: () -> Unit,
    navigateToReader: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val selectionScale by animateFloatAsState(
        targetValue = if (book.selected) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "LibraryGridSelectionScale"
    )
    val coverBorderColor by animateColorAsState(
        targetValue = if (book.selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "LibraryGridCoverBorder"
    )
    val belowFontColor by animateColorAsState(
        targetValue = if (book.selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "LibraryGridTitleColor"
    )

    val drawScrim = titlePosition == LibraryTitlePosition.INSIDE
    // Build the scrim gradient once instead of inside drawWithContent, which would allocate a
    // fresh Brush + native Shader on every draw frame for every visible grid item.
    // A stable Brush lets Compose's ShaderBrush cache the shader across frames.
    val scrimBrush = remember(drawScrim) {
        if (drawScrim) {
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.32f to Color.Black.copy(alpha = 0.24f),
                1f to Color.Black.copy(alpha = 0.72f)
            )
        } else {
            null
        }
    }

    val progress = remember(book.data.progress) {
        "${book.data.progress.calculateProgress(1)}%"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(1f / 1.5f)
                .fillMaxWidth()
                .clip(LibraryGridCoverShape)
                .background(MaterialTheme.colorScheme.surfaceContainer, LibraryGridCoverShape)
                .border(
                    width = if (book.selected) 2.5.dp else 0.5.dp,
                    color = coverBorderColor,
                    shape = LibraryGridCoverShape
                )
                .combinedClickable(
                    onClick = {
                        if (hasSelectedItems) selectBook(null)
                        else navigateToBookInfo()
                    },
                    onLongClick = {
                        if (!hasSelectedItems) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectBook(true)
                        }
                    }
                )
        ) {
            if (book.data.coverImage != null) {
                AsyncCoverImage(
                    uri = book.data.coverImage,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(
                        if (book.data.isAudiobook) R.drawable.ic_headphones
                        else R.drawable.ic_image_rounded_24px
                    ),
                    contentDescription = stringResource(
                        id = R.string.cover_image_not_found_content_desc
                    ),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(if (book.data.isAudiobook) 0.42f else 0.52f)
                        .aspectRatio(1f),
                    tint = if (book.data.isAudiobook) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.68f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
                    }
                )
            }

            if (book.selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                )
            }

            if (showProgress) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
                ) {
                    StyledText(
                        text = progress,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        maxLines = 1
                    )
                }
            }

            DefaultTransition(
                visible = hasSelectedItems,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
            ) {
                CircularCheckbox(
                    selected = book.selected,
                    containerColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    size = 15.dp
                )
            }

            DefaultTransition(
                visible = !hasSelectedItems && book.data.isAudiobook,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_headphones),
                        contentDescription = stringResource(R.string.audiobook_badge_content_desc),
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            val showBottomReadButton = readButton && !hasSelectedItems
            if (drawScrim || showBottomReadButton) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .drawWithContent {
                            scrimBrush?.let { drawRect(brush = it) }
                            drawContent()
                        }
                        .padding(
                            start = 8.dp,
                            end = 7.dp,
                            top = if (drawScrim) 18.dp else 6.dp,
                            bottom = 7.dp
                        ),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.End
                ) {
                    if (drawScrim) {
                        StyledText(
                            text = book.data.title,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = if (showBottomReadButton) 6.dp else 0.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.94f),
                                lineHeight = 16.sp
                            ),
                            maxLines = 2
                        )
                    }

                    if (showBottomReadButton) {
                        FilledIconButton(
                            onClick = navigateToReader,
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_play_arrow_rounded_24px),
                                contentDescription = stringResource(
                                    id = R.string.continue_reading_content_desc
                                ),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        if (titlePosition == LibraryTitlePosition.BELOW) {
            Spacer(modifier = Modifier.height(6.dp))
            StyledText(
                text = book.data.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (book.selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = belowFontColor,
                    lineHeight = 17.sp
                ),
                minLines = 2,
                maxLines = 2
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryListItem(
    book: SelectableBook,
    shape: RoundedCornerShape,
    hasSelectedItems: Boolean,
    readButton: Boolean,
    showProgress: Boolean,
    selectBook: (select: Boolean?) -> Unit,
    navigateToBookInfo: () -> Unit,
    navigateToReader: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val containerColor by animateColorAsState(
        targetValue = if (book.selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "LibraryListContainerColor"
    )
    val titleColor = if (book.selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (book.selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val progress = remember(book.data.progress) {
        "${book.data.progress.calculateProgress(1)}%"
    }
    val authorText = book.data.author.asString().trim()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = if (book.selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (hasSelectedItems) selectBook(null)
                        else navigateToBookInfo()
                    },
                    onLongClick = {
                        if (!hasSelectedItems) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectBook(true)
                        }
                    }
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(72.dp)
                    .clip(LibraryListCoverShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, LibraryListCoverShape)
                    .border(
                        width = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = LibraryListCoverShape
                    )
            ) {
                if (book.data.coverImage != null) {
                    AsyncCoverImage(
                        uri = book.data.coverImage,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (book.data.isAudiobook) R.drawable.ic_headphones
                            else R.drawable.ic_image_rounded_24px
                        ),
                        contentDescription = stringResource(
                            id = R.string.cover_image_not_found_content_desc
                        ),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(if (book.data.isAudiobook) 0.5f else 0.58f)
                            .aspectRatio(1f),
                        tint = if (book.data.isAudiobook) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                        }
                    )
                }

                if (book.data.isAudiobook && book.data.coverImage != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_headphones),
                            contentDescription = stringResource(R.string.audiobook_badge_content_desc),
                            modifier = Modifier.size(11.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                StyledText(
                    text = book.data.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                        lineHeight = 19.sp
                    ),
                    maxLines = 2
                )

                if (authorText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    StyledText(
                        text = authorText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = secondaryTextColor
                        ),
                        maxLines = 1
                    )
                }

                if (book.data.isAudiobook && book.data.audioDurationMs > 0L) {
                    val totalMs = book.data.audioDurationMs
                    val rawRemaining = (totalMs * (1f - book.data.progress.coerceIn(0f, 1f))).toLong()
                    val durationLabel = if (book.data.progress > 0.005f && book.data.progress < 0.99f) {
                        val adj = AudiobookTimeline.adjustedDurationMs(
                            rawRemaining,
                            book.data.audioPlaybackSpeed
                        )
                        stringResource(R.string.audiobook_time_left_short, formatTtsDuration(adj))
                    } else {
                        formatTtsDuration(totalMs)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_headphones),
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (book.selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        StyledText(
                            text = durationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                color = secondaryTextColor
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            if (showProgress) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = if (book.selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    StyledText(
                        text = progress,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            color = if (book.selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        ),
                        maxLines = 1
                    )
                }
            }

            if (hasSelectedItems) {
                Spacer(modifier = Modifier.width(10.dp))
                CircularCheckbox(
                    selected = book.selected,
                    containerColor = MaterialTheme.colorScheme.onPrimary,
                    size = 16.dp
                )
            } else if (readButton) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = navigateToReader,
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_arrow_rounded_24px),
                        contentDescription = stringResource(id = R.string.continue_reading_content_desc),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
