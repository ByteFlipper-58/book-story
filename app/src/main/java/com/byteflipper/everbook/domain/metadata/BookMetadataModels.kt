/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.metadata

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.BuildConfig

enum class BookMetadataSource {
    GOOGLE_BOOKS,
    OPEN_LIBRARY,
    ITUNES,
    AUDIBLE,
    FANTLAB,
    INTERNET_ARCHIVE;

    companion object {
        // TODO: Configure a project API key for Google Books before enabling it in release builds.
        val enabled: List<BookMetadataSource> = entries.filter { it != GOOGLE_BOOKS || BuildConfig.DEBUG }
    }
}

@Immutable
data class BookMetadataCandidate(
    val id: String,
    val source: BookMetadataSource,
    val title: String,
    val author: String? = null,
    val description: String? = null,
    val series: String? = null,
    val seriesNumber: String? = null,
    val publishedYear: String? = null,
    val language: String? = null,
    val isbn: String? = null,
    val coverPreviewUrl: String? = null,
    val coverHdUrls: List<String> = emptyList(),
    val openLibraryWorkKey: String? = null,
    val fantLabWorkId: Long? = null,
    val isAudiobookResult: Boolean = false,
    val editionCount: Int = 0,
    val matchConfidence: Float = 0f
) {
    val formattedSeries: String?
        get() {
            val cleanName = series?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val cleanNumber = seriesNumber?.trim()?.takeIf { it.isNotBlank() }
            return if (cleanNumber != null) "$cleanName #$cleanNumber" else cleanName
        }

    val hasCover: Boolean
        get() = coverHdUrls.isNotEmpty() || !coverPreviewUrl.isNullOrBlank()
}

@Immutable
data class BookMetadataApplyOptions(
    val applyCover: Boolean = true,
    val applyTitle: Boolean = true,
    val applyAuthor: Boolean = true,
    val applyDescription: Boolean = true,
    val applySeries: Boolean = true
) {
    val hasAnySelected: Boolean
        get() = applyCover || applyTitle || applyAuthor || applyDescription || applySeries
}

@Immutable
data class BookMetadataSearchQuery(
    val query: String,
    val authorHint: String? = null,
    val isbnHint: String? = null,
    val preferAudiobooks: Boolean = false,
    val sourceFilter: BookMetadataSource? = null
) {
    /** Combined query string useful for single-parameter endpoints like iTunes. */
    val combinedQuery: String
        get() {
            val cleanTitle = query.trim()
            val cleanAuthor = authorHint?.trim()?.takeIf { it.isNotBlank() }
            return when {
                cleanTitle.isBlank() -> cleanAuthor.orEmpty()
                cleanAuthor == null -> cleanTitle
                cleanTitle.contains(cleanAuthor, ignoreCase = true) -> cleanTitle
                else -> "$cleanTitle $cleanAuthor"
            }
        }
}

@Immutable
data class BookMetadataSearchResult(
    val candidates: List<BookMetadataCandidate>,
    val completedSources: Set<BookMetadataSource> = emptySet(),
    val failedSources: Set<BookMetadataSource> = emptySet(),
    val allSourcesFailed: Boolean = false,
    val isComplete: Boolean = true
)
