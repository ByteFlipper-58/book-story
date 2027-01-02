/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.common.AsyncCoverImage
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BookInfoLayoutInfoCover(
    book: Book,
    showChangeCoverBottomSheet: (BookInfoEvent.OnShowChangeCoverBottomSheet) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "BookInfoCoverScale"
    )
    val height = remember { 216.dp }
    val width = remember(height) { height * 0.67f }
    val coverShape = remember { RoundedCornerShape(20.dp) }
    val formatLabel = remember(book.filePath, book.isAudiobook) {
        if (book.isAudiobook) null else extractBookFormatBadge(book.filePath)
    }

    Box(
        modifier = Modifier
            .height(height)
            .width(width)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = coverShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showChangeCoverBottomSheet(BookInfoEvent.OnShowChangeCoverBottomSheet)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showChangeCoverBottomSheet(BookInfoEvent.OnShowChangeCoverBottomSheet)
                        }
                    )
            ) {
                if (book.coverImage != null) {
                    AsyncCoverImage(
                        uri = book.coverImage,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (book.isAudiobook) R.drawable.ic_headphones
                            else R.drawable.ic_auto_stories_rounded_24px
                        ),
                        contentDescription = stringResource(id = R.string.cover_image_not_found_content_desc),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                    )
                }

                if (book.isAudiobook) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f),
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_headphones),
                                contentDescription = stringResource(id = R.string.audiobook_badge_content_desc),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                } else if (!formatLabel.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        StyledText(
                            text = formatLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.4.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun extractBookFormatBadge(filePath: String): String? {
    val cleanName = filePath.substringAfterLast('/').substringAfterLast('\\').trim()
    if (cleanName.isBlank()) return null
    val lower = cleanName.lowercase()
    if (lower.endsWith(".fb2.zip")) return "FB2"
    val ext = cleanName.substringAfterLast('.', missingDelimiterValue = "").trim()
    if (ext.isBlank() || ext.length > 5) return null
    return ext.uppercase()
}