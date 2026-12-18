/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import com.byteflipper.everbook.domain.tts.TtsProvider
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsProviderRegistry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultTtsProviderRegistry @Inject constructor(
    private val systemTtsProvider: SystemTtsProvider,
    private val fishAudioTtsProvider: FishAudioTtsProvider
) : TtsProviderRegistry {

    override fun get(id: TtsProviderId): TtsProvider = when (id) {
        TtsProviderId.FISH_AUDIO -> fishAudioTtsProvider
        TtsProviderId.SYSTEM,
        TtsProviderId.YANDEX,
        TtsProviderId.GOOGLE_CLOUD,
        TtsProviderId.OPENAI -> systemTtsProvider
    }
}
