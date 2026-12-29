/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.byteflipper.everbook.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ImportDialog(
    title: String,
    action: String,
    onDismiss: () -> Unit,
    onAction: () -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
    canClose: Boolean = true,
    showClose: Boolean = true,
    secondaryAction: @Composable () -> Unit = {},
    content: @Composable (bottomInset: Dp) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        MaterialExpressiveTheme(
            colorScheme = MaterialTheme.colorScheme,
            motionScheme = MaterialTheme.motionScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            val colors = MaterialTheme.colorScheme
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = colors.surface,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                subtitle?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            if (showClose)
                                FilledTonalIconButton(
                                    onClick = onDismiss,
                                    enabled = canClose,
                                    modifier = Modifier.padding(start = 8.dp),
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_close_rounded_24px),
                                        stringResource(R.string.close),
                                    )
                                }
                        },
                    )
                },
                bottomBar = {
                    Box(
                        Modifier.fillMaxWidth().navigationBarsPadding().displayCutoutPadding(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Button(
                                onClick = onAction,
                                enabled = enabled,
                                shapes = ButtonDefaults.shapes(),
                                elevation = ButtonDefaults.elevatedButtonElevation(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_check_rounded_24px), null)
                                Spacer(Modifier.width(10.dp))
                                Text(action, style = MaterialTheme.typography.titleMedium)
                            }
                            secondaryAction()
                        }
                    }
                },
            ) { padding ->
                val bottom = padding.calculateBottomPadding()
                val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
                Box(
                    Modifier.fillMaxSize()
                        .padding(
                            start = padding.calculateStartPadding(direction),
                            end = padding.calculateEndPadding(direction),
                            top = padding.calculateTopPadding(),
                        ),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) { content(bottom) }
                }
            }
        }
    }
}

@Composable
internal fun ImportSecondaryAction(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilledTonalButton(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        onClick = onClick,
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.secondaryContainer.copy(alpha = 0.76f),
                contentColor = colors.onSecondaryContainer,
            ),
    ) {
        Text(label)
    }
}
