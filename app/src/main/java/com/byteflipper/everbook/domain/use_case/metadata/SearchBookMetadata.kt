/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.use_case.metadata

import com.byteflipper.everbook.domain.metadata.BookMetadataSearchQuery
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchResult
import com.byteflipper.everbook.domain.repository.BookMetadataRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SearchBookMetadata @Inject constructor(
    private val repository: BookMetadataRepository
) {
    fun stream(request: BookMetadataSearchQuery): Flow<BookMetadataSearchResult> {
        return repository.searchProgressive(request)
    }
}
