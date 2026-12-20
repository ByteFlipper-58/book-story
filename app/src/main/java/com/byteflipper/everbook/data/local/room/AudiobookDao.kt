/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.byteflipper.everbook.data.local.dto.AudiobookBookmarkEntity
import com.byteflipper.everbook.data.local.dto.AudiobookChapterEntity
import com.byteflipper.everbook.data.local.dto.AudiobookTrackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudiobookDao {

    @Query("UPDATE bookentity SET filePath = :path, audioDurationMs = :duration WHERE id = :id")
    suspend fun updateSource(id: Int, path: String, duration: Long)

    @Query("SELECT * FROM audiobooktrackentity")
    suspend fun importedTracks(): List<AudiobookTrackEntity>

    /* ------ Tracks ------------------------ */
    @Query("SELECT * FROM audiobooktrackentity WHERE bookId = :bookId ORDER BY trackIndex ASC")
    suspend fun getTracks(bookId: Int): List<AudiobookTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<AudiobookTrackEntity>)

    @Query("DELETE FROM audiobooktrackentity WHERE bookId = :bookId")
    suspend fun deleteTracksForBook(bookId: Int)

    /* ------ Chapters ------------------------ */
    @Query("SELECT * FROM audiobookchapterentity WHERE bookId = :bookId ORDER BY chapterIndex ASC")
    suspend fun getChapters(bookId: Int): List<AudiobookChapterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<AudiobookChapterEntity>)

    @Query("DELETE FROM audiobookchapterentity WHERE bookId = :bookId")
    suspend fun deleteChaptersForBook(bookId: Int)

    @Transaction
    suspend fun replaceTracksAndChapters(
        bookId: Int,
        tracks: List<AudiobookTrackEntity>,
        chapters: List<AudiobookChapterEntity>
    ) {
        deleteChaptersForBook(bookId)
        deleteTracksForBook(bookId)
        insertTracks(tracks)
        insertChapters(chapters)
    }

    @Query("UPDATE audiobooktrackentity SET durationMs = :duration WHERE bookId = :bookId AND trackIndex = :idx AND durationMs = 0")
    suspend fun fillDuration(bookId: Int, idx: Int, duration: Long): Int

    @Query("UPDATE audiobooktrackentity SET startOffsetMs = startOffsetMs + :delta WHERE bookId = :bookId AND trackIndex > :idx")
    suspend fun shiftTracks(bookId: Int, idx: Int, delta: Long)

    @Query("""
        UPDATE audiobookchapterentity SET endMs = :duration, bookEndMs = bookStartMs - startMs + :duration
        WHERE bookId = :bookId AND trackIndex = :idx AND endMs <= startMs
    """)
    suspend fun fillChapterEnd(bookId: Int, idx: Int, duration: Long)

    @Query("""
        UPDATE audiobookchapterentity SET bookStartMs = bookStartMs + :delta, bookEndMs = bookEndMs + :delta
        WHERE bookId = :bookId AND trackIndex > :idx
    """)
    suspend fun shiftChapters(bookId: Int, idx: Int, delta: Long)

    @Query("UPDATE audiobookbookmarkentity SET bookPositionMs = bookPositionMs + :delta WHERE bookId = :bookId AND trackIndex > :idx")
    suspend fun shiftBookmarks(bookId: Int, idx: Int, delta: Long)

    @Query("UPDATE bookentity SET audioDurationMs = audioDurationMs + :delta WHERE id = :bookId")
    suspend fun extendBook(bookId: Int, delta: Long)

    @Transaction
    suspend fun resolveDuration(bookId: Int, idx: Int, duration: Long) {
        if (duration <= 0 || fillDuration(bookId, idx, duration) == 0) return
        shiftTracks(bookId, idx, duration)
        fillChapterEnd(bookId, idx, duration)
        shiftChapters(bookId, idx, duration)
        shiftBookmarks(bookId, idx, duration)
        extendBook(bookId, duration)
    }

    /* ------ Bookmarks ------------------------ */
    @Query("SELECT * FROM audiobookbookmarkentity WHERE bookId = :bookId ORDER BY bookPositionMs ASC, createdAt ASC")
    fun observeBookmarks(bookId: Int): Flow<List<AudiobookBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: AudiobookBookmarkEntity): Long

    @Query("DELETE FROM audiobookbookmarkentity WHERE id = :id")
    suspend fun deleteBookmark(id: Int)

    @Query("DELETE FROM audiobookbookmarkentity WHERE bookId = :bookId")
    suspend fun deleteBookmarksForBook(bookId: Int)

    @Transaction
    suspend fun deleteAllForBook(bookId: Int) {
        deleteTracksForBook(bookId)
        deleteChaptersForBook(bookId)
        deleteBookmarksForBook(bookId)
    }
}
