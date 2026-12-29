/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.tts.voice_selection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.ui.settings.TtsVoiceSelectionState

@Composable
internal fun TtsVoiceSelectionList(
    state: TtsVoiceSelectionState,
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onPreview: (TtsVoice) -> Unit,
    onSelect: (TtsVoice) -> Unit,
    onClearSelection: () -> Unit
) {
    LazyColumnWithScrollbar(
        parentModifier = Modifier.fillMaxSize(),
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = adaptiveEdgeToEdgeContentPadding(
            top = topContentPadding,
            bottom = bottomContentPadding,
            includeBottomSafeInsets = false
        )
    ) {
        if (state.apiKeyMissing) {
            item {
                TtsVoiceNote(text = stringResource(id = R.string.tts_fish_api_key_required))
            }
            return@LazyColumnWithScrollbar
        }

        state.errorMessage?.let { error ->
            item {
                TtsVoiceError(error = com.byteflipper.everbook.presentation.core.util.localizedRuntimeMessage(error))
            }
        }

        item {
            TtsVoiceDefaultRow(
                providerId = state.providerId,
                selected = state.selectedVoiceId.isBlank(),
                onClick = onClearSelection
            )
        }

        if (state.isLoading && state.voices.isEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
        } else if (state.voices.isEmpty()) {
            item {
                val emptyRes = if (state.providerId == TtsProviderId.FISH_AUDIO) {
                    R.string.tts_voice_empty_library
                } else {
                    R.string.tts_voice_empty_system
                }
                TtsVoiceNote(text = stringResource(id = emptyRes))
            }
        } else {
            items(
                items = state.voices,
                key = { it.id }
            ) { voice ->
                TtsVoiceSelectionItemRow(
                    voice = voice,
                    selected = voice.id == state.selectedVoiceId,
                    previewing = voice.id == state.previewVoiceId,
                    onPreview = { onPreview(voice) },
                    onClick = { onSelect(voice) }
                )
            }
        }

        if (state.isLoadingMore) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun TtsVoiceDefaultRow(
    providerId: TtsProviderId,
    selected: Boolean,
    onClick: () -> Unit
) {
    val descRes = if (providerId == TtsProviderId.FISH_AUDIO) {
        R.string.tts_voice_default_desc
    } else {
        R.string.tts_voice_system_default_desc
    }
    TtsVoiceSelectionItemRow(
        title = stringResource(id = R.string.tts_voice_default),
        subtitle = stringResource(id = descRes),
        selected = selected,
        previewing = false,
        marked = false,
        coverUrl = null,
        onPreview = null,
        onClick = onClick
    )
}

@Composable
private fun TtsVoiceError(error: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        StyledText(
            text = error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        )
    }
}

@Composable
private fun TtsVoiceNote(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StyledText(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}
