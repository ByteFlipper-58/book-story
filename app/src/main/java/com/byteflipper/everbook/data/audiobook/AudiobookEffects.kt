/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import androidx.media3.common.C


internal class AudiobookEffects {
    private var activeSession = 0
    private var loudnessEnhancer: LoudnessEnhancer? = null
    fun applyLoudnessBoost(sessionId: Int, boostDb: Int) {
        if (sessionId != activeSession) releaseLoudnessEnhancer()
        activeSession = sessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        if (boostDb <= 0) {
            releaseLoudnessEnhancer()
            return
        }
        try {
            val enhancer = loudnessEnhancer ?: LoudnessEnhancer(sessionId).also {
                loudnessEnhancer = it
            }
            enhancer.setTargetGain(boostDb * 100) // millibels: 100 mB = 1 dB
            enhancer.enabled = true
        } catch (e: Exception) {
            Log.w("AudiobookEffects", "LoudnessEnhancer unavailable on this device: ${e.message}")
            releaseLoudnessEnhancer()
        }
    }

    fun releaseLoudnessEnhancer() {
        try {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        } finally {
            loudnessEnhancer = null
        }
    }
}
