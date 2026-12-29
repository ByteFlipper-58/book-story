/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.byteflipper.everbook.presentation.settings.tts.voice_selection

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveLargeTopAppBar
import com.byteflipper.everbook.presentation.core.components.top_bar.LocalTopBarPillContainerColor
import com.byteflipper.everbook.presentation.core.components.top_bar.TopBarActionIconButton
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
    ExpressiveLargeTopAppBar(
        title = {
            StyledText(text = stringResource(id = R.string.tts_voice_selection_title))
        },
        navigationIcon = {
            NavigatorBackIconButton(navigateBack = navigateBack)
        },
        actions = {
            val defaultPillContainer = LocalTopBarPillContainerColor.current
                ?: MaterialTheme.colorScheme.surfaceContainerHighest
            val hasActiveFilters = activeFilterCount > 0
            val filterContainerColor by animateColorAsState(
                targetValue = if (hasActiveFilters) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    defaultPillContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "TtsVoiceFilterPillContainer"
            )
            val filterContentColor by animateColorAsState(
                targetValue = if (hasActiveFilters) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "TtsVoiceFilterPillContent"
            )

            BadgedBox(
                badge = {
                    if (hasActiveFilters) {
                        Badge { StyledText(text = activeFilterCount.toString()) }
                    }
                }
            ) {
                TopBarActionIconButton(
                    icon = R.drawable.ic_filter_list_rounded_24px,
                    contentDescription = stringResource(id = R.string.tts_voice_filters_content_desc),
                    enabled = !apiKeyMissing,
                    containerColor = filterContainerColor,
                    contentColor = filterContentColor,
                    onClick = onOpenFilters
                )
            }
            TopBarActionIconButton(
                icon = R.drawable.ic_refresh_rounded_24px,
                contentDescription = stringResource(id = R.string.tts_voice_selection_refresh_content_desc),
                enabled = !apiKeyMissing && !isLoading,
                onClick = onRefresh
            )
        },
        scrollBehavior = scrollBehavior
    )
}
