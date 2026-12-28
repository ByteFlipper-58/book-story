/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.repository

import android.graphics.Bitmap
import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchQuery
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchResult
import kotlinx.coroutines.flow.Flow

interface BookMetadataRepository {
    fun searchProgressive(request: BookMetadataSearchQuery): Flow<BookMetadataSearchResult>
    suspend fun enrich(candidate: BookMetadataCandidate): BookMetadataCandidate
    suspend fun downloadBestCover(candidate: BookMetadataCandidate): Bitmap?
}
