/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.browse.display.BrowseLayout
import com.byteflipper.everbook.presentation.core.components.top_bar.CapsuleEdge
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveCapsuleIconButton
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveFilterToggleButton
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveSearchTopBar
import com.byteflipper.everbook.presentation.core.constants.provideAudioExtensions
import com.byteflipper.everbook.ui.browse.BrowseEvent

@Composable
fun BrowseTopBar(
    files: List<SelectableFile>,
    layout: BrowseLayout,
    includedFilterItems: List<String>,
    canScrollBackList: Boolean,
    canScrollBackGrid: Boolean,
    hasSelectedItems: Boolean,
    selectedItemsCount: Int,
    showSearch: Boolean,
    searchQuery: String,
    focusRequester: FocusRequester,
    searchVisibility: (BrowseEvent.OnSearchVisibility) -> Unit,
    searchQueryChange: (BrowseEvent.OnSearchQueryChange) -> Unit,
    search: (BrowseEvent.OnSearch) -> Unit,
    requestFocus: (BrowseEvent.OnRequestFocus) -> Unit,
    clearSelectedFiles: (BrowseEvent.OnClearSelectedFiles) -> Unit,
    selectFiles: (BrowseEvent.OnSelectFiles) -> Unit,
    showFilterBottomSheet: (BrowseEvent.OnShowFilterBottomSheet) -> Unit,
    showAddDialog: (BrowseEvent.OnShowAddDialog) -> Unit
) {
    val isScrolled = remember(layout, canScrollBackList, canScrollBackGrid) {
        derivedStateOf {
            when (layout) {
                BrowseLayout.GRID -> canScrollBackGrid
                BrowseLayout.LIST -> canScrollBackList
            }
        }
    }

    val allSelected = remember(files, includedFilterItems) {
        val selectable = files.filter { file ->
            includedFilterItems.isEmpty() || if (file.data.isDirectory) {
                includedFilterItems.any { it in provideAudioExtensions() }
            } else {
                includedFilterItems.any { file.data.path.endsWith(it, ignoreCase = true) }
            }
        }
        selectable.isNotEmpty() && selectable.all { it.selected }
    }

    ExpressiveSearchTopBar(
        title = stringResource(id = R.string.browse_screen),
        isScrolled = isScrolled.value,
        showSearch = showSearch,
        searchQuery = searchQuery,
        focusRequester = focusRequester,
        onSearchVisibilityChange = { searchVisibility(BrowseEvent.OnSearchVisibility(it)) },
        onRequestFocus = { requestFocus(BrowseEvent.OnRequestFocus(focusRequester)) },
        onSearchQueryChange = { searchQueryChange(BrowseEvent.OnSearchQueryChange(it)) },
        onSearch = { search(BrowseEvent.OnSearch) },
        hasSelectedItems = hasSelectedItems,
        selectionTitle = pluralStringResource(
            id = R.plurals.selected_items_count_query,
            count = selectedItemsCount.coerceAtLeast(1),
            selectedItemsCount.coerceAtLeast(1)
        ),
        onClearSelection = { clearSelectedFiles(BrowseEvent.OnClearSelectedFiles) },
        idleActions = {
            ExpressiveFilterToggleButton(
                contentDescription = R.string.filter_content_desc,
                onClick = { showFilterBottomSheet(BrowseEvent.OnShowFilterBottomSheet) }
            )
        },
        selectionActions = {
            ExpressiveCapsuleIconButton(
                icon = if (allSelected) R.drawable.ic_deselect_rounded_24px
                else R.drawable.ic_select_all_rounded_24px,
                contentDescription = if (allSelected) R.string.deselect_all_files_content_desc
                else R.string.select_all_files_content_desc,
                edge = CapsuleEdge.Start,
                onClick = {
                    if (allSelected) {
                        clearSelectedFiles(BrowseEvent.OnClearSelectedFiles)
                        return@ExpressiveCapsuleIconButton
                    }
                    selectFiles(
                        BrowseEvent.OnSelectFiles(
                            includedFileFormats = includedFilterItems,
                            files = files
                        )
                    )
                }
            )
            ExpressiveCapsuleIconButton(
                icon = R.drawable.ic_check_rounded_24px,
                edge = CapsuleEdge.End,
                contentDescription = R.string.add_files_content_desc,
                onClick = { showAddDialog(BrowseEvent.OnShowAddDialog) }
            )
        }
    )
}
