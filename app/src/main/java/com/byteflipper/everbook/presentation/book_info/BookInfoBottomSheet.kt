/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.runtime.Composable
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.util.BottomSheet
import com.byteflipper.everbook.ui.book_info.BookInfoEvent
import com.byteflipper.everbook.ui.book_info.BookInfoScreen
import com.byteflipper.everbook.ui.book_info.BookMetadataSearchUiState

@Composable
fun BookInfoBottomSheet(
    bottomSheet: BottomSheet?,
    book: Book,
    canResetCover: Boolean,
    metadataSearch: BookMetadataSearchUiState,
    showTitleDialog: (BookInfoEvent.OnShowTitleDialog) -> Unit,
    showAuthorDialog: (BookInfoEvent.OnShowAuthorDialog) -> Unit,
    showSeriesDialog: (BookInfoEvent.OnShowSeriesDialog) -> Unit,
    showPathDialog: (BookInfoEvent.OnShowPathDialog) -> Unit,
    showMetadataSearchBottomSheet: (BookInfoEvent.OnShowMetadataSearchBottomSheet) -> Unit,
    changeMetadataSearchQuery: (BookInfoEvent.OnMetadataSearchQueryChange) -> Unit,
    changeMetadataAuthorQuery: (BookInfoEvent.OnMetadataAuthorQueryChange) -> Unit,
    clearMetadataAuthor: (BookInfoEvent.OnMetadataClearAuthor) -> Unit,
    changeMetadataSearchSource: (BookInfoEvent.OnMetadataSearchSourceFilterChange) -> Unit,
    submitMetadataSearch: (BookInfoEvent.OnMetadataSearchSubmit) -> Unit,
    changeMetadataApplyOptions: (BookInfoEvent.OnMetadataApplyOptionsChange) -> Unit,
    applyMetadataCandidate: (BookInfoEvent.OnApplyMetadataCandidate) -> Unit,
    changeCover: (BookInfoEvent.OnChangeCover) -> Unit,
    resetCover: (BookInfoEvent.OnResetCover) -> Unit,
    deleteCover: (BookInfoEvent.OnDeleteCover) -> Unit,
    checkCoverReset: (BookInfoEvent.OnCheckCoverReset) -> Unit,
    dismissBottomSheet: (BookInfoEvent.OnDismissBottomSheet) -> Unit
) {
    when (bottomSheet) {
        BookInfoScreen.CHANGE_COVER_BOTTOM_SHEET -> {
            BookInfoChangeCoverBottomSheet(
                book = book,
                canResetCover = canResetCover,
                showMetadataSearchBottomSheet = showMetadataSearchBottomSheet,
                changeCover = changeCover,
                resetCover = resetCover,
                deleteCover = deleteCover,
                checkCoverReset = checkCoverReset,
                dismissBottomSheet = dismissBottomSheet
            )
        }

        BookInfoScreen.DETAILS_BOTTOM_SHEET -> {
            BookInfoDetailsBottomSheet(
                book = book,
                showTitleDialog = showTitleDialog,
                showAuthorDialog = showAuthorDialog,
                showSeriesDialog = showSeriesDialog,
                showPathDialog = showPathDialog,
                dismissBottomSheet = dismissBottomSheet
            )
        }

        BookInfoScreen.METADATA_SEARCH_BOTTOM_SHEET -> {
            BookInfoMetadataSearchBottomSheet(
                book = book,
                searchState = metadataSearch,
                changeQuery = changeMetadataSearchQuery,
                changeAuthor = changeMetadataAuthorQuery,
                clearAuthor = clearMetadataAuthor,
                changeSource = changeMetadataSearchSource,
                submitSearch = submitMetadataSearch,
                changeApplyOptions = changeMetadataApplyOptions,
                applyCandidate = applyMetadataCandidate,
                dismissBottomSheet = dismissBottomSheet
            )
        }
    }
}