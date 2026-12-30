/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.start
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.settings.components.LocalSettingsCardContainerColor

@Composable
fun StartSettingsScaffold(
    currentPage: Int,
    nextEnabled: Boolean = true,
    navigateForward: () -> Unit,
    content: @Composable () -> Unit
) {
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            StartSettingsBottomBar(
                navigateForward = navigateForward,
                enabled = nextEnabled
            )
        }
    ) { paddingValues ->
        val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = paddingValues)
        val iconSize = if (compactHeight) 40.dp else 64.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = edgeStart + 18.dp,
                    top = statusBarTop + if (compactHeight) 8.dp else 24.dp,
                    end = edgeEnd + 18.dp,
                    bottom = paddingValues.calculateBottomPadding()
                )
        ) {
            when (currentPage) {
                4 -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_policy_rounded_24px),
                        contentDescription = stringResource(id = R.string.privacy_policy_icon_content_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(iconSize)
                    )
                    Spacer(modifier = Modifier.height(if (compactHeight) 6.dp else 12.dp))
                    StyledText(
                        text = stringResource(id = R.string.start_privacy_policy_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Spacer(modifier = Modifier.height(if (compactHeight) 4.dp else 8.dp))
                    StyledText(
                        text = stringResource(id = R.string.start_privacy_policy_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                5 -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications_rounded_24px),
                        contentDescription = stringResource(id = R.string.start_permissions_notifications),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(iconSize)
                    )
                    Spacer(modifier = Modifier.height(if (compactHeight) 6.dp else 12.dp))
                    StyledText(
                        text = stringResource(id = R.string.start_permissions_notifications),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
                else -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_golf_course_rounded_24px),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(iconSize)
                    )
                    Spacer(modifier = Modifier.height(if (compactHeight) 6.dp else 12.dp))
                    StyledText(
                        text = stringResource(id = R.string.start_welcome),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Spacer(modifier = Modifier.height(if (compactHeight) 4.dp else 8.dp))
                    StyledText(
                        text = stringResource(id = R.string.start_welcome_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(if (compactHeight) 10.dp else 18.dp))

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                CompositionLocalProvider(
                    LocalSettingsCardContainerColor provides MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    content()
                }
            }
        }
    }
}