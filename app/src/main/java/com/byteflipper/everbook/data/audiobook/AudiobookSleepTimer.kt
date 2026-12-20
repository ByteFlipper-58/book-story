/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.MainThread
import com.byteflipper.everbook.domain.audiobook.AudiobookSessionState
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch


private const val SLEEP_FADE_OUT_SECONDS = 10
private const val SLEEP_MAX_MINUTES = 120
private const val SLEEP_SHAKE_EXTEND_MINUTES = 10
private const val SLEEP_SHAKE_GRACE_WINDOW_MS = 60_000L

internal class AudiobookSleepTimer(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val _state: MutableStateFlow<AudiobookSessionState>,
    private val playbackStore: AudiobookPlaybackStore,
    private val shakeDetector: SleepTimerShakeDetector,
    private val enqueueWrite: (suspend () -> Unit) -> Unit,
    private val setVolume: (Float) -> Unit,
    private val pause: () -> Unit,
    private val play: () -> Unit
) {
    private var sleepTimerJob: Job? = null
    private var sleepTimerGraceJob: Job? = null

    private var sleepTimerTargetChapterIndex: Int? = null
    private var sleepTimerEndElapsedMs = 0L

    @MainThread
    fun startSleepTimer(
        minutes: Int,
        finishCurrentChapter: Boolean,
        fadeOut: Boolean,
        shakeToExtend: Boolean
    ) {
        val clampedMinutes = minutes.coerceIn(0, SLEEP_MAX_MINUTES)
        cancelSleepTimer()

        enqueueWrite {
            playbackStore.setSleepFinishChapterEnabled(finishCurrentChapter)
            playbackStore.setSleepFadeOutEnabled(fadeOut)
            playbackStore.setShakeToExtendEnabled(shakeToExtend)
            if (clampedMinutes > 0) {
                playbackStore.setLastSleepTimerMinutes(clampedMinutes)
            }
        }

        if (clampedMinutes == 0 && !finishCurrentChapter) {
            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.OFF,
                    sleepTimerRemainingSeconds = 0,
                    sleepTimerFinishChapter = false,
                    sleepTimerFadeOut = fadeOut,
                    sleepTimerShakeToExtend = shakeToExtend
                )
            }
            return
        }

        if (clampedMinutes == 0 && finishCurrentChapter) {
            sleepTimerTargetChapterIndex = _state.value.currentChapterIndex
            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.END_OF_CHAPTER,
                    sleepTimerRemainingSeconds = 0,
                    sleepTimerFinishChapter = true,
                    sleepTimerFadeOut = fadeOut,
                    sleepTimerShakeToExtend = shakeToExtend
                )
            }
            if (shakeToExtend) attachShakeDetector()
            return
        }

        val totalSeconds = clampedMinutes * 60
        sleepTimerEndElapsedMs = SystemClock.elapsedRealtime() + totalSeconds * 1000L
        _state.update {
            it.copy(
                sleepTimerMode = TtsSleepTimerMode.MINUTES,
                sleepTimerMinutes = clampedMinutes,
                sleepTimerRemainingSeconds = totalSeconds,
                sleepTimerFinishChapter = finishCurrentChapter,
                sleepTimerFadeOut = fadeOut,
                sleepTimerShakeToExtend = shakeToExtend
            )
        }
        if (shakeToExtend) attachShakeDetector()

        sleepTimerJob = scope.launch {
            while (isActive) {
                delay(500L)
                val remainingMs = sleepTimerEndElapsedMs - SystemClock.elapsedRealtime()
                val cur = _state.value
                if (remainingMs <= 0L) {
                    setVolume(1.0f)
                    if (cur.sleepTimerFinishChapter && cur.chapters.size > 1) {
                        // Defer pause until the current chapter finishes cleanly.
                        sleepTimerTargetChapterIndex = cur.currentChapterIndex
                        _state.update {
                            it.copy(
                                sleepTimerMode = TtsSleepTimerMode.END_OF_CHAPTER,
                                sleepTimerRemainingSeconds = 0
                            )
                        }
                    } else {
                        pause()
                        _state.update {
                            it.copy(
                                sleepTimerMode = TtsSleepTimerMode.OFF,
                                sleepTimerRemainingSeconds = 0
                            )
                        }
                        startSleepTimerGraceWindow()
                    }
                    break
                }
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                val shouldFade = cur.sleepTimerFadeOut &&
                    !(cur.sleepTimerFinishChapter && cur.chapters.size > 1) &&
                    remainingMs <= SLEEP_FADE_OUT_SECONDS * 1000L &&
                    cur.isPlaying
                if (shouldFade) {
                    val fade = (remainingMs.toFloat() / (SLEEP_FADE_OUT_SECONDS * 1000f))
                        .coerceIn(0.05f, 1.0f)
                    setVolume(fade)
                } else {
                    setVolume(1.0f)
                }
                if (remainingSec != cur.sleepTimerRemainingSeconds) {
                    _state.update { it.copy(sleepTimerRemainingSeconds = remainingSec) }
                }
            }
        }
    }

    @MainThread
    fun clearSleepTimer() {
        cancelSleepTimer()
        _state.update {
            it.copy(
                sleepTimerMode = TtsSleepTimerMode.OFF,
                sleepTimerRemainingSeconds = 0
            )
        }
    }

    @MainThread
    private fun setSleepTimerMinutes(minutes: Int) {
        val cur = _state.value
        startSleepTimer(
            minutes = minutes,
            finishCurrentChapter = cur.sleepTimerFinishChapter,
            fadeOut = cur.sleepTimerFadeOut,
            shakeToExtend = cur.sleepTimerShakeToExtend
        )
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerGraceJob?.cancel()
        sleepTimerGraceJob = null
        sleepTimerTargetChapterIndex = null
        sleepTimerEndElapsedMs = 0L
        shakeDetector.stop()
        setVolume(1.0f)
    }

    private fun attachShakeDetector() {
        shakeDetector.start {
            scope.launch {
                onSleepTimerShakeDetected()
            }
        }
    }

    private fun startSleepTimerGraceWindow() {
        if (!_state.value.sleepTimerShakeToExtend) {
            shakeDetector.stop()
            return
        }
        sleepTimerGraceJob?.cancel()
        attachShakeDetector()
        sleepTimerGraceJob = scope.launch {
            delay(SLEEP_SHAKE_GRACE_WINDOW_MS)
            if (_state.value.sleepTimerMode == TtsSleepTimerMode.OFF) {
                shakeDetector.stop()
            }
        }
    }

    @MainThread
    private fun onSleepTimerShakeDetected() {
        val current = _state.value
        if (!current.sleepTimerShakeToExtend || current.bookId < 0) return

        when (current.sleepTimerMode) {
            TtsSleepTimerMode.MINUTES -> {
                val remainingMin = ((current.sleepTimerRemainingSeconds + 59) / 60).coerceAtLeast(0)
                val nextMin = (remainingMin + SLEEP_SHAKE_EXTEND_MINUTES)
                    .coerceIn(SLEEP_SHAKE_EXTEND_MINUTES, SLEEP_MAX_MINUTES)
                vibrateShortConfirmation()
                setSleepTimerMinutes(nextMin)
            }

            TtsSleepTimerMode.END_OF_CHAPTER -> {
                val nextTarget = ((sleepTimerTargetChapterIndex ?: current.currentChapterIndex) + 1)
                    .coerceAtMost(current.chapters.lastIndex.coerceAtLeast(0))
                sleepTimerTargetChapterIndex = nextTarget
                vibrateShortConfirmation()
            }

            TtsSleepTimerMode.OFF -> {
                // Grace window right after sleep timer paused playback: resume & add +10 min!
                if (sleepTimerGraceJob?.isActive == true && !current.isPlaying) {
                    vibrateShortConfirmation()
                    play()
                    setSleepTimerMinutes(SLEEP_SHAKE_EXTEND_MINUTES)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateShortConfirmation() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator
            } else {
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(VibrationEffect.createOneShot(60L, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    fun checkSleepTimerChapterBoundary() {
        val current = _state.value
        val target = sleepTimerTargetChapterIndex ?: return
        if (current.sleepTimerMode == TtsSleepTimerMode.END_OF_CHAPTER &&
            current.isPlaying &&
            current.currentChapterIndex > target
        ) {
            sleepTimerTargetChapterIndex = null
            pause()
            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.OFF,
                    sleepTimerMinutes = 0,
                    sleepTimerRemainingSeconds = 0
                )
            }
            startSleepTimerGraceWindow()
        }
    }
}
