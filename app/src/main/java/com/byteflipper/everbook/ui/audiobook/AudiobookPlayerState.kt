/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.audiobook

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark
import com.byteflipper.everbook.domain.audiobook.AudiobookChapter
import com.byteflipper.everbook.domain.audiobook.AudiobookPlaybackStatus
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.presentation.core.constants.provideEmptyBook

@Immutable
data class AudiobookPlayerState(
    val book: Book = provideEmptyBook(),
    val isLoadingBook: Boolean = true,
    val status: AudiobookPlaybackStatus = AudiobookPlaybackStatus.Idle,
    val chapters: List<AudiobookChapter> = emptyList(),
    val bookmarks: List<AudiobookBookmark> = emptyList(),
    val currentChapterIndex: Int = 0,
    val currentChapterTitle: String = "",
    val bookPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val chapterStartMs: Long = 0L,
    val chapterDurationMs: Long = 0L,
    val speed: Float = 1.0f,
    val pitchSemitones: Int = 0,
    val linkPitchToSpeed: Boolean = false,
    val showSpeedPitchSheet: Boolean = false,
    val skipSilence: Boolean = false,
    val boostDb: Int = 0,
    val showAudioFxSheet: Boolean = false,
    val sleepTimerMode: TtsSleepTimerMode = TtsSleepTimerMode.OFF,
    val sleepTimerMinutes: Int = 30,
    val sleepTimerRemainingSeconds: Int = 0,
    val sleepTimerFinishChapter: Boolean = false,
    val sleepTimerFadeOut: Boolean = true,
    val sleepTimerShakeToExtend: Boolean = true,
    val showSleepTimerSheet: Boolean = false,
    val errorMessage: String? = null,
    val showBookmarkDialog: Boolean = false,
    val editingBookmark: AudiobookBookmark? = null
) {
    val isPlaying: Boolean
        get() = status == AudiobookPlaybackStatus.Playing || status == AudiobookPlaybackStatus.Loading

    val isLoading: Boolean
        get() = status == AudiobookPlaybackStatus.Loading

    val hasAudioFxActive: Boolean
        get() = skipSilence || boostDb > 0
}
