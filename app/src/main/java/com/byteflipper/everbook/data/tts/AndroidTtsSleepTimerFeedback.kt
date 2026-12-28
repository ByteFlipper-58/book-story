/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.byteflipper.everbook.data.audiobook.SleepTimerShakeDetector
import com.byteflipper.everbook.domain.tts.TtsSleepTimerFeedback
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidTtsSleepTimerFeedback @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val shakeDetector: SleepTimerShakeDetector
) : TtsSleepTimerFeedback {

    override fun startShakeDetection(onShake: () -> Unit) {
        shakeDetector.start(onShake)
    }

    override fun stopShakeDetection() {
        shakeDetector.stop()
    }

    @Suppress("DEPRECATION")
    override fun vibrateExtendConfirmation() {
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
}
