package com.byteflipper.everbook.presentation.reader

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode

/** One immutable projection for reader highlights, mini player and fullscreen player. */
@Immutable
data class TtsPlayerUiState(
    val status: TtsPlaybackStatus = TtsPlaybackStatus.Idle,
    val sourceText: List<com.byteflipper.everbook.domain.reader.ReaderText> = emptyList(),
    val timingQuality: com.byteflipper.everbook.domain.tts.TtsTimingQuality =
        com.byteflipper.everbook.domain.tts.TtsTimingQuality.UNAVAILABLE,
    val ttsEnabled: Boolean = true,
    val ttsRate: Float = 1f,
    val ttsPitchSemitones: Int = 0,
    val ttsLinkPitchToSpeed: Boolean = false,
    val ttsSeekBackSeconds: Int = 10,
    val ttsSeekForwardSeconds: Int = 30,
    val ttsMaxRate: Float = 2.5f,
    val ttsChapterTitle: String = "",
    val ttsChapterIndex: Int = 0,
    val ttsChapterCount: Int = 0,
    val ttsErrorMessage: String? = null,
    val ttsSpokenIndex: Int? = null,
    val ttsCharStart: Int? = null,
    val ttsCharEnd: Int? = null,
    val ttsCurrentPositionMs: Long = 0L,
    val ttsTotalDurationMs: Long = 0L,
    val ttsChapterStartPositionMs: Long = 0L,
    val ttsChapterDurationMs: Long = 0L,
    val pendingTtsScrollIndex: Int? = null,
    val ttsAutoScroll: Boolean = true,
    val highlightEnabled: Boolean = true,
    val ttsVoiceName: String = "",
    val ttsSleepTimerMode: TtsSleepTimerMode = TtsSleepTimerMode.OFF,
    val ttsSleepTimerMinutes: Int = 0,
    val ttsSleepTimerRemainingSeconds: Int = 0,
    val ttsSleepTimerFinishChapter: Boolean = false,
    val ttsSleepTimerFadeOut: Boolean = true,
    val ttsSleepTimerShakeToExtend: Boolean = true
) {
    val ttsPlaying: Boolean get() = status == TtsPlaybackStatus.Playing ||
        status == TtsPlaybackStatus.Preparing || status == TtsPlaybackStatus.Buffering
    val ttsLoading: Boolean get() = status == TtsPlaybackStatus.Preparing
    val ttsSessionActive: Boolean get() = ttsPlaying || status == TtsPlaybackStatus.Paused
    val ttsHighlightIndex: Int? get() = ttsSpokenIndex.takeIf { highlightEnabled && ttsSessionActive }
}

@Immutable
data class TtsPlayerActions(
    val onTtsPlay: () -> Unit = {},
    val onTtsPause: () -> Unit = {},
    val onTtsStop: () -> Unit = {},
    val onTtsSkip: (Int) -> Unit = {},
    val onTtsSkipChapter: (Int) -> Unit = {},
    val onTtsChangeRate: (Float) -> Unit = {},
    val onTtsChangePitchSemitones: (Int) -> Unit = {},
    val onTtsToggleLinkPitchToSpeed: (Boolean) -> Unit = {},
    val onTtsResetSpeedAndPitch: () -> Unit = {},
    val onTtsScrollHandled: () -> Unit = {},
    val onTtsSeekToReaderIndex: (Int) -> Unit = {},
    val onTtsSeekToPositionMs: (Long) -> Unit = {},
    val onTtsSeekByDeltaMs: (Long) -> Unit = {},
    val onTtsChangeSeekSteps: (backSeconds: Int, forwardSeconds: Int) -> Unit = { _, _ -> },
    val onTtsSetSleepTimerMinutes: (Int) -> Unit = {},
    val onTtsToggleSleepTimerChapter: () -> Unit = {},
    val onTtsStartSleepTimer: (minutes: Int, finishChapter: Boolean, fadeOut: Boolean, shakeToExtend: Boolean) -> Unit = { _, _, _, _ -> },
    val onTtsClearSleepTimer: () -> Unit = {},
    val onTtsOpenVoiceSelection: () -> Unit = {}
)
