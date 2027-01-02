/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.Tooltip
import com.byteflipper.everbook.presentation.core.util.noRippleClickable

internal object ReaderFloatingChromeDefaults {
    val MaxTopBarWidth = 680.dp
    val MaxDockWidth = 560.dp
    val DockCornerRadius = 28.dp
    val ShadowElevation = 6.dp
    val TonalElevation = 2.dp

    @Composable
    fun containerColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

    @Composable
    fun borderStroke(highlighted: Boolean = false): BorderStroke = BorderStroke(
        width = 1.dp,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        }
    )

    @Composable
    fun capsuleHeight(): Dp {
        val compactHeight = LocalConfiguration.current.screenHeightDp < 480
        return if (compactHeight) 46.dp else 52.dp
    }
}

/**
 * Floating 3-slot Material 3 Expressive reader top bar host:
 * safe top/horizontal insets, centered max-width row, standalone circular buttons flanking a
 * wide central title capsule.
 */
@Composable
internal fun ReaderFloatingTopBarRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val safeInsets = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeInsets)
            .padding(
                horizontal = 16.dp,
                vertical = if (compactHeight) 6.dp else 10.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = ReaderFloatingChromeDefaults.MaxTopBarWidth),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/**
 * Standalone circular floating button for reader top bars with M3 Expressive press morphing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReaderFloatingCircleButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disableOnClick: Boolean = false,
    highlighted: Boolean = false
) {
    val capsuleHeight = ReaderFloatingChromeDefaults.capsuleHeight()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var clickedOnce by remember { mutableStateOf(false) }

    val spatialDp = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val spatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 14.dp else capsuleHeight / 2f,
        animationSpec = spatialDp,
        label = "ReaderCircleButtonCorner"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spatialFloat,
        label = "ReaderCircleButtonScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            ReaderFloatingChromeDefaults.containerColor()
        },
        animationSpec = colorSpec,
        label = "ReaderCircleButtonContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "ReaderCircleButtonContent"
    )

    val effectiveEnabled = enabled && !(disableOnClick && clickedOnce)

    Tooltip(text = contentDescription, enabled = effectiveEnabled) {
        Surface(
            modifier = modifier
                .size(capsuleHeight)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .focusProperties { canFocus = false },
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor,
            contentColor = contentColor,
            tonalElevation = ReaderFloatingChromeDefaults.TonalElevation,
            shadowElevation = ReaderFloatingChromeDefaults.ShadowElevation,
            border = ReaderFloatingChromeDefaults.borderStroke(highlighted = highlighted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        enabled = effectiveEnabled,
                        role = Role.Button,
                        onClick = {
                            if (disableOnClick) clickedOnce = true
                            onClick()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = contentDescription,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Wide central title/chapter capsule for reader top bars with an integrated subtle chapter
 * progress indicator nestled along the bottom edge.
 */
@Composable
internal fun RowScope.ReaderFloatingTitleCapsule(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    chapterProgress: Float? = null
) {
    val capsuleHeight = ReaderFloatingChromeDefaults.capsuleHeight()
    val animatedProgress by animateFloatAsState(
        targetValue = (chapterProgress ?: 0f).coerceIn(0f, 1f),
        label = "ReaderChapterProgress"
    )

    Surface(
        modifier = modifier
            .weight(1f)
            .height(capsuleHeight),
        shape = CircleShape,
        color = ReaderFloatingChromeDefaults.containerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = ReaderFloatingChromeDefaults.TonalElevation,
        shadowElevation = ReaderFloatingChromeDefaults.ShadowElevation,
        border = ReaderFloatingChromeDefaults.borderStroke()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(enabled = enabled, onClick = onClick)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.Center
            ) {
                StyledText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StyledText(
                    text = subtitle,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1
                )
            }

            if (chapterProgress != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

/**
 * Floating bottom dock island shared by text Reader and PDF Reader.
 */
@Composable
internal fun ReaderDockSurface(
    bottomBarPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val safeInsets = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeInsets)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = (if (compactHeight) 6.dp else 10.dp) + bottomBarPadding
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = ReaderFloatingChromeDefaults.MaxDockWidth)
                .noRippleClickable(onClick = {}),
            shape = RoundedCornerShape(ReaderFloatingChromeDefaults.DockCornerRadius),
            color = ReaderFloatingChromeDefaults.containerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = ReaderFloatingChromeDefaults.TonalElevation,
            shadowElevation = ReaderFloatingChromeDefaults.ShadowElevation,
            border = ReaderFloatingChromeDefaults.borderStroke()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 14.dp,
                        vertical = if (compactHeight) 10.dp else 12.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )
        }
    }
}

