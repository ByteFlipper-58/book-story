/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.library.custom_category.Category
import com.byteflipper.everbook.domain.util.BottomSheet
import com.byteflipper.everbook.domain.util.Dialog
import com.byteflipper.everbook.ui.book_info.BookInfoEvent
import com.byteflipper.everbook.ui.book_info.BookMetadataSearchUiState

@Composable
fun BookInfoContent(
    book: Book,
    bottomSheet: BottomSheet?,
    dialog: Dialog?,
    listState: LazyListState,
    categories: List<com.byteflipper.everbook.domain.library.custom_category.Category>,
    canResetCover: Boolean,
    metadataSearch: BookMetadataSearchUiState,
    showChangeCoverBottomSheet: (BookInfoEvent.OnShowChangeCoverBottomSheet) -> Unit,
    showDetailsBottomSheet: (BookInfoEvent.OnShowDetailsBottomSheet) -> Unit,
    showMetadataSearchBottomSheet: (BookInfoEvent.OnShowMetadataSearchBottomSheet) -> Unit,
    changeMetadataSearchQuery: (BookInfoEvent.OnMetadataSearchQueryChange) -> Unit,
    changeMetadataAuthorQuery: (BookInfoEvent.OnMetadataAuthorQueryChange) -> Unit,
    clearMetadataAuthor: (BookInfoEvent.OnMetadataClearAuthor) -> Unit,
    changeMetadataSearchSource: (BookInfoEvent.OnMetadataSearchSourceFilterChange) -> Unit,
    submitMetadataSearch: (BookInfoEvent.OnMetadataSearchSubmit) -> Unit,
    changeMetadataApplyOptions: (BookInfoEvent.OnMetadataApplyOptionsChange) -> Unit,
    applyMetadataCandidate: (BookInfoEvent.OnApplyMetadataCandidate) -> Unit,
    showTitleDialog: (BookInfoEvent.OnShowTitleDialog) -> Unit,
    actionTitleDialog: (BookInfoEvent.OnActionTitleDialog) -> Unit,
    showAuthorDialog: (BookInfoEvent.OnShowAuthorDialog) -> Unit,
    actionAuthorDialog: (BookInfoEvent.OnActionAuthorDialog) -> Unit,
    showDescriptionDialog: (BookInfoEvent.OnShowDescriptionDialog) -> Unit,
    actionDescriptionDialog: (BookInfoEvent.OnActionDescriptionDialog) -> Unit,
    showSeriesDialog: (BookInfoEvent.OnShowSeriesDialog) -> Unit,
    actionSeriesDialog: (BookInfoEvent.OnActionSeriesDialog) -> Unit,
    showPathDialog: (BookInfoEvent.OnShowPathDialog) -> Unit,
    actionPathDialog: (BookInfoEvent.OnActionPathDialog) -> Unit,
    showMoveDialog: (BookInfoEvent.OnShowMoveDialog) -> Unit,
    showCategoriesDialog: (BookInfoEvent.OnShowCategoriesDialog) -> Unit,
    showDeleteDialog: (BookInfoEvent.OnShowDeleteDialog) -> Unit,
    actionDeleteDialog: (BookInfoEvent.OnActionDeleteDialog) -> Unit,
    actionSetCategoriesDialog: (BookInfoEvent.OnActionSetCategoriesDialog) -> Unit,
    changeCover: (BookInfoEvent.OnChangeCover) -> Unit,
    resetCover: (BookInfoEvent.OnResetCover) -> Unit,
    deleteCover: (BookInfoEvent.OnDeleteCover) -> Unit,
    checkCoverReset: (BookInfoEvent.OnCheckCoverReset) -> Unit,
    dismissDialog: (BookInfoEvent.OnDismissDialog) -> Unit,
    dismissBottomSheet: (BookInfoEvent.OnDismissBottomSheet) -> Unit,
    navigateToReader: () -> Unit,
    navigateToLibrary: () -> Unit,
    navigateBack: () -> Unit
) {
    BookInfoDialog(
        dialog = dialog,
        book = book,
        actionTitleDialog = actionTitleDialog,
        actionAuthorDialog = actionAuthorDialog,
        actionDescriptionDialog = actionDescriptionDialog,
        actionSeriesDialog = actionSeriesDialog,
        actionPathDialog = actionPathDialog,
        actionDeleteDialog = actionDeleteDialog,
        actionSetCategoriesDialog = actionSetCategoriesDialog,
        dismissDialog = dismissDialog,
        categories = categories,
        navigateToLibrary = navigateToLibrary,
        navigateBack = navigateBack
    )

    BookInfoBottomSheet(
        bottomSheet = bottomSheet,
        book = book,
        showSeriesDialog = showSeriesDialog,
        showPathDialog = showPathDialog,
        canResetCover = canResetCover,
        metadataSearch = metadataSearch,
        showMetadataSearchBottomSheet = showMetadataSearchBottomSheet,
        changeMetadataSearchQuery = changeMetadataSearchQuery,
        changeMetadataAuthorQuery = changeMetadataAuthorQuery,
        clearMetadataAuthor = clearMetadataAuthor,
        changeMetadataSearchSource = changeMetadataSearchSource,
        submitMetadataSearch = submitMetadataSearch,
        changeMetadataApplyOptions = changeMetadataApplyOptions,
        applyMetadataCandidate = applyMetadataCandidate,
        changeCover = changeCover,
        resetCover = resetCover,
        deleteCover = deleteCover,
        checkCoverReset = checkCoverReset,
        dismissBottomSheet = dismissBottomSheet
    )

    BookInfoScaffold(
        book = book,
        listState = listState,
        showTitleDialog = showTitleDialog,
        showAuthorDialog = showAuthorDialog,
        showDescriptionDialog = showDescriptionDialog,
        showSeriesDialog = showSeriesDialog,
        showChangeCoverBottomSheet = showChangeCoverBottomSheet,
        showDetailsBottomSheet = showDetailsBottomSheet,
        showMetadataSearchBottomSheet = showMetadataSearchBottomSheet,
        showMoveDialog = showMoveDialog,
        showCategoriesDialog = showCategoriesDialog,
        showDeleteDialog = showDeleteDialog,
        navigateToReader = navigateToReader,
        navigateBack = navigateBack
    )

    BookInfoBackHandler(
        navigateBack = navigateBack
    )
}
