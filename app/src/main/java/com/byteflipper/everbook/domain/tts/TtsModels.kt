/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.tts

import androidx.compose.runtime.Immutable

enum class TtsProviderId {
    SYSTEM,
    /** Fish Audio — first cloud provider (Phase 2). https://docs.fish.audio */
    FISH_AUDIO,
    YANDEX,
    GOOGLE_CLOUD,
    OPENAI
}

@Immutable
data class TtsCapabilities(
    val supportsWordTimings: Boolean,
    val requiresNetwork: Boolean,
    val supportsOffline: Boolean,
    val supportsPitch: Boolean,
    val maxCharsPerRequest: Int
)

@Immutable
data class TtsVoice(
    val id: String,
    val name: String,
    val localeTag: String,
    val quality: Int = 0,
    val isNetwork: Boolean = false,
    val authorName: String = "",
    val description: String = "",
    val coverImageUrl: String = "",
    /** Public sample URL from Fish Audio `samples[].audio`, if any. */
    val previewAudioUrl: String? = null,
    /** Bookmarked/favorited by the signed-in Fish account (`marked`). */
    val isMarked: Boolean = false,
    val isLiked: Boolean = false,
    /** Owned by the active Fish workspace (`self=true` listing). */
    val isOwned: Boolean = false,
    val languages: List<String> = emptyList(),
    val tags: List<String> = emptyList()
)

enum class TtsVoiceSort {
    SCORE,
    POPULAR,
    NEWEST
}

enum class TtsVoiceVisibility {
    ANY,
    PUBLIC,
    UNLIST,
    PRIVATE
}

@Immutable
data class TtsVoiceFilters(
    /** Fish `self=true` — only voices owned by the signed-in workspace. */
    val selfOnly: Boolean = false,
    /** Fish `language` query. null = all. */
    val language: String? = null,
    /** Fish `title_language` query. null = all. */
    val titleLanguage: String? = null,
    /** Fish `tag` query. blank = none. */
    val tag: String = "",
    /** Fish `author_id` query. blank = none. */
    val authorId: String = "",
    val sort: TtsVoiceSort = TtsVoiceSort.POPULAR,
    /** Fish `licensed=true`. Ignored when [selfOnly] is true. */
    val licensedOnly: Boolean = false,
    /** Fish `visibility`. Only applied when [selfOnly] is true. */
    val visibility: TtsVoiceVisibility = TtsVoiceVisibility.ANY
) {
    fun toApiSort(): String = when (sort) {
        TtsVoiceSort.SCORE -> "score"
        TtsVoiceSort.POPULAR -> "task_count"
        TtsVoiceSort.NEWEST -> "created_at"
    }

    fun activeCount(): Int {
        var count = 0
        if (selfOnly) count++
        if (!language.isNullOrBlank()) count++
        if (!titleLanguage.isNullOrBlank()) count++
        if (tag.isNotBlank()) count++
        if (authorId.isNotBlank()) count++
        if (sort != TtsVoiceSort.POPULAR) count++
        if (licensedOnly) count++
        if (selfOnly && visibility != TtsVoiceVisibility.ANY) count++
        return count
    }
}

@Immutable
data class TtsVoicePage(
    val items: List<TtsVoice>,
    val total: Int,
    val pageNumber: Int,
    val hasMore: Boolean
)

@Immutable
data class TtsEngineConfig(
    val localeTag: String,
    val voiceId: String,
    val rate: Float,
    val pitch: Float,
    val providerId: TtsProviderId = TtsProviderId.SYSTEM,
    /** Fish Audio model header, e.g. `s2.1-pro-free` / `s2.1-pro`. */
    val modelId: String = ""
)

enum class TtsUtteranceKind {
    CHAPTER,
    TEXT
}

@Immutable
data class TtsUtterance(
    val id: String,
    val readerTextIndex: Int,
    val kind: TtsUtteranceKind,
    val text: String,
    /** Offset of this chunk inside the original paragraph/chapter string. */
    val charOffsetInParagraph: Int = 0,
    val rawLength: Int = text.length,
    val baseDurationMs: Long = 1_000L,
    val baseStartMs: Long = 0L,
    val sourceMapping: TtsTextMapping? = null
) {
    fun rawRange(start: Int, end: Int): TtsTextRange =
        sourceMapping?.rawRange(start, end) ?: TtsTextRange(
            charOffsetInParagraph + start.coerceIn(0, rawLength),
            charOffsetInParagraph + end.coerceIn(0, rawLength)
        )

    fun spokenOffset(rawOffset: Int): Int = sourceMapping?.spokenOffset(rawOffset)
        ?: (rawOffset - charOffsetInParagraph).coerceIn(0, text.length)
}

