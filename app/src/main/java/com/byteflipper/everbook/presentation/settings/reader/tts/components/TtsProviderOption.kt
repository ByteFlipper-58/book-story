/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.reader.tts.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.ui.ButtonItem
import com.byteflipper.everbook.presentation.core.components.settings.ChipsWithTitle
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.main.MainModel

@Composable
fun TtsProviderOption() {
    val mainModel = hiltViewModel<MainModel>()
    val state = mainModel.state.collectAsStateWithLifecycle()
    val selected = state.value.ttsProvider.uppercase().ifBlank { TtsProviderId.SYSTEM.name }

    ChipsWithTitle(
        title = stringResource(id = R.string.tts_provider_option),
        chips = listOf(
            ButtonItem(
                id = TtsProviderId.SYSTEM.name,
                title = stringResource(id = R.string.tts_provider_system),
                textStyle = MaterialTheme.typography.labelLarge,
                selected = selected == TtsProviderId.SYSTEM.name
            ),
            ButtonItem(
                id = TtsProviderId.FISH_AUDIO.name,
                title = stringResource(id = R.string.tts_provider_fish_audio),
                textStyle = MaterialTheme.typography.labelLarge,
                selected = selected == TtsProviderId.FISH_AUDIO.name
            )
        ),
        onClick = {
            mainModel.onEvent(MainEvent.OnChangeTtsProvider(it.id))
        }
    )
}
