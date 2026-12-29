/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.history

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshState
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.byteflipper.everbook.domain.history.GroupedHistory
import com.byteflipper.everbook.presentation.core.components.common.Snackbar
import com.byteflipper.everbook.presentation.core.components.top_bar.FloatingTopBarHost
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavBottomInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavStartInset
import com.byteflipper.everbook.ui.history.HistoryEvent

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun HistoryScaffold(
    refreshState: PullRefreshState,
    snackbarState: SnackbarHostState,
    history: List<GroupedHistory>,
    listState: LazyListState,
    canScrollBackward: Boolean,
    showSearch: Boolean,
    isLoading: Boolean,
    isRefreshing: Boolean,
    historyIsEmpty: Boolean,
    focusRequester: FocusRequester,
    searchQuery: String,
    searchVisibility: (HistoryEvent.OnSearchVisibility) -> Unit,
    requestFocus: (HistoryEvent.OnRequestFocus) -> Unit,
    searchQueryChange: (HistoryEvent.OnSearchQueryChange) -> Unit,
    deleteHistoryEntry: (HistoryEvent.OnDeleteHistoryEntry) -> Unit,
    showDeleteWholeHistoryDialog: (HistoryEvent.OnShowDeleteWholeHistoryDialog) -> Unit,
    search: (HistoryEvent.OnSearch) -> Unit,
    navigateToBookInfo: (Int) -> Unit,
    navigateToReader: (Int) -> Unit
) {
    val floatingStartInset = LocalFloatingNavStartInset.current
    val floatingBottomInset = LocalFloatingNavBottomInset.current
    Scaffold(
        Modifier
            .fillMaxSize()
            .pullRefresh(refreshState),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Snackbar(
                modifier = Modifier.padding(
                    start = floatingStartInset,
                    bottom = floatingBottomInset
                ),
                snackbarState = snackbarState
            )
        }
    ) { _ ->
        FloatingTopBarHost(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                HistoryTopBar(
                    canScrollBackward = canScrollBackward,
                    showSearch = showSearch,
                    isLoading = isLoading,
                    isRefreshing = isRefreshing,
                    historyIsNotEmpty = !historyIsEmpty,
                    focusRequester = focusRequester,
                    searchQuery = searchQuery,
                    searchVisibility = searchVisibility,
                    requestFocus = requestFocus,
                    searchQueryChange = searchQueryChange,
                    showDeleteWholeHistoryDialog = showDeleteWholeHistoryDialog,
                    search = search
                )
            }
        ) {
            HistoryLayout(
                listState = listState,
                history = history,
                snackbarState = snackbarState,
                isLoading = isLoading,
                isRefreshing = isRefreshing,
                deleteHistoryEntry = deleteHistoryEntry,
                navigateToBookInfo = navigateToBookInfo,
                navigateToReader = navigateToReader
            )

            HistoryEmptyPlaceholder(
                isLoading = isLoading,
                isRefreshing = isRefreshing,
                isHistoryEmpty = historyIsEmpty
            )

            HistoryRefreshIndicator(
                isRefreshing = isRefreshing,
                refreshState = refreshState
            )
        }
    }
}