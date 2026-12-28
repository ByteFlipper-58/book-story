/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.audiobook

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark

@Immutable
sealed class AudiobookPlayerEvent {
    data object OnTogglePlayPause : AudiobookPlayerEvent()
    data class OnSeekBy(val deltaMs: Long) : AudiobookPlayerEvent()
    data class OnSeekToBookPositionMs(val positionMs: Long) : AudiobookPlayerEvent()
    data class OnSelectChapter(val chapterIndex: Int) : AudiobookPlayerEvent()
    data class OnSkipChapter(val delta: Int) : AudiobookPlayerEvent()
    data object OnOpenSpeedPitchSheet : AudiobookPlayerEvent()
    data object OnDismissSpeedPitchSheet : AudiobookPlayerEvent()
    data class OnChangeSpeed(val speed: Float) : AudiobookPlayerEvent()
    data class OnChangePitchSemitones(val semitones: Int) : AudiobookPlayerEvent()
    data class OnToggleLinkPitchToSpeed(val linked: Boolean) : AudiobookPlayerEvent()
    data object OnResetSpeedAndPitch : AudiobookPlayerEvent()
    data object OnOpenAudioFxSheet : AudiobookPlayerEvent()
    data object OnDismissAudioFxSheet : AudiobookPlayerEvent()
    data class OnToggleSkipSilence(val enabled: Boolean) : AudiobookPlayerEvent()
    data class OnChangeBoostDb(val boostDb: Int) : AudiobookPlayerEvent()
    data object OnResetAudioFx : AudiobookPlayerEvent()
    data object OnOpenSleepTimerSheet : AudiobookPlayerEvent()
    data object OnDismissSleepTimerSheet : AudiobookPlayerEvent()
    data class OnStartSleepTimer(
        val minutes: Int,
        val finishCurrentChapter: Boolean,
        val fadeOut: Boolean,
        val shakeToExtend: Boolean
    ) : AudiobookPlayerEvent()
    data object OnCancelSleepTimer : AudiobookPlayerEvent()
    data object OnQuickAddBookmark : AudiobookPlayerEvent()
    data object OnOpenAddBookmarkDialog : AudiobookPlayerEvent()
    data class OnEditBookmark(val bookmark: AudiobookBookmark) : AudiobookPlayerEvent()
    data object OnDismissBookmarkDialog : AudiobookPlayerEvent()
    data class OnSaveBookmarkNote(val note: String) : AudiobookPlayerEvent()
    data class OnDeleteBookmark(val bookmarkId: Int) : AudiobookPlayerEvent()
    data class OnJumpToBookmark(val bookmark: AudiobookBookmark) : AudiobookPlayerEvent()
}
