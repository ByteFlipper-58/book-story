/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.book_info

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.metadata.BookMetadataApplyOptions
import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.byteflipper.everbook.domain.util.BottomSheet
import com.byteflipper.everbook.domain.util.Dialog
import com.byteflipper.everbook.presentation.core.constants.provideEmptyBook

@Immutable
data class BookMetadataSearchUiState(
    val query: String = "",
    val authorQuery: String = "",
    val isbnHint: String? = null,
    val sourceFilter: BookMetadataSource? = null,
    val applyOptions: BookMetadataApplyOptions = BookMetadataApplyOptions(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val results: List<BookMetadataCandidate> = emptyList(),
    val queriedSources: Set<BookMetadataSource> = emptySet(),
    val failedSources: Set<BookMetadataSource> = emptySet(),
    val allSourcesFailed: Boolean = false,
    val applyingCandidateId: String? = null
) {
    val visibleResults: List<BookMetadataCandidate>
        get() = sourceFilter?.let { filter -> results.filter { it.source == filter } } ?: results

    val hasValidQuery: Boolean
        get() = query.isNotBlank() || authorQuery.isNotBlank() || !isbnHint.isNullOrBlank()
}

@Immutable
data class BookInfoState(
    val book: Book = provideEmptyBook(),

    val canResetCover: Boolean = false,

    val dialog: Dialog? = null,
    val bottomSheet: BottomSheet? = null,

    val metadataSearch: BookMetadataSearchUiState = BookMetadataSearchUiState()
)
