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
import com.byteflipper.everbook.data.tts.FishAudioTtsProvider
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.ui.ButtonItem
import com.byteflipper.everbook.presentation.core.components.settings.ChipsWithTitle
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.main.MainModel

@Composable
fun TtsFishModelOption() {
    val mainModel = hiltViewModel<MainModel>()
    val state = mainModel.state.collectAsStateWithLifecycle()
    if (state.value.ttsProvider.uppercase() != TtsProviderId.FISH_AUDIO.name) return

    val selected = state.value.ttsFishModel.ifBlank { FishAudioTtsProvider.DEFAULT_MODEL }

    ChipsWithTitle(
        title = stringResource(id = R.string.tts_fish_model_option),
        scrollHorizontally = true,
        chips = listOf(
            ButtonItem(
                id = "s2.1-pro-free",
                title = stringResource(id = R.string.tts_fish_model_free),
                textStyle = MaterialTheme.typography.labelLarge,
                selected = selected == "s2.1-pro-free"
            ),
            ButtonItem(
                id = "s2.1-pro",
                title = stringResource(id = R.string.tts_fish_model_pro),
                textStyle = MaterialTheme.typography.labelLarge,
                selected = selected == "s2.1-pro"
            )
        ),
        onClick = {
            mainModel.onEvent(MainEvent.OnChangeTtsFishModel(it.id))
        }
    )
}