@Immutable
data class TtsWordTiming(
    val word: String,
    val startMs: Long,
    val endMs: Long,
    val charStart: Int,
    val charEnd: Int
)

sealed class TtsPrepareResult {
    data object Ready : TtsPrepareResult()
    data class MissingLanguageData(val localeTag: String) : TtsPrepareResult()
    data class Error(val message: String) : TtsPrepareResult()
}

@Immutable
data class TtsSynthesizeRequest(
    val utterance: TtsUtterance,
    val config: TtsEngineConfig,
    val startPositionMs: Long = 0L
)

sealed class TtsAudioChunk {
    /**
     * System / streaming engines speak in-place; completion is signaled via [TtsSpeakListener].
     */
    data class Streaming(
        val utteranceId: String
    ) : TtsAudioChunk()

    /**
     * Cloud providers (Phase 2) return playable audio bytes/file.
     */
    data class File(
        val path: String,
        val durationMs: Long? = null,
        val wordTimings: List<TtsWordTiming> = emptyList()
    ) : TtsAudioChunk()
}

enum class TtsPlaybackStatus {
    Idle,
    Preparing,
    Playing,
    Paused,
    Buffering,
    Error
}

enum class TtsSleepTimerMode {
    OFF,
    MINUTES,
    END_OF_CHAPTER
}

@Immutable
data class TtsSessionState(
    val status: TtsPlaybackStatus = TtsPlaybackStatus.Idle,
    val bookId: Int = -1,
    val bookTitle: String = "",
    val bookAuthor: String = "",
    val chapterTitle: String = "",
    val chapterIndex: Int = 0,
    val chapterCount: Int = 0,
    val unitIndex: Int = 0,
    val totalUnits: Int = 0,
    val readerTextIndex: Int = 0,
    val charStart: Int? = null,
    val charEnd: Int? = null,
    val progress: Float = 0f,
    val currentPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val chapterStartPositionMs: Long = 0L,
    val chapterDurationMs: Long = 0L,
    val chapterRemainingMs: Long = 0L,
    val rate: Float = 1f,
    val pitch: Float = 1f,
    val linkPitchToSpeed: Boolean = false,
    val seekBackSeconds: Int = 10,
    val seekForwardSeconds: Int = 30,
    val providerId: TtsProviderId = TtsProviderId.SYSTEM,
    val errorMessage: String? = null,
    val currentTextPreview: String = "",
    val sleepTimerMode: TtsSleepTimerMode = TtsSleepTimerMode.OFF,
    val sleepTimerMinutes: Int = 0,
    val sleepTimerRemainingSeconds: Int = 0,
    val sleepTimerFinishChapter: Boolean = false,
    val sleepTimerFadeOut: Boolean = true,
    val sleepTimerShakeToExtend: Boolean = true,
    val textSource: TtsTextSource = TtsTextSource(),
    val timingQuality: TtsTimingQuality = TtsTimingQuality.UNAVAILABLE
)

@Immutable
data class TtsPlaybackSnapshot(
    val bookId: Int,
    val bookTitle: String,
    val readerTextIndex: Int,
    val unitIndex: Int,
    val wasPlaying: Boolean,
    val textSource: TtsTextSource = TtsTextSource(),
    /** Original UTF-16 coordinate, independent of provider chunk size/normalization. */
    val charOffsetInParagraph: Int = 0,
    val elapsedBaseInUnitMs: Long = 0L,
    /** Actual position within the synthesized file, not estimated book/listening time. */
    val audioPositionMs: Long? = null,
    val audioConfigKey: String = "",
    val unitTextKey: String = ""
)

enum class TtsTimingQuality { UNAVAILABLE, APPROXIMATE, PROVIDER }

interface TtsSpeakListener {
    fun onEnqueued(utteranceId: String) {}
    fun onStart(utteranceId: String)
    fun onRangeStart(utteranceId: String, start: Int, end: Int, frame: Int) {}
    fun onTimingQuality(quality: TtsTimingQuality) {}
    fun onAudioPosition(positionMs: Long, durationMs: Long) {}
    fun onDone(utteranceId: String)
    fun onError(utteranceId: String, message: String)
}
