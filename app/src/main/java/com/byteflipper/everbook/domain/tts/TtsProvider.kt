/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.tts

/**
 * Pluggable backend for system speech or cloud synthesis and playback.
 */
interface TtsProvider {
    val id: TtsProviderId
    val capabilities: TtsCapabilities

    suspend fun prepare(config: TtsEngineConfig): TtsPrepareResult

    fun listVoices(): List<TtsVoice>

    /**
     * For streaming/system engines: begins speaking and reports progress via [listener].
     * For cloud engines: may synthesize to file then play; still report via [listener].
     */
    suspend fun speak(
        request: TtsSynthesizeRequest,
        listener: TtsSpeakListener
    ): TtsAudioChunk

    suspend fun prefetch(request: TtsSynthesizeRequest) {}

    fun isCached(request: TtsSynthesizeRequest): Boolean = !capabilities.requiresNetwork

    fun setVolume(volume: Float) {}

    fun pause() {
        stop()
    }

    fun stop()

    fun shutdown()

    /** Release narration resources without interrupting an independent voice preview. */
    fun releasePlaybackResources() {
        stop()
    }

    fun applyConfig(config: TtsEngineConfig)
}
