/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.book_info

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.library.category.Category
import com.byteflipper.everbook.domain.metadata.BookMetadataApplyOptions
import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.byteflipper.everbook.domain.ui.UIText

@Immutable
sealed class BookInfoEvent {

    data object OnShowDetailsBottomSheet : BookInfoEvent()

    data object OnShowChangeCoverBottomSheet : BookInfoEvent()

    data class OnChangeCover(
        val uri: Uri,
        val context: Context
    ) : BookInfoEvent()

    data class OnResetCover(
        val context: Context
    ) : BookInfoEvent()

    data class OnDeleteCover(
        val context: Context
    ) : BookInfoEvent()

    data object OnCheckCoverReset : BookInfoEvent()

    data object OnDismissBottomSheet : BookInfoEvent()

    data object OnShowTitleDialog : BookInfoEvent()

    data class OnActionTitleDialog(
        val title: String,
        val context: Context
    ) : BookInfoEvent()

    data object OnShowAuthorDialog : BookInfoEvent()

    data class OnActionAuthorDialog(
        val author: UIText,
        val context: Context
    ) : BookInfoEvent()

    data object OnShowDescriptionDialog : BookInfoEvent()

    data class OnActionDescriptionDialog(
        val description: String?,
        val context: Context
    ) : BookInfoEvent()

    data object OnShowPathDialog : BookInfoEvent()

    data class OnActionPathDialog(
        val path: String,
        val context: Context
    ) : BookInfoEvent()

    data object OnShowDeleteDialog : BookInfoEvent()

    data class OnActionDeleteDialog(
        val context: Context,
        val navigateBack: () -> Unit
    ) : BookInfoEvent()

    data object OnShowMoveDialog : BookInfoEvent()

    data class OnActionMoveDialog(
        val categoryId: Int,
        val context: Context,
        val navigateToLibrary: () -> Unit
    ) : BookInfoEvent()

    data object OnDismissDialog : BookInfoEvent()

    data object OnShowCategoriesDialog : BookInfoEvent()

    data class OnActionSetCategoriesDialog(
        val categoryIds: List<Int>
    ) : BookInfoEvent()

    data object OnShowSeriesDialog : BookInfoEvent()

    data class OnActionSeriesDialog(
        val series: String?,
        val seriesNumber: String?,
        val context: Context
    ) : BookInfoEvent()

    sealed class MetadataSearch : BookInfoEvent()

    data object OnShowMetadataSearchBottomSheet : MetadataSearch()

    data class OnMetadataSearchQueryChange(
        val query: String
    ) : MetadataSearch()

    data class OnMetadataAuthorQueryChange(
        val author: String
    ) : MetadataSearch()

    data object OnMetadataClearAuthor : MetadataSearch()

    data class OnMetadataSearchSourceFilterChange(
        val source: BookMetadataSource?
    ) : MetadataSearch()

    data object OnMetadataSearchSubmit : MetadataSearch()

    data class OnMetadataApplyOptionsChange(
        val options: BookMetadataApplyOptions
    ) : MetadataSearch()

    data class OnApplyMetadataCandidate(
        val candidate: BookMetadataCandidate,
        val context: Context
    ) : BookInfoEvent()
}
