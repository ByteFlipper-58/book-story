package com.byteflipper.everbook.data.audiobook

import android.util.Log
import com.byteflipper.everbook.domain.audiobook.AudiobookSessionState
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.statistics.ReadingSession
import com.byteflipper.everbook.domain.use_case.statistics.RecordReadingSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val MIN_SESSION_DURATION_MS = 5_000L

internal class AudiobookStatistics(
    private val scope: CoroutineScope,
    private val recordReadingSession: RecordReadingSession
) {
    // Listening session tracking for Statistics
    private var listeningStartTimeMs: Long? = null
    private var listeningBookId: Int = -1
    private var listeningStartProgress: Float = 0f

    fun start(current: AudiobookSessionState) {
        if (current.bookId < 0) return
        if (listeningStartTimeMs != null && listeningBookId == current.bookId) return
        listeningBookId = current.bookId
        listeningStartTimeMs = System.currentTimeMillis()
        listeningStartProgress = AudiobookTimeline.progress(current.bookPositionMs, current.totalDurationMs)
    }

    fun flush(current: AudiobookSessionState) {
        val startMs = listeningStartTimeMs ?: return
        val bookId = listeningBookId
        val startProgress = listeningStartProgress
        listeningStartTimeMs = null
        listeningBookId = -1

        val endMs = System.currentTimeMillis()
        if (bookId < 0 || endMs - startMs < MIN_SESSION_DURATION_MS) return

        val endProgress = if (current.bookId == bookId) {
            AudiobookTimeline.progress(current.bookPositionMs, current.totalDurationMs)
        } else {
            startProgress
        }
        scope.launch(Dispatchers.IO) {
            try {
                recordReadingSession.execute(
                    ReadingSession(
                        bookId = bookId,
                        startTime = startMs,
                        endTime = endMs,
                        progressStart = startProgress,
                        progressEnd = endProgress,
                        pagesRead = 0
                    )
                )
            } catch (e: Exception) {
                Log.w("AudiobookStatistics", "Failed recording audiobook session", e)
            }
        }
    }
}
