package com.byteflipper.everbook.domain.tts

import kotlin.math.roundToLong

/**
 * The reader/controller use listening time (estimated wall-clock duration at the chosen
 * rate). Media3 uses source media time and advances it at playbackParameters.speed.
 * Convert exactly once at that boundary, including seeks in the opposite direction.
 */
object TtsTimeline {
    fun toMediaTime(listeningMs: Long, rate: Float): Long =
        (listeningMs.coerceAtLeast(0L).toDouble() * rate.coerceIn(0.5f, 2.5f)).roundToLong()

    fun toListeningTime(mediaMs: Long, rate: Float): Long =
        (mediaMs.coerceAtLeast(0L).toDouble() / rate.coerceIn(0.5f, 2.5f)).roundToLong()
}
