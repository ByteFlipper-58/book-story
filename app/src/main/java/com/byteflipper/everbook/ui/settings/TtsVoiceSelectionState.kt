/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.settings

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.domain.tts.TtsVoiceFilters

@Immutable
data class TtsVoiceSelectionState(
    val providerId: TtsProviderId = TtsProviderId.SYSTEM,
    val query: String = "",
    val filters: TtsVoiceFilters = TtsVoiceFilters(),
    val draftFilters: TtsVoiceFilters = TtsVoiceFilters(),
    val showFiltersSheet: Boolean = false,
    val appLanguageCode: String = "en",
    val voices: List<TtsVoice> = emptyList(),
    val selectedVoiceId: String = "",
    val selectedVoiceName: String = "",
    val pageNumber: Int = 1,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val previewVoiceId: String? = null,
    val errorMessage: String? = null,
    val apiKeyMissing: Boolean = false
)
