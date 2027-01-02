/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.history

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.top_bar.CapsuleEdge
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveCapsuleIconButton
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveSearchTopBar
import com.byteflipper.everbook.ui.history.HistoryEvent

@Composable
fun HistoryTopBar(
    canScrollBackward: Boolean,
    showSearch: Boolean,
    isLoading: Boolean,
    isRefreshing: Boolean,
    historyIsNotEmpty: Boolean,
    focusRequester: FocusRequester,
    searchQuery: String,
    searchVisibility: (HistoryEvent.OnSearchVisibility) -> Unit,
    requestFocus: (HistoryEvent.OnRequestFocus) -> Unit,
    searchQueryChange: (HistoryEvent.OnSearchQueryChange) -> Unit,
    showDeleteWholeHistoryDialog: (HistoryEvent.OnShowDeleteWholeHistoryDialog) -> Unit,
    search: (HistoryEvent.OnSearch) -> Unit,
) {
    val deleteEnabled = !isLoading && !isRefreshing && historyIsNotEmpty

    ExpressiveSearchTopBar(
        title = stringResource(id = R.string.history_screen),
        isScrolled = canScrollBackward,
        showSearch = showSearch,
        searchQuery = searchQuery,
        focusRequester = focusRequester,
        onSearchVisibilityChange = { searchVisibility(HistoryEvent.OnSearchVisibility(it)) },
        onRequestFocus = { requestFocus(HistoryEvent.OnRequestFocus(focusRequester)) },
        onSearchQueryChange = { searchQueryChange(HistoryEvent.OnSearchQueryChange(it)) },
        onSearch = { search(HistoryEvent.OnSearch) },
        idleActions = {
            ExpressiveCapsuleIconButton(
                icon = R.drawable.ic_delete_sweep_rounded_24px,
                contentDescription = R.string.delete_whole_history_content_desc,
                enabled = deleteEnabled,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                edge = CapsuleEdge.Start,
                onClick = {
                    showDeleteWholeHistoryDialog(
                        HistoryEvent.OnShowDeleteWholeHistoryDialog
                    )
                }
            )
        }
    )
}