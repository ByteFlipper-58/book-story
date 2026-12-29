/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.navigator

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.receiveAsFlow
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.presentation.core.util.LocalActivity

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun NavigatorTabs(
    currentTab: Screen,
    transitionSpec: AnimatedContentTransitionScope<Screen>.() -> ContentTransform,
    navigationBar: @Composable () -> Unit,
    navigationRail: @Composable () -> Unit,
    playbackBar: @Composable () -> Unit = {},
    overlay: @Composable (collapsedBottom: Dp) -> Unit = {},
    content: @Composable (Screen) -> Unit
) {
    val windowClass = calculateWindowSizeClass(activity = LocalActivity.current)
    val tabletUI = remember(windowClass) {
        windowClass.widthSizeClass != WindowWidthSizeClass.Compact
    }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var navBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomChromeHeightPx by remember { mutableIntStateOf(0) }
    val collapsedBottom = if (tabletUI) 0.dp else with(density) { navBarHeightPx.toDp() }
    val floatingBottomInset = if (tabletUI) 0.dp else with(density) { bottomChromeHeightPx.toDp() }
    val showNavigatorBottomSheet = navigatorBottomSheetChannel
        .receiveAsFlow()
        .collectAsStateWithLifecycle(false)

    if (showNavigatorBottomSheet.value) {
        NavigatorBottomSheet()
    }

    CompositionLocalProvider(
        LocalFloatingNavBottomInset provides floatingBottomInset,
        LocalFloatingNavEnabled provides !tabletUI
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            if (tabletUI) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) { paddingValues ->
                    Row(modifier = Modifier.fillMaxSize()) {
                        navigationRail()

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(
                                    end = paddingValues.calculateEndPadding(layoutDirection),
                                    bottom = paddingValues.calculateBottomPadding(),
                                    start = paddingValues.calculateStartPadding(layoutDirection)
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = transitionSpec,
                                    content = { content(it) }
                                )
                            }
                            playbackBar()
                        }
                    }
                }
            } else {
                // Full edge-to-edge tab content; scrolling lists read LocalFloatingNavBottomInset
                // so the final items clear the floating dock while content scrolls smoothly behind it.
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = transitionSpec,
                        content = { content(it) }
                    )
                }

                // Soft non-interactive bottom gradient scrim for readability behind the floating capsule.
                val scrimSurface = MaterialTheme.colorScheme.surface
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(floatingBottomInset + 20.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to scrimSurface.copy(alpha = 0.65f),
                                1f to scrimSurface.copy(alpha = 0.94f)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { bottomChromeHeightPx = it.height },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    playbackBar()
                    Box(modifier = Modifier.onSizeChanged { navBarHeightPx = it.height }) {
                        navigationBar()
                    }
                }
            }

            overlay(collapsedBottom)
        }
    }
}
