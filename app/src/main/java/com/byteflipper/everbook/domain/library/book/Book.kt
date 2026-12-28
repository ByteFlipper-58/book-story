/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.library.book

import android.net.Uri
import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize
import com.byteflipper.everbook.domain.library.category.Category
import com.byteflipper.everbook.domain.reader.PdfReadingMode
import com.byteflipper.everbook.domain.ui.UIText

@Parcelize
@Immutable
data class Book(
    val id: Int = 0,

    val title: String,
    val author: UIText,
    val description: String?,
    val series: String? = null,
    val seriesNumber: String? = null,

    val filePath: String,
    val coverImage: Uri?,

    val scrollIndex: Int,
    val scrollOffset: Int,
    val progress: Float,

    val lastOpened: Long?,
    val categoryId: Int = 0,
    @Deprecated("Use categoryId")
    val category: Category? = null,

    val pdfReadingMode: PdfReadingMode = PdfReadingMode.PARSED_TEXT,
    val pdfTextModeAvailable: Boolean = true,
    val pdfPageIndex: Int = 0,
    val pdfPageOffset: Int = 0,

    val mediaType: BookMediaType = BookMediaType.EBOOK,
    val audioTrackIndex: Int = 0,
    val audioPositionMs: Long = 0L,
    val audioDurationMs: Long = 0L,
    val audioPlaybackSpeed: Float = 1.0f,
    val audioSkipSilence: Boolean = false,
    val audioBoostDb: Int = 0,

    /**
     * Список всех категорий, к которым принадлежит книга (включая 0 – «Все»).
     * Поле появилось при переходе на модель many-to-many. Для обратной совместимости
     * отдельное поле [categoryId] всё ещё хранит «основную» категорию.
     */
    val categoryIds: List<Int> = emptyList()
) : Parcelable {
    val isAudiobook: Boolean
        get() = mediaType == BookMediaType.AUDIOBOOK

    val formattedSeries: String?
        get() {
            val cleanName = series?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val cleanNumber = seriesNumber?.trim()?.takeIf { it.isNotBlank() }
            return if (cleanNumber != null) "$cleanName #$cleanNumber" else cleanName
        }
}
