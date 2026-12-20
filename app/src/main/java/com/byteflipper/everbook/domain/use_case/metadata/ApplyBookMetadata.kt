/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.use_case.metadata

import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.metadata.BookMetadataApplyOptions
import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.repository.BookMetadataRepository
import com.byteflipper.everbook.domain.repository.BookRepository
import javax.inject.Inject

enum class AppliedMetadataField {
    COVER,
    TITLE,
    AUTHOR,
    DESCRIPTION,
    SERIES
}

data class ApplyBookMetadataResult(
    val updatedBook: Book,
    val appliedFields: Set<AppliedMetadataField>,
    val coverDownloadFailed: Boolean
)

class ApplyBookMetadata @Inject constructor(
    private val metadataRepository: BookMetadataRepository,
    private val bookRepository: BookRepository
) {
    suspend fun execute(
        currentBook: Book,
        candidate: BookMetadataCandidate,
        options: BookMetadataApplyOptions = BookMetadataApplyOptions()
    ): ApplyBookMetadataResult {
        val shouldEnrich = options.applyDescription || options.applySeries || options.applyCover
        val enriched = if (shouldEnrich) {
            metadataRepository.enrich(candidate)
        } else {
            candidate
        }
        val title = enriched.title.trim().takeIf { options.applyTitle && it.isNotEmpty() }
        val author = enriched.author?.trim()?.takeIf { options.applyAuthor && it.isNotEmpty() }
        val description = enriched.description?.trim()?.takeIf { options.applyDescription && it.isNotEmpty() }
        val series = enriched.series?.trim()?.takeIf { options.applySeries && it.isNotEmpty() }
        val number = enriched.seriesNumber?.trim()?.takeIf { series != null && it.isNotEmpty() }
        val appliedFields = linkedSetOf<AppliedMetadataField>()
        if (title != null) appliedFields += AppliedMetadataField.TITLE
        if (author != null) appliedFields += AppliedMetadataField.AUTHOR
        if (description != null) appliedFields += AppliedMetadataField.DESCRIPTION
        if (series != null) appliedFields += AppliedMetadataField.SERIES

        val attemptedCover = options.applyCover && enriched.hasCover
        val coverBitmap = if (attemptedCover) metadataRepository.downloadBestCover(enriched) else null
        try {
            if (coverBitmap != null) appliedFields += AppliedMetadataField.COVER
            if (appliedFields.isNotEmpty()) {
                bookRepository.updateMetadata(currentBook.id, title, author, description, series, number, coverBitmap)
            }
        } finally {
            coverBitmap?.recycle()
        }

        return ApplyBookMetadataResult(
            updatedBook = bookRepository.getBooksById(listOf(currentBook.id)).single(),
            appliedFields = appliedFields,
            coverDownloadFailed = attemptedCover && coverBitmap == null
        )
    }
}
