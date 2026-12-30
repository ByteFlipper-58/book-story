/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.reader.tts.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategoryTitle
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.main.MainModel

@Composable
fun TtsFishApiKeyOption() {
    val mainModel = hiltViewModel<MainModel>()
    val state = mainModel.state.collectAsStateWithLifecycle()
    if (state.value.ttsProvider.uppercase() != TtsProviderId.FISH_AUDIO.name) return

    var draft by remember(state.value.ttsFishApiKey) { mutableStateOf(state.value.ttsFishApiKey) }

    var showHelp by rememberSaveable { mutableStateOf(false) }
    if (showHelp) {
        FishApiKeyHelpDialog(onDismiss = { showHelp = false })
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        SettingsSubcategoryTitle(
            title = stringResource(id = R.string.tts_fish_api_key_option),
            padding = 0.dp,
        )
        Text(
            text = stringResource(id = R.string.tts_fish_api_key_option_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            value = draft,
            onValueChange = { value ->
                draft = value
                mainModel.onEvent(MainEvent.OnChangeTtsFishApiKey(value.trim()))
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { showHelp = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_help_outline_24),
                        contentDescription = stringResource(R.string.tts_fish_api_key_help_title),
                    )
                }
            },
            placeholder = { Text(stringResource(id = R.string.tts_fish_api_key_placeholder)) },
        )
    }
}
