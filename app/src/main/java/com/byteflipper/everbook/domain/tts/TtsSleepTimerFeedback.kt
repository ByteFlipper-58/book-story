/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.tts

/**
 * Platform bridge for TTS sleep timer shake-to-extend detection and haptic confirmation,
 * keeping [TtsController] pure and testable without Android framework dependencies.
 */
interface TtsSleepTimerFeedback {
    fun startShakeDetection(onShake: () -> Unit)
    fun stopShakeDetection()
    fun vibrateExtendConfirmation()

    companion object {
        val NoOp: TtsSleepTimerFeedback = object : TtsSleepTimerFeedback {
            override fun startShakeDetection(onShake: () -> Unit) = Unit
            override fun stopShakeDetection() = Unit
            override fun vibrateExtendConfirmation() = Unit
        }
    }
}
