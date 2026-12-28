/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.byteflipper.everbook.presentation.navigator.NavigatorBackIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GuideDialog(
    title: String,
    onDismiss: () -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    bottomPadding: androidx.compose.ui.unit.Dp = 24.dp,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val compact = LocalConfiguration.current.screenHeightDp < 480
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(behavior.nestedScrollConnection),
            containerColor = colors.surface,
            floatingActionButtonPosition = FabPosition.Center,
            floatingActionButton = floatingActionButton,
            topBar = {
                if (compact) {
                    TopAppBar(
                        title = { StyledText(title) },
                        navigationIcon = { NavigatorBackIconButton(navigateBack = onDismiss) },
                    )
                } else
                    LargeTopAppBar(
                        title = { StyledText(title) },
                        navigationIcon = { NavigatorBackIconButton(navigateBack = onDismiss) },
                        scrollBehavior = behavior,
                        colors =
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.surface,
                                scrolledContainerColor = colors.surfaceContainer,
                            ),
                    )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun GuideRow(
    shape: androidx.compose.ui.graphics.Shape,
    icon: Int,
    title: Int,
    body: Int,
    content: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().padding(vertical = 1.dp),
        shape = shape,
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(painterResource(icon), null, Modifier.size(24.dp), colors.primary)
                StyledText(
                    stringResource(title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            stringResource(body).lines().forEach { GuideText(it) }
            content()
        }
    }
}

private val guideEmphasis = Regex("«[^»]+»|“[^”]+”")

@Composable
internal fun GuideText(text: String) {
    val colors = MaterialTheme.colorScheme
    val emphasis = SpanStyle(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    StyledText(
        text =
            buildAnnotatedString {
                append(text)
                guideEmphasis.findAll(text).forEach {
                    addStyle(emphasis, it.range.first, it.range.last + 1)
                }
            },
        style = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurfaceVariant),
    )
}
