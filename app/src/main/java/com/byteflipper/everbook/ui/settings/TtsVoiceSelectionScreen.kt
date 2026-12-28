/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.settings

import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.presentation.navigator.LocalNavigator
import com.byteflipper.everbook.presentation.settings.tts.voice_selection.TtsVoiceSelectionLayout
import kotlinx.parcelize.Parcelize

@Parcelize
object TtsVoiceSelectionScreen : Screen, Parcelable {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current
        TtsVoiceSelectionContent(onClose = { navigator.pop() })
    }
}

/**
 * Can also be hosted over the reader without removing its player from composition.
 */
@Composable
fun TtsVoiceSelectionContent(onClose: () -> Unit) {
    val voiceModel = hiltViewModel<TtsVoiceSelectionModel>()
    val state = voiceModel.state.collectAsStateWithLifecycle()
    val close = {
        voiceModel.onEvent(TtsVoiceSelectionEvent.OnStopPreview)
        onClose()
    }
    BackHandler(onBack = close)
    DisposableEffect(voiceModel) {
        onDispose { voiceModel.onEvent(TtsVoiceSelectionEvent.OnStopPreview) }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } },
        color = MaterialTheme.colorScheme.surface
    ) {
        TtsVoiceSelectionLayout(
            state = state.value,
            navigateBack = close,
            onRefresh = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnRefresh)
            },
            onLoadMore = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnLoadMore)
            },
            onChangeProvider = { providerId ->
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnChangeProvider(providerId))
            },
            onQueryChange = { query ->
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnChangeQuery(query))
            },
            onShowFilters = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnShowFilters)
            },
            onDismissFilters = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnDismissFilters)
            },
            onDraftFiltersChange = { filters ->
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnChangeDraftFilters(filters))
            },
            onApplyFilters = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnApplyFilters)
            },
            onResetFilters = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnResetFilters)
            },
            onPreview = { voice ->
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnPreview(voice))
            },
            onSelect = { voice ->
                voiceModel.markSelected(voice)
                close()
            },
            onClearSelection = {
                voiceModel.onEvent(TtsVoiceSelectionEvent.OnClearSelection)
                close()
            }
        )
    }
}
