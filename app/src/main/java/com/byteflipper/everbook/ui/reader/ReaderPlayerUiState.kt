package com.byteflipper.everbook.ui.reader

import com.byteflipper.everbook.presentation.reader.TtsPlayerUiState
import com.byteflipper.everbook.ui.main.MainState

internal fun ReaderState.toPlayerUiState(settings: MainState) = TtsPlayerUiState(
    status = ttsStatus,
    sourceText = ttsSourceText,
    timingQuality = ttsTimingQuality,
    ttsEnabled = settings.ttsEnabled,
    ttsRate = ttsRate ?: settings.ttsRate,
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
    ttsSleepTimerRemainingSeconds = ttsSleepTimerRemainingSeconds
)
