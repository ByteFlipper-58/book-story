/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.library.category.CategoryWithBooks
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavStartInset
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryTabs(
    categories: List<CategoryWithBooks>,
    pagerState: PagerState,
    showBookCount: Boolean,
) {
    val scope = rememberCoroutineScope()
    if (categories.isEmpty()) return

    val safeIndex = pagerState.currentPage.coerceIn(0, categories.lastIndex)
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val floatingStartInset = LocalFloatingNavStartInset.current

    LaunchedEffect(safeIndex) {
        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val targetInfo = visibleItems.firstOrNull { it.index == safeIndex }
        val viewportStart = listState.layoutInfo.viewportStartOffset
        val viewportEnd = listState.layoutInfo.viewportEndOffset
        val isFullyVisible = targetInfo != null &&
            targetInfo.offset >= viewportStart &&
            (targetInfo.offset + targetInfo.size) <= viewportEnd
        if (!isFullyVisible) {
            listState.animateScrollToItem(index = safeIndex, scrollOffset = -48)
        }
    }

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = 14.dp + floatingStartInset,
            end = 14.dp,
            top = 2.dp,
            bottom = if (compactHeight) 4.dp else 6.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(
            space = ButtonGroupDefaults.ConnectedSpaceBetween,
            alignment = Alignment.CenterHorizontally
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(
            items = categories,
            key = { index, item -> "${index}_${item.id}" }
        ) { index, tabItem ->
            val isSelected = safeIndex == index
            val shapes = when {
                categories.size == 1 -> ToggleButtonShapes(
                    shape = CircleShape,
                    pressedShape = RoundedCornerShape(12.dp),
                    checkedShape = CircleShape
                )

                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == categories.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }

            FilledTonalToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    }
                },
                shapes = shapes,
                colors = FilledTonalToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                contentPadding = PaddingValues(
                    horizontal = 14.dp,
                    vertical = if (compactHeight) 4.dp else 6.dp
                ),
                modifier = Modifier.height(if (compactHeight) 34.dp else 38.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StyledText(
                        text = tabItem.title.asString(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                    if (showBookCount) {
                        Spacer(modifier = Modifier.width(6.dp))
                        StyledText(
                            text = tabItem.books.count().toString(),
                            modifier = Modifier
                                .background(
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    shape = CircleShape
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
