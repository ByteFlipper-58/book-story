/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Maximum readable content width applied only on large tablets (`>= 900dp` wide and `>= 600dp` tall)
 * so landscape phones keep full balanced width while large tablets stay comfortable to read.
 */
private val SecondaryScreenMaxWidth = 880.dp

/**
 * Top bar height published by [EdgeToEdgeContentBox] so full-bleed scrollbars start cleanly
 * below the collapsing/pinned top app bar while list items scroll smoothly behind it.
 */
val LocalEdgeToEdgeTopInset = compositionLocalOf { 0.dp }

/**
 * Horizontal safe window insets combining system navigation bars (for 3-button landscape nav)
 * and display cutouts (camera punch-holes or notches on left/right edges in landscape).
 */
@Composable
fun horizontalEdgeToEdgeInsets(): WindowInsets =
    WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)

/**
 * Bottom safe window insets for full-bleed scrollable screens, optionally including the IME.
 */
@Composable
fun bottomEdgeToEdgeInsets(includeIme: Boolean = false): WindowInsets {
    val base = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    return if (includeIme) {
        base.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)
    } else {
        base.only(WindowInsetsSides.Bottom)
    }
}

@Composable
private fun currentWindowSizeDp(): Pair<Dp, Dp> {
    val density = LocalDensity.current
    val containerSize = LocalWindowInfo.current.containerSize
    val config = LocalConfiguration.current
    val width = if (containerSize.width > 0) {
        with(density) { containerSize.width.toDp() }
    } else {
        config.screenWidthDp.dp
    }
    val height = if (containerSize.height > 0) {
        with(density) { containerSize.height.toDp() }
    } else {
        config.screenHeightDp.dp
    }
    return width to height
}

/**
 * Computes balanced horizontal edge insets (Start, End):
 * - On wide landscape phones & tablets (`width >= 600dp`), mirrors `maxOf(safeStart, safeEnd)`
 *   so a single-sided camera punch-hole never makes left/right spacing lopsided.
 * - On large tablets (`width >= 900dp && height >= 600dp`), gently centers content at
 *   [SecondaryScreenMaxWidth] while keeping touch scrolling and backgrounds full-bleed.
 * - On compact landscape phones (`height < 600dp`), never squeezes content with artificial margins.
 */
@Composable
fun adaptiveHorizontalEdgePadding(
    scaffoldPadding: PaddingValues = PaddingValues(0.dp)
): Pair<Dp, Dp> {
    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafe = horizontalEdgeToEdgeInsets().asPaddingValues()
    val rawStart = maxOf(
        scaffoldPadding.calculateStartPadding(layoutDirection),
        horizontalSafe.calculateStartPadding(layoutDirection)
    )
    val rawEnd = maxOf(
        scaffoldPadding.calculateEndPadding(layoutDirection),
        horizontalSafe.calculateEndPadding(layoutDirection)
    )
    val (windowWidth, windowHeight) = currentWindowSizeDp()
    val isWide = windowWidth >= 600.dp
    val isLargeTablet = windowWidth >= 900.dp && windowHeight >= 600.dp

    val safeStart = if (isWide) maxOf(rawStart, rawEnd) else rawStart
    val safeEnd = if (isWide) maxOf(rawStart, rawEnd) else rawEnd

    val centeringInset = if (isLargeTablet) {
        val availableWidth = (windowWidth - safeStart - safeEnd).coerceAtLeast(0.dp)
        ((availableWidth - SecondaryScreenMaxWidth) / 2f).coerceAtLeast(0.dp)
    } else {
        0.dp
    }

    return (safeStart + centeringInset) to (safeEnd + centeringInset)
}

/**
 * Top bar [WindowInsets] matching [adaptiveHorizontalEdgePadding]: status bar on top, and
 * symmetric landscape display-cutout / 3-button nav-bar horizontal insets so navigation and
 * action buttons sit symmetrically and align cleanly with the content column below.
 */
@Composable
fun topBarEdgeToEdgeInsets(): WindowInsets {
    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafe = horizontalEdgeToEdgeInsets().asPaddingValues()
    val rawStart = horizontalSafe.calculateStartPadding(layoutDirection)
    val rawEnd = horizontalSafe.calculateEndPadding(layoutDirection)
    val (windowWidth, _) = currentWindowSizeDp()
    val isWide = windowWidth >= 600.dp
    val topSafe = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)

    return if (isWide) {
        val symmetric = maxOf(rawStart, rawEnd)
        topSafe.union(WindowInsets(left = symmetric, right = symmetric))
    } else {
        topSafe.union(horizontalEdgeToEdgeInsets())
    }
}

