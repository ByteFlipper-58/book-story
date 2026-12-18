/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.util.Log
import com.byteflipper.everbook.domain.statistics.ReadingSession
import com.byteflipper.everbook.domain.tts.TtsPlaybackSnapshot
import com.byteflipper.everbook.domain.tts.TtsPlaybackStore
import com.byteflipper.everbook.domain.tts.TtsProgressRepository
import com.byteflipper.everbook.domain.use_case.statistics.RecordReadingSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Process-owned, ordered writes. Pending work never retains a destroyed playback service. */
@Singleton
class TtsPlaybackPersistence @Inject constructor(
    private val store: TtsPlaybackStore,
    private val progress: TtsProgressRepository,
    private val recordReadingSession: RecordReadingSession
) {
    private sealed interface Write {
        data class Snapshot(val value: TtsPlaybackSnapshot, val totalEntries: Int) : Write
        data class Session(val value: ReadingSession) : Write
    }

    private val writes = Channel<Write>(Channel.UNLIMITED)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            var lastProgress: Triple<Int, Int, Int>? = null
            for (write in writes) {
                try {
                    when (write) {
                        is Write.Snapshot -> {
                            store.save(write.value)
                            val key = Triple(write.value.bookId, write.value.readerTextIndex, write.totalEntries)
                            if (key != lastProgress) {
                                progress.save(key.first, key.second, key.third)
                                lastProgress = key
                            }
                        }
                        is Write.Session -> recordReadingSession.execute(write.value)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("TtsPersistence", "Unable to persist playback data", e)
                }
            }
        }
    }

    fun save(snapshot: TtsPlaybackSnapshot, totalEntries: Int) {
        writes.trySend(Write.Snapshot(snapshot, totalEntries))
    }

    fun record(session: ReadingSession) {
        writes.trySend(Write.Session(session))
    }
}
