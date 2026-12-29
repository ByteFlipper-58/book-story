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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.presentation.core.util.LocalActivity
import kotlinx.coroutines.flow.receiveAsFlow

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
    var tabletBottomChromeHeightPx by remember { mutableIntStateOf(0) }
    var navRailWidthPx by remember { mutableIntStateOf(0) }

    val collapsedBottom = if (tabletUI) 0.dp else with(density) { navBarHeightPx.toDp() }
    val floatingBottomInset = with(density) {
        if (tabletUI) tabletBottomChromeHeightPx.toDp() else bottomChromeHeightPx.toDp()
    }
    val floatingStartInset = if (tabletUI) with(density) { navRailWidthPx.toDp() } else 0.dp

    val showNavigatorBottomSheet = navigatorBottomSheetChannel
        .receiveAsFlow()
        .collectAsStateWithLifecycle(false)

    if (showNavigatorBottomSheet.value) {
        NavigatorBottomSheet()
    }

    val scrimSurface = MaterialTheme.colorScheme.surface

    CompositionLocalProvider(
        LocalFloatingNavStartInset provides floatingStartInset,
        LocalFloatingNavBottomInset provides floatingBottomInset,
        LocalFloatingNavEnabled provides !tabletUI
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimSurface)
        ) {
            if (tabletUI) {
                val railClearedStartInsets = WindowInsets.navigationBars
                    .only(WindowInsetsSides.Start)
                    .union(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                val endEdgeInsets = WindowInsets.navigationBars
                    .only(WindowInsetsSides.End)
                    .union(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                val bottomNavInsets = WindowInsets.navigationBars
                    .only(WindowInsetsSides.Bottom)

                // Full edge-to-edge content on Start & Bottom so scrolling lists and pager swipes
                // glide smoothly behind the side floating rail and bottom gradient scrim.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(endEdgeInsets)
                        .consumeWindowInsets(railClearedStartInsets)
                        .consumeWindowInsets(bottomNavInsets)
                ) {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = transitionSpec,
                        content = { content(it) }
                    )
                }

                // Soft non-interactive bottom gradient scrim matching portrait & top scrim.
                val bottomScrimHeight = maxOf(floatingBottomInset + 28.dp, 48.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(bottomScrimHeight)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.35f to scrimSurface.copy(alpha = 0.28f),
                                0.72f to scrimSurface.copy(alpha = 0.72f),
                                1f to scrimSurface.copy(alpha = 0.94f)
                            )
                        )
                )

                // Soft non-interactive start-edge gradient scrim behind the floating NavigationRail.
                if (floatingStartInset > 0.dp) {
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    val railScrimBrush = if (isRtl) {
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.28f to scrimSurface.copy(alpha = 0.36f),
                            0.62f to scrimSurface.copy(alpha = 0.74f),
                            1f to scrimSurface.copy(alpha = 0.94f)
                        )
                    } else {
                        Brush.horizontalGradient(
                            0f to scrimSurface.copy(alpha = 0.94f),
                            0.38f to scrimSurface.copy(alpha = 0.74f),
                            0.72f to scrimSurface.copy(alpha = 0.36f),
                            1f to Color.Transparent
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .width(floatingStartInset + 14.dp)
                            .background(railScrimBrush)
                    )
                }

                // Overlaid bottom chrome (playback bar + bottom gesture bar height measurement).
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = floatingStartInset)
                        .windowInsetsPadding(endEdgeInsets)
                        .onSizeChanged { tabletBottomChromeHeightPx = it.height },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    playbackBar()
                    Box(modifier = Modifier.windowInsetsPadding(bottomNavInsets))
                }

                // Overlaid floating vertical NavigationRail capsule.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .onSizeChanged { navRailWidthPx = it.width }
                ) {
                    navigationRail()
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
