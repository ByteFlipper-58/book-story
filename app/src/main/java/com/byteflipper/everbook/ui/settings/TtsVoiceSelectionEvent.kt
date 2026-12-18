/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.settings

import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.domain.tts.TtsVoiceFilters

sealed class TtsVoiceSelectionEvent {
    data object OnRefresh : TtsVoiceSelectionEvent()
    data object OnLoadMore : TtsVoiceSelectionEvent()
    data class OnChangeProvider(val providerId: TtsProviderId) : TtsVoiceSelectionEvent()
    data class OnChangeQuery(val query: String) : TtsVoiceSelectionEvent()
    data object OnShowFilters : TtsVoiceSelectionEvent()
    data object OnDismissFilters : TtsVoiceSelectionEvent()
    data class OnChangeDraftFilters(val filters: TtsVoiceFilters) : TtsVoiceSelectionEvent()
    data object OnApplyFilters : TtsVoiceSelectionEvent()
    data object OnResetFilters : TtsVoiceSelectionEvent()
    data class OnPreview(val voice: TtsVoice) : TtsVoiceSelectionEvent()
    data object OnStopPreview : TtsVoiceSelectionEvent()
    data object OnClearSelection : TtsVoiceSelectionEvent()
    data object OnDismissError : TtsVoiceSelectionEvent()
}