/**
 * Expressive circular action button inside the floating reader bottom dock.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReaderDockActionButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
    iconContent: @Composable () -> Unit
) {
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = colorSpec,
        label = "ReaderDockBtnContainer"
    )
    val animatedContent by animateColorAsState(
        targetValue = contentColor,
        animationSpec = colorSpec,
        label = "ReaderDockBtnContent"
    )

    Tooltip(text = contentDescription, enabled = enabled) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(12.dp)
            ),
            modifier = modifier
                .size(size)
                .focusProperties { canFocus = false },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = animatedContainer,
                contentColor = animatedContent
            ),
            content = iconContent
        )
    }
}

/**
 * Soft non-interactive top gradient scrim tinted to the active reader page [scrimColor],
 * mirroring [com.byteflipper.everbook.presentation.core.components.top_bar.FloatingTopBarHost]
 * and [com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeTopScrim].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BoxScope.ReaderTopEdgeScrim(
    scrimColor: Color,
    topBarHeight: Dp,
    showTopBar: Boolean,
    modifier: Modifier = Modifier,
    minimumReadingHeight: Dp = 36.dp
) {
    val topSystemInset = WindowInsets.statusBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
        .asPaddingValues()
        .calculateTopPadding()
    val targetHeight = when {
        showTopBar -> maxOf(topBarHeight + 22.dp, topSystemInset + 24.dp, minimumReadingHeight)
        topSystemInset > 0.dp -> maxOf(topSystemInset + 22.dp, minimumReadingHeight)
        else -> minimumReadingHeight
    }
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "ReaderTopEdgeScrimHeight"
    )
    if (animatedHeight <= 1.dp) return

    Box(
        modifier = modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(animatedHeight)
            .background(
                Brush.verticalGradient(
                    0f to scrimColor.copy(alpha = 0.94f),
                    0.56f to scrimColor.copy(alpha = 0.64f),
                    0.84f to scrimColor.copy(alpha = 0.22f),
                    1f to Color.Transparent
                )
            )
    )
}

/**
 * Soft non-interactive bottom gradient scrim tinted to the active reader page [scrimColor],
 * mirroring the primary navigation screens' floating dock scrim so scrolling book text
 * remains visible behind the floating TTS mini-player and bottom dock while softening
 * cleanly into the bottom edge.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BoxScope.ReaderBottomEdgeScrim(
    scrimColor: Color,
    bottomChromeHeight: Dp,
    modifier: Modifier = Modifier,
    minimumReadingHeight: Dp = 40.dp
) {
    val navBarBottom = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
        .asPaddingValues()
        .calculateBottomPadding()
    val targetHeight = when {
        bottomChromeHeight > 0.dp -> maxOf(bottomChromeHeight + 20.dp, navBarBottom + 26.dp, minimumReadingHeight)
        navBarBottom > 0.dp -> maxOf(navBarBottom + 24.dp, minimumReadingHeight)
        else -> minimumReadingHeight
    }
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "ReaderBottomEdgeScrimHeight"
    )
    if (animatedHeight <= 1.dp) return

    Box(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(animatedHeight)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.36f to scrimColor.copy(alpha = 0.24f),
                    0.72f to scrimColor.copy(alpha = 0.68f),
                    1f to scrimColor.copy(alpha = 0.94f)
                )
            )
    )
}
