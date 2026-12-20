package com.byteflipper.everbook.data.audiobook

import android.os.SystemClock
import android.util.Log
import com.byteflipper.everbook.domain.audiobook.AudiobookSessionState
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import com.byteflipper.everbook.ui.library.LibraryScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class AudiobookProgress(
    private val scope: CoroutineScope,
    private val audiobookRepository: AudiobookRepository,
    private val playbackStore: AudiobookPlaybackStore
) {
    private val persistence = Mutex()

    suspend fun <T> afterWrites(block: suspend () -> T): T = persistence.withLock { block() }

    private var rememberedBookId = -1

    // Enter the FIFO mutex on Main.immediate before dispatching any I/O.
    fun enqueueWrite(write: suspend () -> Unit) {
        scope.launch {
            persistence.withLock {
                try {
                    withContext(Dispatchers.IO) { write() }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("AudiobookProgress", "Failed saving audiobook state", e)
                }
            }
        }
    }

    private var lastId = -1
    private var lastPersistElapsedMs = 0L
    fun persistCurrentPosition(current: AudiobookSessionState, force: Boolean) {
        if (current.bookId < 0) return
        val now = SystemClock.elapsedRealtime()
        if (!force && current.bookId == lastId && now - lastPersistElapsedMs < 5_000L) return
        lastId = current.bookId
        lastPersistElapsedMs = now

        val progress = AudiobookTimeline.progress(current.bookPositionMs, current.totalDurationMs)
        enqueueWrite {
            audiobookRepository.updatePlaybackPosition(
                bookId = current.bookId,
                trackIndex = current.currentTrackIndex,
                positionMs = current.currentTrackPositionMs,
                progress = progress
            )
            if (rememberedBookId != current.bookId) {
                playbackStore.rememberBook(current.bookId)
                rememberedBookId = current.bookId
            }
            if (force) LibraryScreen.refreshListChannel.trySend(0)
        }
    }

    fun persistAudioSettings(current: AudiobookSessionState, customSpeed: Boolean = false) {
        if (current.bookId < 0) return
        enqueueWrite {
            if (customSpeed) playbackStore.markCustomSpeed(current.bookId)
            audiobookRepository.updateAudioSettings(
                bookId = current.bookId,
                speed = current.speed,
                skipSilence = current.skipSilence,
                boostDb = current.boostDb
            )
        }
    }
}