/**
 * Computes full-bleed edge-to-edge [PaddingValues] for scrollable secondary screens:
 * - Includes [scaffoldPadding] top height so full-bleed lists start right below the
 *   top app bar and glide smoothly behind it into [EdgeToEdgeTopScrim]
 * - Clears landscape display cutouts and 3-button side navigation bars symmetrically
 * - Gently centers content on large tablets (`>= 900dp × 600dp`) without squishing landscape phones
 * - Clears the bottom system navigation bar (and optional IME) plus any [scaffoldPadding] bottom
 */
@Composable
fun adaptiveEdgeToEdgeContentPadding(
    scaffoldPadding: PaddingValues = PaddingValues(0.dp),
    start: Dp = 0.dp,
    top: Dp = 0.dp,
    end: Dp = 0.dp,
    bottom: Dp = 0.dp,
    includeBottomSafeInsets: Boolean = true,
    includeIme: Boolean = false
): PaddingValues {
    val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = scaffoldPadding)
    val safeBottom = if (includeBottomSafeInsets) {
        val bottomSafe = bottomEdgeToEdgeInsets(includeIme = includeIme).asPaddingValues()
        maxOf(
            scaffoldPadding.calculateBottomPadding(),
            bottomSafe.calculateBottomPadding()
        )
    } else {
        scaffoldPadding.calculateBottomPadding()
    }

    return PaddingValues(
        start = edgeStart + start,
        top = scaffoldPadding.calculateTopPadding() + top,
        end = edgeEnd + end,
        bottom = safeBottom + bottom
    )
}

/**
 * Soft non-interactive top gradient scrim rendered behind transparent secondary top app bars
 * so scrolled items dissolve smoothly underneath the header (mirroring primary screens).
 */
@Composable
fun BoxScope.EdgeToEdgeTopScrim(
    topBarHeight: Dp,
    modifier: Modifier = Modifier,
    scrimColor: Color = MaterialTheme.colorScheme.surface,
    alpha: Float = 1f
) {
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (topBarHeight <= 0.dp || clampedAlpha <= 0.01f) return

    Box(
        modifier = modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(topBarHeight + 24.dp)
            .background(
                Brush.verticalGradient(
                    0f to scrimColor.copy(alpha = 0.96f * clampedAlpha),
                    0.64f to scrimColor.copy(alpha = 0.86f * clampedAlpha),
                    0.85f to scrimColor.copy(alpha = 0.34f * clampedAlpha),
                    1f to Color.Transparent
                )
            )
    )
}

/**
 * Soft non-interactive bottom gradient scrim over the system gesture / navigation bar
 * matching the primary screens' edge-to-edge aesthetic across portrait, landscape, and tablets.
 */
@Composable
fun BoxScope.EdgeToEdgeBottomScrim(
    modifier: Modifier = Modifier,
    scrimColor: Color = MaterialTheme.colorScheme.surface,
    minHeight: Dp = 0.dp
) {
    val navBarBottom = bottomEdgeToEdgeInsets(includeIme = false)
        .asPaddingValues()
        .calculateBottomPadding()
    val scrimHeight = maxOf(navBarBottom + 26.dp, 40.dp, minHeight)
    if (scrimHeight <= 0.dp) return

    Box(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(scrimHeight)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.35f to scrimColor.copy(alpha = 0.28f),
                    0.72f to scrimColor.copy(alpha = 0.72f),
                    1f to scrimColor.copy(alpha = 0.94f)
                )
            )
    )
}

/**
 * Full-bleed content wrapper for secondary screens with a transparent top app bar.
 *
 * Content fills 100% of the viewport behind both top and bottom system areas, while
 * [EdgeToEdgeTopScrim] and [EdgeToEdgeBottomScrim] provide smooth vertical fade transitions
 * behind the overlaid top bar and bottom system edge.
 */
@Composable
fun EdgeToEdgeContentBox(
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    showTopScrim: Boolean = true,
    showBottomScrim: Boolean = true,
    bottomScrimColor: Color = MaterialTheme.colorScheme.surface,
    topScrimAlpha: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val topInset = paddingValues.calculateTopPadding()
    CompositionLocalProvider(LocalEdgeToEdgeTopInset provides topInset) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
            if (showTopScrim) {
                EdgeToEdgeTopScrim(
                    topBarHeight = topInset,
                    alpha = topScrimAlpha
                )
            }
            if (showBottomScrim) {
                EdgeToEdgeBottomScrim(
                    scrimColor = bottomScrimColor
                )
            }
        }
    }
}
