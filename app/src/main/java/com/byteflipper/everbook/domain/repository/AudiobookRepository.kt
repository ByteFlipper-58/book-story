/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.repository

import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark
import com.byteflipper.everbook.domain.audiobook.AudiobookChapter
import com.byteflipper.everbook.domain.audiobook.AudiobookTrack
import kotlinx.coroutines.flow.Flow

interface AudiobookRepository {

    suspend fun getTracks(bookId: Int): List<AudiobookTrack>

    suspend fun getChapters(bookId: Int): List<AudiobookChapter>

    suspend fun resolveDuration(bookId: Int, trackIndex: Int, durationMs: Long)

    suspend fun saveTracksAndChapters(
        bookId: Int,
        tracks: List<AudiobookTrack>,
        chapters: List<AudiobookChapter>
    )

    suspend fun updatePlaybackPosition(
        bookId: Int,
        trackIndex: Int,
        positionMs: Long,
        progress: Float
    )

    suspend fun updateAudioSettings(
        bookId: Int,
        speed: Float,
        skipSilence: Boolean,
        boostDb: Int
    )

    fun observeBookmarks(bookId: Int): Flow<List<AudiobookBookmark>>

    suspend fun upsertBookmark(bookmark: AudiobookBookmark): Long

    suspend fun deleteBookmark(id: Int)

    suspend fun deleteAllForBook(bookId: Int)
}
