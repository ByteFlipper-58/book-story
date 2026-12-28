package com.byteflipper.everbook.ui.reader

import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.presentation.reader.TtsPlayerUiState
import com.byteflipper.everbook.ui.main.MainState

internal fun ReaderState.toPlayerUiState(settings: MainState): TtsPlayerUiState {
    val isFishAudio = (ttsProviderId?.name ?: settings.ttsProvider)
        .equals(TtsProviderId.FISH_AUDIO.name, ignoreCase = true)
    val fallbackChapterIndex = chapters.indexOfFirst { it.id == currentChapter?.id }.coerceAtLeast(0)
    return TtsPlayerUiState(
        status = ttsStatus,
        sourceText = ttsSourceText,
        timingQuality = ttsTimingQuality,
        ttsEnabled = settings.ttsEnabled,
        ttsRate = ttsRate ?: settings.ttsRate,
        ttsPitchSemitones = AudiobookTimeline.pitchFactorToSemitones(ttsPitch ?: settings.ttsPitch),
        ttsLinkPitchToSpeed = ttsLinkPitchToSpeed,
        ttsSeekBackSeconds = ttsSeekBackSeconds,
        ttsSeekForwardSeconds = ttsSeekForwardSeconds,
        ttsMaxRate = if (isFishAudio) 2.0f else 2.5f,
        ttsChapterTitle = ttsChapterTitle.ifBlank { currentChapter?.title.orEmpty() },
        ttsChapterIndex = if (ttsChapterCount > 0) ttsChapterIndex else fallbackChapterIndex,
        ttsChapterCount = if (ttsChapterCount > 0) ttsChapterCount else chapters.size,
        ttsErrorMessage = ttsErrorMessage,
        ttsSpokenIndex = ttsReaderTextIndex,
        ttsCharStart = ttsCharStart,
        ttsCharEnd = ttsCharEnd,
        ttsCurrentPositionMs = ttsCurrentPositionMs,
        ttsTotalDurationMs = ttsTotalDurationMs,
        ttsChapterStartPositionMs = ttsChapterStartPositionMs,
        ttsChapterDurationMs = ttsChapterDurationMs,
        pendingTtsScrollIndex = pendingTtsScrollIndex,
        ttsAutoScroll = settings.ttsAutoScroll,
        highlightEnabled = settings.ttsHighlight && ttsSourceMatchesDisplay,
        ttsVoiceName = ttsVoiceName,
        ttsSleepTimerMode = ttsSleepTimerMode,
        ttsSleepTimerMinutes = ttsSleepTimerMinutes,
        ttsSleepTimerRemainingSeconds = ttsSleepTimerRemainingSeconds,
        ttsSleepTimerFinishChapter = ttsSleepTimerFinishChapter,
        ttsSleepTimerFadeOut = ttsSleepTimerFadeOut,
        ttsSleepTimerShakeToExtend = ttsSleepTimerShakeToExtend
    )
}
