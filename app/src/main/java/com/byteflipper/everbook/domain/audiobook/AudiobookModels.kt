/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.audiobook

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode

@Immutable
data class AudiobookTrack(
    val id: Int = 0,
    val bookId: Int = 0,
    val trackIndex: Int,
    val title: String,
    val uri: String,
    val filePath: String,
    val durationMs: Long,
    val startOffsetMs: Long
) {
    val endOffsetMs: Long
        get() = startOffsetMs + durationMs.coerceAtLeast(0L)
}

@Immutable
data class AudiobookChapter(
    val id: Int = 0,
    val bookId: Int = 0,
    val chapterIndex: Int,
    val trackIndex: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val bookStartMs: Long,
    val bookEndMs: Long
) {
    val durationMs: Long
        get() = (bookEndMs - bookStartMs).coerceAtLeast(0L)
}

@Immutable
data class AudiobookBookmark(
    val id: Int = 0,
    val bookId: Int,
    val trackIndex: Int,
    val positionMs: Long,
    val bookPositionMs: Long,
    val chapterTitle: String,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class AudiobookPlaybackStatus {
    Idle,
    Loading,
    Playing,
    Paused,
    Error
}

@Immutable
data class AudiobookSessionState(
    val bookId: Int = -1,
    val bookTitle: String = "",
    val bookAuthor: String = "",
    val status: AudiobookPlaybackStatus = AudiobookPlaybackStatus.Idle,
    val tracks: List<AudiobookTrack> = emptyList(),
    val chapters: List<AudiobookChapter> = emptyList(),
    val currentTrackIndex: Int = 0,
    val currentTrackPositionMs: Long = 0L,
    val bookPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val currentChapterIndex: Int = 0,
    val currentChapterTitle: String = "",
    val chapterStartMs: Long = 0L,
    val chapterDurationMs: Long = 0L,
    val speed: Float = 1.0f,
    val pitchSemitones: Int = 0,
    val linkPitchToSpeed: Boolean = false,
    val skipSilence: Boolean = false,
    val boostDb: Int = 0,
    val sleepTimerMode: TtsSleepTimerMode = TtsSleepTimerMode.OFF,
    val sleepTimerMinutes: Int = 0,
    val sleepTimerRemainingSeconds: Int = 0,
    val sleepTimerFinishChapter: Boolean = false,
    val sleepTimerFadeOut: Boolean = true,
    val sleepTimerShakeToExtend: Boolean = true,
    val errorMessage: String? = null
) {
    val isPlaying: Boolean
        get() = status == AudiobookPlaybackStatus.Playing || status == AudiobookPlaybackStatus.Loading

    val isLoading: Boolean
        get() = status == AudiobookPlaybackStatus.Loading

    val isSessionActive: Boolean
        get() = bookId >= 0 && (isPlaying || status == AudiobookPlaybackStatus.Paused)
}

object AudiobookTimeline {

    /** A decoder may discover a missing duration after import. Only later tracks move. */
    fun withKnownDuration(
        session: AudiobookSessionState,
        trackIndex: Int,
        durationMs: Long
    ): AudiobookSessionState {
        val track = session.tracks.getOrNull(trackIndex) ?: return session
        if (durationMs <= 0L || track.durationMs > 0L) return session
        val tracks = session.tracks.map {
            when {
                it.trackIndex == trackIndex -> it.copy(durationMs = durationMs)
                it.trackIndex > trackIndex -> it.copy(startOffsetMs = it.startOffsetMs + durationMs)
                else -> it
            }
        }
        val chapters = session.chapters.map {
            when {
                it.trackIndex > trackIndex -> it.copy(
                    bookStartMs = it.bookStartMs + durationMs,
                    bookEndMs = it.bookEndMs + durationMs
                )
                it.trackIndex == trackIndex && it.endMs <= it.startMs -> it.copy(
                    endMs = durationMs,
                    bookEndMs = track.startOffsetMs + durationMs
                )
                else -> it
            }
        }
        return session.copy(tracks = tracks, chapters = chapters, totalDurationMs = totalDurationMs(tracks))
    }

    fun trackToBookPosition(
        tracks: List<AudiobookTrack>,
        trackIndex: Int,
        positionInTrackMs: Long
    ): Long {
        if (tracks.isEmpty()) return positionInTrackMs.coerceAtLeast(0L)
        val track = tracks.getOrNull(trackIndex) ?: return 0L
        val clampedPos = if (track.durationMs > 0L) {
            positionInTrackMs.coerceIn(0L, track.durationMs)
        } else {
            positionInTrackMs.coerceAtLeast(0L)
        }
        return (track.startOffsetMs + clampedPos).coerceAtLeast(0L)
    }

    fun bookPositionToTrack(
        tracks: List<AudiobookTrack>,
        bookPositionMs: Long
    ): Pair<Int, Long> {
        if (tracks.isEmpty()) return 0 to bookPositionMs.coerceAtLeast(0L)
        val clamped = bookPositionMs.coerceAtLeast(0L)
        for (i in tracks.indices) {
            val track = tracks[i]
            val isLast = i == tracks.lastIndex
            if (isLast || clamped < track.endOffsetMs) {
                val posInTrack = (clamped - track.startOffsetMs)
                    .coerceIn(0L, track.durationMs.coerceAtLeast(0L))
                return track.trackIndex to posInTrack
            }
        }
        val last = tracks.last()
        return last.trackIndex to last.durationMs.coerceAtLeast(0L)
    }

    fun chapterIndexAt(
        chapters: List<AudiobookChapter>,
        bookPositionMs: Long
    ): Int {
        if (chapters.isEmpty()) return 0
        val pos = bookPositionMs.coerceAtLeast(0L)
        var lo = 0
        var hi = chapters.lastIndex
        var result = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (chapters[mid].bookStartMs <= pos) {
                result = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return result
    }

    fun progress(bookPositionMs: Long, totalDurationMs: Long): Float {
        if (totalDurationMs <= 0L) return 0f
        return (bookPositionMs.toDouble() / totalDurationMs.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
    }

    /**
     * Progressive smart rewind after pause so listeners recover context without re-listening
     * to long stretches on brief interruptions.
     */
    fun smartRewindMs(pausedDurationMs: Long): Long = when {
        pausedDurationMs < 30_000L -> 0L
        pausedDurationMs < 5 * 60_000L -> 3_000L
        pausedDurationMs < 30 * 60_000L -> 5_000L
        else -> 10_000L
    }

    fun totalDurationMs(tracks: List<AudiobookTrack>): Long {
        if (tracks.isEmpty()) return 0L
        val last = tracks.last()
        return (last.startOffsetMs + last.durationMs.coerceAtLeast(0L)).coerceAtLeast(0L)
    }

    /** Wall-clock remaining duration adjusted for playback speed. */
    fun adjustedDurationMs(rawDurationMs: Long, speed: Float): Long {
        val safeRaw = rawDurationMs.coerceAtLeast(0L)
        val safeSpeed = speed.coerceIn(0.25f, 3.0f)
        return kotlin.math.round(safeRaw.toDouble() / safeSpeed.toDouble()).toLong()
    }

    fun formatSpeed(speed: Float): String {
        val rounded = kotlin.math.round(speed.coerceIn(0.25f, 3.0f) * 20.0) / 20.0
        val hundredths = kotlin.math.round(rounded * 100.0).toInt()
        return if (hundredths % 10 == 0) {
            String.format(java.util.Locale.US, "%.1f", rounded)
        } else {
            String.format(java.util.Locale.US, "%.2f", rounded)
        }
    }

    fun semitonesToPitchFactor(semitones: Int): Float {
        val clamped = semitones.coerceIn(-12, 12)
        return Math.pow(2.0, clamped / 12.0).toFloat()
    }

    fun pitchFactorToSemitones(pitchFactor: Float): Int {
        val safe = pitchFactor.coerceIn(0.5f, 2.0f).toDouble()
        return kotlin.math.round(12.0 * kotlin.math.ln(safe) / kotlin.math.ln(2.0))
            .toInt()
            .coerceIn(-12, 12)
    }

    fun speedToSemitones(speed: Float): Int {
        val safe = speed.coerceIn(0.25f, 3.0f).toDouble()
        return kotlin.math.round(12.0 * kotlin.math.ln(safe) / kotlin.math.ln(2.0))
            .toInt()
            .coerceIn(-12, 12)
    }

    fun effectivePitchFactor(
        speed: Float,
        pitchSemitones: Int,
        linkPitchToSpeed: Boolean
    ): Float {
        return if (linkPitchToSpeed) {
            speed.coerceIn(0.25f, 3.0f)
        } else {
            semitonesToPitchFactor(pitchSemitones)
        }
    }

    fun formatSemitones(semitones: Int): String = when {
        semitones > 0 -> "+$semitones st"
        semitones < 0 -> "\u2212${kotlin.math.abs(semitones)} st"
        else -> "0 st"
    }
}
