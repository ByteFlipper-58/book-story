/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.local.dto

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class BookEntity(
    @PrimaryKey(true) val id: Int = 0,
    val title: String,
    val author: String?,
    val description: String?,
    val filePath: String,
    val scrollIndex: Int,
    val scrollOffset: Int,
    val progress: Float,
    val image: String? = null,
    val categoryId: Int,
    val pdfReadingMode: String = "PARSED_TEXT",
    val pdfTextModeAvailable: Boolean = true,
    val pdfPageIndex: Int = 0,
    val pdfPageOffset: Int = 0,
    val mediaType: String = "EBOOK",
    val audioTrackIndex: Int = 0,
    val audioPositionMs: Long = 0L,
    val audioDurationMs: Long = 0L,
    val audioPlaybackSpeed: Float = 1.0f,
    val audioSkipSilence: Boolean = false,
    val audioBoostDb: Int = 0,
    val series: String? = null,
    val seriesNumber: String? = null
)
