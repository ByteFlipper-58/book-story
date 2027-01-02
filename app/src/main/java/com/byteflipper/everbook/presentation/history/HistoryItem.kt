/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.history.History
import com.byteflipper.everbook.presentation.core.components.common.AsyncCoverImage
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.util.calculateProgress
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HistoryCoverShape = RoundedCornerShape(12.dp)
private val HistoryTitleShape = RoundedCornerShape(6.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LazyItemScope.HistoryItem(
    historyEntry: History,
    shape: RoundedCornerShape,
    bottomSpacing: Dp,
    isRefreshing: Boolean,
    onBodyClick: () -> Unit,
    onTitleClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val book = historyEntry.book ?: return
    val formattedTime = remember(historyEntry.time) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(historyEntry.time))
    }
    val progressText = remember(book.progress) {
        if (book.progress > 0f) "${book.progress.calculateProgress(1)}%" else null
    }
    val authorText = book.author.asString().trim()
    var deleted by remember(historyEntry.id) { mutableStateOf(false) }

    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    // Non-saveable state so restoring an entry via Undo always re-enters Settled at offset 0.
    val dismissState = remember(historyEntry.id) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            positionalThreshold = positionalThreshold
        )
    }
    val errorColor = MaterialTheme.colorScheme.error
    val mutedDeleteColor = lerp(MaterialTheme.colorScheme.onSurfaceVariant, errorColor, 0.58f)
    val mutedDeleteContainer = lerp(
        MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.colorScheme.errorContainer,
        0.14f
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier
            .animateItem(
                fadeInSpec = null,
                placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                fadeOutSpec = null
            )
            .fillMaxWidth()
            .padding(
                start = SettingsSectionHorizontalPadding,
                end = SettingsSectionHorizontalPadding,
                bottom = bottomSpacing
            ),
        enableDismissFromStartToEnd = false,
        gesturesEnabled = !deleted,
        onDismiss = { direction ->
            if (direction == SwipeToDismissBoxValue.EndToStart && !deleted) {
                deleted = true
                onDeleteClick()
            }
        },
        backgroundContent = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(mutedDeleteContainer),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_rounded_24px),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 24.dp)
                            .size(22.dp),
                        tint = mutedDeleteColor
                    )
                }
            }
        }
    ) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isRefreshing) {
                    onBodyClick()
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(78.dp)
                    .clip(HistoryCoverShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, HistoryCoverShape)
                    .border(
                        width = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = HistoryCoverShape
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
                            else R.drawable.ic_image_rounded_24px
                        ),
                        contentDescription = stringResource(
                            id = R.string.cover_image_not_found_content_desc
                        ),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(if (book.isAudiobook) 0.5f else 0.58f)
                            .aspectRatio(1f),
                        tint = if (book.isAudiobook) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                        }
                    )
                }

                if (book.isAudiobook && book.coverImage != null) {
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
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f)
            ) {
                StyledText(
                    text = book.title,
                    modifier = Modifier
                        .clip(HistoryTitleShape)
                        .clickable(
                            enabled = !isRefreshing,
                            onClick = onTitleClick
                        )
                        .padding(vertical = 1.dp),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 19.sp
                    ),
                    maxLines = 2
                )

                if (authorText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    StyledText(
                        text = authorText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_schedule_rounded_24px),
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                    StyledText(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1
                    )
                    if (progressText != null) {
                        StyledText(
                            text = "·",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.outline
                            ),
                            maxLines = 1
                        )
                        StyledText(
                            text = progressText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = MaterialTheme.colorScheme.primary
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            enabled = !deleted,
                            role = Role.Button,
                            onClick = {
                                deleted = true
                                onDeleteClick()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_rounded_24px),
                        contentDescription = stringResource(
                            id = R.string.delete_history_element_content_desc
                        ),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    }
}
