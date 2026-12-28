/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.repository

import com.byteflipper.everbook.data.local.dto.AudiobookBookmarkEntity
import com.byteflipper.everbook.data.local.dto.AudiobookChapterEntity
import com.byteflipper.everbook.data.local.dto.AudiobookTrackEntity
import com.byteflipper.everbook.data.local.room.AudiobookDao
import com.byteflipper.everbook.data.local.room.BookDao
import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark
import com.byteflipper.everbook.domain.audiobook.AudiobookChapter
import com.byteflipper.everbook.domain.audiobook.AudiobookTrack
import com.byteflipper.everbook.domain.library.category.CategoryDefaults
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudiobookRepositoryImpl @Inject constructor(
    private val audiobookDao: AudiobookDao,
    private val bookDao: BookDao
) : AudiobookRepository {

    override suspend fun getTracks(bookId: Int): List<AudiobookTrack> =
        withContext(Dispatchers.IO) {
            audiobookDao.getTracks(bookId).map { it.toDomain() }
        }

    override suspend fun getChapters(bookId: Int): List<AudiobookChapter> =
        withContext(Dispatchers.IO) {
            audiobookDao.getChapters(bookId).map { it.toDomain() }
        }

    override suspend fun resolveDuration(bookId: Int, trackIndex: Int, durationMs: Long) =
        audiobookDao.resolveDuration(bookId, trackIndex, durationMs)

    override suspend fun saveTracksAndChapters(
        bookId: Int,
        tracks: List<AudiobookTrack>,
        chapters: List<AudiobookChapter>
    ) = withContext(Dispatchers.IO) {
        audiobookDao.replaceTracksAndChapters(
            bookId,
            tracks.mapIndexed { idx, track ->
                AudiobookTrackEntity(
                    bookId = bookId,
                    trackIndex = idx,
                    title = track.title,
                    uri = track.uri,
                    filePath = track.filePath,
                    durationMs = track.durationMs,
                    startOffsetMs = track.startOffsetMs
                )
            },
            chapters.mapIndexed { idx, chapter ->
                AudiobookChapterEntity(
                    bookId = bookId,
                    chapterIndex = idx,
                    trackIndex = chapter.trackIndex,
                    title = chapter.title,
                    startMs = chapter.startMs,
                    endMs = chapter.endMs,
                    bookStartMs = chapter.bookStartMs,
                    bookEndMs = chapter.bookEndMs
                )
            }
        )
    }

    override suspend fun updatePlaybackPosition(
        bookId: Int,
        trackIndex: Int,
        positionMs: Long,
        progress: Float
    ) = withContext(Dispatchers.IO) {
        val clampedProgress = progress.coerceIn(0f, 1f)
        bookDao.updateAudioPlaybackPosition(
            bookId = bookId,
            trackIndex = trackIndex.coerceAtLeast(0),
            positionMs = positionMs.coerceAtLeast(0L),
            progress = clampedProgress
        )
        // Mirror TTS auto-category promotion: PLANNING -> READING, >= 98% -> ALREADY_READ.
        if (clampedProgress >= 0.98f) {
            bookDao.updateCategoryIfUnchanged(
                bookId = bookId,
                expected = CategoryDefaults.READING,
                next = CategoryDefaults.ALREADY_READ
            )
        } else if (clampedProgress > 0.005f) {
            bookDao.updateCategoryIfUnchanged(
                bookId = bookId,
                expected = CategoryDefaults.PLANNING,
                next = CategoryDefaults.READING
            )
        }
    }

    override suspend fun updateAudioSettings(
        bookId: Int,
        speed: Float,
        skipSilence: Boolean,
        boostDb: Int
    ) = withContext(Dispatchers.IO) {
        bookDao.updateAudioSettings(
            bookId = bookId,
            speed = speed.coerceIn(0.25f, 3.0f),
            skipSilence = skipSilence,
            boostDb = boostDb.coerceIn(0, 15)
        )
    }

    override fun observeBookmarks(bookId: Int): Flow<List<AudiobookBookmark>> =
        audiobookDao.observeBookmarks(bookId).map { list -> list.map { it.toDomain() } }

    override suspend fun upsertBookmark(bookmark: AudiobookBookmark): Long =
        withContext(Dispatchers.IO) {
            audiobookDao.upsertBookmark(
                AudiobookBookmarkEntity(
                    id = bookmark.id,
                    bookId = bookmark.bookId,
                    trackIndex = bookmark.trackIndex,
                    positionMs = bookmark.positionMs,
                    bookPositionMs = bookmark.bookPositionMs,
                    chapterTitle = bookmark.chapterTitle,
                    note = bookmark.note,
                    createdAt = bookmark.createdAt
                )
            )
        }

    override suspend fun deleteBookmark(id: Int) = withContext(Dispatchers.IO) {
        audiobookDao.deleteBookmark(id)
    }

    override suspend fun deleteAllForBook(bookId: Int) = withContext(Dispatchers.IO) {
        audiobookDao.deleteAllForBook(bookId)
    }

    private fun AudiobookTrackEntity.toDomain() = AudiobookTrack(
        id = id,
        bookId = bookId,
        trackIndex = trackIndex,
        title = title,
        uri = uri,
        filePath = filePath,
        durationMs = durationMs,
        startOffsetMs = startOffsetMs
    )

    private fun AudiobookChapterEntity.toDomain() = AudiobookChapter(
        id = id,
        bookId = bookId,
        chapterIndex = chapterIndex,
        trackIndex = trackIndex,
        title = title,
        startMs = startMs,
        endMs = endMs,
        bookStartMs = bookStartMs,
        bookEndMs = bookEndMs
    )

    private fun AudiobookBookmarkEntity.toDomain() = AudiobookBookmark(
        id = id,
        bookId = bookId,
        trackIndex = trackIndex,
        positionMs = positionMs,
        bookPositionMs = bookPositionMs,
        chapterTitle = chapterTitle,
        note = note,
        createdAt = createdAt
    )
}
