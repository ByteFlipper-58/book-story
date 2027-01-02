/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.library

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.category.CategoryWithBooks
import com.byteflipper.everbook.presentation.core.components.top_bar.CapsuleEdge
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveCapsuleIconButton
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveFilterToggleButton
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveSearchTopBar
import com.byteflipper.everbook.ui.library.LibraryEvent

@Composable
fun LibraryTopBar(
    selectedItemsCount: Int,
    hasSelectedItems: Boolean,
    showBookCount: Boolean,
    showCategoryTabs: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    bookCount: Int,
    focusRequester: FocusRequester,
    pagerState: PagerState,
    isLoading: Boolean,
    isRefreshing: Boolean,
    categories: List<CategoryWithBooks>,
    searchVisibility: (LibraryEvent.OnSearchVisibility) -> Unit,
    requestFocus: (LibraryEvent.OnRequestFocus) -> Unit,
    searchQueryChange: (LibraryEvent.OnSearchQueryChange) -> Unit,
    search: (LibraryEvent.OnSearch) -> Unit,
    clearSelectedBooks: (LibraryEvent.OnClearSelectedBooks) -> Unit,
    showCategoriesDialog: (LibraryEvent.OnShowCategoriesDialog) -> Unit,
    showDeleteDialog: (LibraryEvent.OnShowDeleteDialog) -> Unit,
    showFilterBottomSheet: (LibraryEvent.OnShowFilterBottomSheet) -> Unit
) {
    val currentCategory = remember(categories, pagerState.currentPage) {
        derivedStateOf { categories.getOrNull(pagerState.currentPage) }
    }

    val titleText = if (showCategoryTabs) {
        stringResource(id = R.string.library_screen)
    } else {
        currentCategory.value?.title?.asString()
            ?: stringResource(id = R.string.library_screen)
    }

    val badgeText = if (showBookCount) {
        if (showCategoryTabs) {
            bookCount.toString()
        } else {
            currentCategory.value?.books?.size?.toString() ?: "0"
        }
    } else {
        null
    }

    ExpressiveSearchTopBar(
        title = titleText,
        badgeCount = badgeText,
        isScrolled = hasSelectedItems,
        showSearch = showSearch,
        searchQuery = searchQuery,
        focusRequester = focusRequester,
        onSearchVisibilityChange = { searchVisibility(LibraryEvent.OnSearchVisibility(it)) },
        onRequestFocus = { requestFocus(LibraryEvent.OnRequestFocus(focusRequester)) },
        onSearchQueryChange = { searchQueryChange(LibraryEvent.OnSearchQueryChange(it)) },
        onSearch = { search(LibraryEvent.OnSearch) },
        hasSelectedItems = hasSelectedItems,
        selectionTitle = pluralStringResource(
            id = R.plurals.selected_items_count_query,
            count = selectedItemsCount.coerceAtLeast(1),
            selectedItemsCount.coerceAtLeast(1)
        ),
        onClearSelection = { clearSelectedBooks(LibraryEvent.OnClearSelectedBooks) },
        idleActions = {
            ExpressiveFilterToggleButton(
                contentDescription = R.string.filter_content_desc,
                onClick = { showFilterBottomSheet(LibraryEvent.OnShowFilterBottomSheet) }
            )
        },
        selectionActions = {
            ExpressiveCapsuleIconButton(
                icon = R.drawable.ic_move_up_rounded_24px,
                edge = CapsuleEdge.Start,
                contentDescription = R.string.move_books_content_desc,
                enabled = !isLoading && !isRefreshing,
                onClick = { showCategoriesDialog(LibraryEvent.OnShowCategoriesDialog) }
            )
            ExpressiveCapsuleIconButton(
                icon = R.drawable.ic_delete_rounded_24px,
                edge = CapsuleEdge.End,
                contentDescription = R.string.delete_books_content_desc,
                enabled = !isLoading && !isRefreshing,
                onClick = { showDeleteDialog(LibraryEvent.OnShowDeleteDialog) }
            )
        },
        bottomContent = {
            if (showCategoryTabs) {
                LibraryTabs(
                    categories = categories,
                    pagerState = pagerState,
                    showBookCount = showBookCount
                )
            }
        }
    )
}
