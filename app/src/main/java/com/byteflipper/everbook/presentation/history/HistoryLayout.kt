/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.history.GroupedHistory
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.constants.providePrimaryScrollbar
import com.byteflipper.everbook.presentation.core.util.LocalActivity
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavBottomInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavStartInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingTopBarInset
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.byteflipper.everbook.ui.history.HistoryEvent
import com.byteflipper.everbook.ui.theme.DefaultTransition

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryLayout(
    listState: LazyListState,
    history: List<GroupedHistory>,
    snackbarState: SnackbarHostState,
    isLoading: Boolean,
    isRefreshing: Boolean,
    deleteHistoryEntry: (HistoryEvent.OnDeleteHistoryEntry) -> Unit,
    navigateToBookInfo: (Int) -> Unit,
    navigateToReader: (Int) -> Unit,
) {
    val context = LocalActivity.current
    val floatingStartInset = LocalFloatingNavStartInset.current
    val floatingTopInset = LocalFloatingTopBarInset.current
    val floatingBottomInset = LocalFloatingNavBottomInset.current

    DefaultTransition(visible = !isLoading) {
        LazyColumnWithScrollbar(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = floatingStartInset,
                top = floatingTopInset + 6.dp,
                bottom = floatingBottomInset + 16.dp
            ),
            scrollbarSettings = providePrimaryScrollbar(false)
        ) {
            history.forEachIndexed { index, groupedHistory ->
                item(key = "header:${groupedHistory.title}") {
                    HistoryDateHeader(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            fadeOutSpec = null
                        ),
                        title = when (groupedHistory.title) {
                            "today" -> stringResource(id = R.string.today)
                            "yesterday" -> stringResource(id = R.string.yesterday)
                            else -> groupedHistory.title
                        },
                        count = groupedHistory.history.size,
                        isFirst = index == 0
                    )
                }

                itemsIndexed(
                    items = groupedHistory.history,
                    key = { _, it -> "${groupedHistory.title}:${it.bookId}" }
                ) { itemIndex, historyEntry ->
                    HistoryItem(
                        historyEntry = historyEntry,
                        shape = settingsSegmentedShape(
                            index = itemIndex,
                            count = groupedHistory.history.size
                        ),
                        bottomSpacing = if (itemIndex < groupedHistory.history.lastIndex) {
                            SettingsCardGap
                        } else {
                            0.dp
                        },
                        isRefreshing = isRefreshing,
                        onBodyClick = {
                            navigateToBookInfo(historyEntry.bookId)
                        },
                        onTitleClick = {
                            navigateToReader(historyEntry.bookId)
                        },
                        onDeleteClick = {
                            deleteHistoryEntry(
                                HistoryEvent.OnDeleteHistoryEntry(
                                    history = historyEntry,
                                    snackbarState = snackbarState,
                                    context = context,
                                )
                            )
                        }
                    )
                }
            }

            item(key = "history_bottom_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HistoryDateHeader(
    title: String,
    count: Int,
    isFirst: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = SettingsSectionHorizontalPadding + 8.dp,
                end = SettingsSectionHorizontalPadding + 4.dp,
                top = if (isFirst) 6.dp else 20.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StyledText(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall.copy(
                lineBreak = LineBreak.Heading,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            ),
            maxLines = 1
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            StyledText(
                text = count.toString(),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 1
            )
        }
    }
}