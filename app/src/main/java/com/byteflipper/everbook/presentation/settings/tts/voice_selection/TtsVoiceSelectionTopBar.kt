/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.byteflipper.everbook.presentation.settings.tts.voice_selection

import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.IconButton
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.navigator.NavigatorBackIconButton

@Composable
internal fun TtsVoiceSelectionTopBar(
    isLoading: Boolean,
    apiKeyMissing: Boolean,
    activeFilterCount: Int,
    scrollBehavior: TopAppBarScrollBehavior,
    navigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFilters: () -> Unit
) {
    LargeTopAppBar(
        title = {
            StyledText(text = stringResource(id = R.string.tts_voice_selection_title))
        },
        navigationIcon = {
            NavigatorBackIconButton(navigateBack = navigateBack)
        },
        actions = {
            BadgedBox(
                badge = {
                    if (activeFilterCount > 0) {
                        Badge { StyledText(text = activeFilterCount.toString()) }
                    }
                }
            ) {
                IconButton(
                    icon = R.drawable.ic_filter_list_rounded_24px,
                    contentDescription = R.string.tts_voice_filters_content_desc,
                    disableOnClick = false,
                    enabled = !apiKeyMissing,
                    onClick = onOpenFilters
                )
            }
            IconButton(
                icon = R.drawable.ic_refresh_rounded_24px,
                contentDescription = R.string.tts_voice_selection_refresh_content_desc,
                disableOnClick = false,
                enabled = !apiKeyMissing && !isLoading,
                onClick = onRefresh
            )
        },
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    )
}
