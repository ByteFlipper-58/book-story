/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.util.noRippleClickable
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val AUTO_SCROLL_MIN_SPEED = 1.0f
private const val AUTO_SCROLL_MAX_SPEED = 10.0f
private const val AUTO_SCROLL_STEP = 0.5f

internal val AutoScrollPanelShadowPadding = 14.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReaderAutoScrollPanel(
    bookId: Int,
    isAutoScrolling: Boolean,
    autoScrollSpeed: Float,
    isAutoScrollPaused: Boolean,
    autoScrollChipAlignment: String,
    autoScrollChipOpacityEnabled: Boolean,
    autoScrollChipOpacity: Int,
    autoScrollChipPlayPause: Boolean,
    onChangeAutoScrollSpeed: (Float) -> Unit,
    onToggleAutoScrollPaused: () -> Unit,
    onStopAutoScrolling: () -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var isPanelCollapsed by rememberSaveable(bookId) { mutableStateOf(false) }
    var wasAutoScrolling by rememberSaveable(bookId) { mutableStateOf(isAutoScrolling) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val safeHorizontalInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)

    LaunchedEffect(isAutoScrolling) {
        if (!wasAutoScrolling && isAutoScrolling) {
            isPanelCollapsed = false
            lastInteractionTime = System.currentTimeMillis()
        }
        wasAutoScrolling = isAutoScrolling
    }

    LaunchedEffect(isAutoScrolling, isPanelCollapsed, lastInteractionTime) {
        if (isAutoScrolling && !isPanelCollapsed) {
            delay(3500)
            isPanelCollapsed = true
        }
    }

    val expandProgress by animateFloatAsState(
        targetValue = if (isPanelCollapsed) 0f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 380f
        ),
        label = "AutoScrollExpandProgress"
    )
    val clampedProgress = expandProgress.coerceIn(0f, 1f)
    val panelCorner = lerp(
        start = 22.dp,
        stop = ReaderFloatingChromeDefaults.DockCornerRadius,
        fraction = clampedProgress
    )

    val targetAlpha = if (isPanelCollapsed && autoScrollChipOpacityEnabled) {
        (autoScrollChipOpacity / 100f).coerceIn(0.10f, 1f)
    } else {
        1f
    }
    val panelAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = if (isPanelCollapsed) {
            tween(durationMillis = 280, delayMillis = 240)
        } else {
            tween(durationMillis = 140)
        },
        label = "AutoScrollPanelAlpha"
    )

    val effectiveShadowElevation = ReaderFloatingChromeDefaults.ShadowElevation *
        ((panelAlpha - 0.65f) / 0.35f).coerceIn(0f, 1f)

    val borderColor by animateColorAsState(
        targetValue = if (isAutoScrollPaused) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "AutoScrollPanelBorder"
    )

    val chipAnchor = when (autoScrollChipAlignment) {
        "BOTTOM_LEFT" -> 0f
        "BOTTOM_CENTER" -> 0.5f
        else -> 1f
    }

    val currentSpeed by rememberUpdatedState(autoScrollSpeed)
    val latestOnChangeSpeed by rememberUpdatedState(onChangeAutoScrollSpeed)
    val latestOnTogglePause by rememberUpdatedState(onToggleAutoScrollPaused)
    val latestOnStop by rememberUpdatedState(onStopAutoScrolling)
    val latestOnHeightChanged by rememberUpdatedState(onHeightChanged)

    val updateSpeedWithHaptic = remember(haptic) {
        { candidate: Float ->
            val clamped = ((candidate.coerceIn(AUTO_SCROLL_MIN_SPEED, AUTO_SCROLL_MAX_SPEED) * 2f)
                .roundToInt() / 2f)
            if (abs(clamped - currentSpeed) >= 0.01f) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestOnChangeSpeed(clamped)
            }
            lastInteractionTime = System.currentTimeMillis()
        }
    }
    val onExpand = remember {
        {
            isPanelCollapsed = false
            lastInteractionTime = System.currentTimeMillis()
        }
    }
    val onTogglePauseFromPill = remember(haptic) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnTogglePause()
        }
    }
    val onTogglePauseFromDock = remember(haptic) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            lastInteractionTime = System.currentTimeMillis()
            latestOnTogglePause()
        }
    }
    val onStopFromDock = remember(haptic) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            latestOnStop()
        }
    }
    val onStepSpeed = remember(updateSpeedWithHaptic) {
        { delta: Float ->
            updateSpeedWithHaptic(currentSpeed + delta)
        }
    }

    var pillHeightPx by remember { mutableIntStateOf(0) }
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val targetPanelHeightPx = if (isPanelCollapsed) pillHeightPx else dockHeightPx
    LaunchedEffect(targetPanelHeightPx) {
        if (targetPanelHeightPx > 0) {
            latestOnHeightChanged(targetPanelHeightPx)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeHorizontalInsets)
            .graphicsLayer { alpha = panelAlpha }
            .padding(
                horizontal = 16.dp,
                vertical = AutoScrollPanelShadowPadding
            )
    ) {
        val maxAvailableWidthPx = constraints.maxWidth.coerceAtLeast(1)
        val targetDockWidthPx = minOf(
            maxAvailableWidthPx,
            with(density) { ReaderFloatingChromeDefaults.MaxDockWidth.roundToPx() }
        ).coerceAtLeast(1)
        val extraWidthPx = (maxAvailableWidthPx - targetDockWidthPx).coerceAtLeast(0)

        Layout(
            content = {
                Surface(
                    shape = RoundedCornerShape(panelCorner),
                    color = ReaderFloatingChromeDefaults.containerColor(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = ReaderFloatingChromeDefaults.TonalElevation,
                    shadowElevation = effectiveShadowElevation,
                    border = BorderStroke(width = 1.dp, color = borderColor)
                ) {
                    AutoScrollMorphContentLayout(
                        progress = clampedProgress,
                        chipAnchor = chipAnchor,
                        targetDockWidthPx = targetDockWidthPx,
                        pill = {
                            Box(
                                modifier = Modifier.onSizeChanged {
                                    if (it.height != pillHeightPx) pillHeightPx = it.height
                                }
                            ) {
                                CollapsedAutoScrollPill(
                                    autoScrollSpeed = autoScrollSpeed,
                                    isAutoScrollPaused = isAutoScrollPaused,
                                    showPlayPause = autoScrollChipPlayPause,
                                    enabled = isPanelCollapsed,
                                    onExpand = onExpand,
                                    onTogglePause = onTogglePauseFromPill
                                )
                            }
                        },
                        dock = {
                            Box(
                                modifier = Modifier.onSizeChanged {
                                    if (it.height != dockHeightPx) dockHeightPx = it.height
                                }
                            ) {
                                ExpandedAutoScrollDock(
                                    autoScrollSpeed = autoScrollSpeed,
                                    isAutoScrollPaused = isAutoScrollPaused,
                                    compactHeight = compactHeight,
                                    onInteract = onExpand,
                                    onStepSpeed = onStepSpeed,
                                    onSetSpeed = updateSpeedWithHaptic,
                                    onTogglePause = onTogglePauseFromDock,
                                    onStop = onStopFromDock
                                )
                            }
                        }
                    )
                }
            }
        ) { measurables, outerConstraints ->
            val surfacePlaceable = measurables[0].measure(
                outerConstraints.copy(minWidth = 0, minHeight = 0)
            )
            val x = (
                extraWidthPx * lerp(chipAnchor, 0.5f, clampedProgress) +
                    (targetDockWidthPx - surfacePlaceable.width) * chipAnchor
                ).roundToInt()
                .coerceIn(0, (maxAvailableWidthPx - surfacePlaceable.width).coerceAtLeast(0))

            layout(maxAvailableWidthPx, surfacePlaceable.height) {
                surfacePlaceable.placeRelative(x = x, y = 0)
            }
        }
    }
}

@Composable
private fun AutoScrollMorphContentLayout(
    progress: Float,
    chipAnchor: Float,
    targetDockWidthPx: Int,
    pill: @Composable () -> Unit,
    dock: @Composable () -> Unit
) {
    Layout(
        content = {
            pill()
            dock()
        }
    ) { measurables, constraints ->
        val safeDockWidth = targetDockWidthPx.coerceAtMost(constraints.maxWidth).coerceAtLeast(1)
        val pillPlaceable = measurables[0].measure(
            constraints.copy(minWidth = 0, maxWidth = safeDockWidth, minHeight = 0)
        )
        val dockPlaceable = measurables[1].measure(
            Constraints(
                minWidth = safeDockWidth,
                maxWidth = safeDockWidth,
                minHeight = 0,
                maxHeight = constraints.maxHeight
            )
        )

        val width = lerp(pillPlaceable.width, dockPlaceable.width, progress).coerceAtLeast(1)
        val height = lerp(pillPlaceable.height, dockPlaceable.height, progress).coerceAtLeast(1)

        val pillAlpha = (1f - progress / 0.34f).coerceIn(0f, 1f)
        val dockAlpha = ((progress - 0.24f) / 0.56f).coerceIn(0f, 1f)

        layout(width, height) {
            if (pillAlpha > 0.001f) {
                val pillX = ((width - pillPlaceable.width) * chipAnchor).roundToInt()
                val pillY = height - pillPlaceable.height
                if (pillAlpha >= 0.999f) {
                    pillPlaceable.placeRelative(pillX, pillY)
                } else {
                    pillPlaceable.placeRelativeWithLayer(pillX, pillY) {
                        alpha = pillAlpha
                        val scale = lerp(0.92f, 1f, pillAlpha)
                        scaleX = scale
                        scaleY = scale
                    }
                }
            }

            if (dockAlpha > 0.001f) {
                val dockX = ((width - dockPlaceable.width) * chipAnchor).roundToInt()
                if (dockAlpha >= 0.999f) {
                    dockPlaceable.placeRelative(dockX, 0)
                } else {
                    dockPlaceable.placeRelativeWithLayer(dockX, 0) {
                        alpha = dockAlpha
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollapsedAutoScrollPill(
    autoScrollSpeed: Float,
    isAutoScrollPaused: Boolean,
    showPlayPause: Boolean,
    enabled: Boolean,
    onExpand: () -> Unit,
    onTogglePause: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onExpand
            )
            .padding(
                start = if (showPlayPause) 6.dp else 14.dp,
                end = 14.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showPlayPause) {
            AutoScrollMorphIconButton(
                icon = if (isAutoScrollPaused) {
                    R.drawable.ic_play_arrow_rounded_24px
                } else {
                    R.drawable.ic_pause_rounded_24px
                },
                contentDescription = stringResource(
                    id = if (isAutoScrollPaused) R.string.tts_resume_button else R.string.tts_pause_button
                ),
                active = isAutoScrollPaused,
                size = 32.dp,
                iconSize = 18.dp,
                enabled = enabled,
                onClick = onTogglePause
            )
        }

        Icon(
            painter = painterResource(id = R.drawable.ic_speed),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )

        Text(
            text = formatAutoScrollSpeed(autoScrollSpeed),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedAutoScrollDock(
    autoScrollSpeed: Float,
    isAutoScrollPaused: Boolean,
    compactHeight: Boolean,
    onInteract: () -> Unit,
    onStepSpeed: (Float) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .noRippleClickable(onClick = onInteract)
            .padding(
                horizontal = 16.dp,
                vertical = if (compactHeight) 10.dp else 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 8.dp else 10.dp)
    ) {
        // Header row: title + tabular speed badge + morphing pause/play + stop
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_speed),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.auto_scroll_reader_settings),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compactHeight) {
                    Text(
                        text = stringResource(id = R.string.auto_scroll_tap_to_stop),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = formatAutoScrollSpeed(autoScrollSpeed),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            AutoScrollMorphIconButton(
                icon = if (isAutoScrollPaused) {
                    R.drawable.ic_play_arrow_rounded_24px
                } else {
                    R.drawable.ic_pause_rounded_24px
                },
                contentDescription = stringResource(
                    id = if (isAutoScrollPaused) R.string.tts_resume_button else R.string.tts_pause_button
                ),
                active = !isAutoScrollPaused,
                size = 36.dp,
                iconSize = 20.dp,
                onClick = onTogglePause
            )

            AutoScrollMorphIconButton(
                icon = R.drawable.ic_close_rounded_24px,
                contentDescription = stringResource(id = R.string.tts_stop_button),
                active = false,
                size = 36.dp,
                iconSize = 19.dp,
                onClick = onStop
            )
        }

        // Expressive stepped speed slider with - / + fine controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutoScrollMorphIconButton(
                icon = R.drawable.ic_remove_rounded_24px,
                contentDescription = "-",
                active = false,
                enabled = autoScrollSpeed > AUTO_SCROLL_MIN_SPEED,
                size = 34.dp,
                iconSize = 18.dp,
                onClick = { onStepSpeed(-AUTO_SCROLL_STEP) }
            )

            ExpressiveAutoScrollSpeedBar(
                speed = autoScrollSpeed,
                onChangeSpeed = onSetSpeed,
                modifier = Modifier.weight(1f)
            )

            AutoScrollMorphIconButton(
                icon = R.drawable.ic_add_rounded_24px,
                contentDescription = "+",
                active = false,
                enabled = autoScrollSpeed < AUTO_SCROLL_MAX_SPEED,
                size = 34.dp,
                iconSize = 18.dp,
                onClick = { onStepSpeed(AUTO_SCROLL_STEP) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveAutoScrollSpeedBar(
    speed: Float,
    onChangeSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onChangeSpeed)
    val rawFraction = ((speed - AUTO_SCROLL_MIN_SPEED) / (AUTO_SCROLL_MAX_SPEED - AUTO_SCROLL_MIN_SPEED))
        .coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "AutoScrollSpeedFraction"
    )

    BoxWithConstraints(
        modifier = modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val insetPx = 14.dp.toPx()
                    val activeWidthPx = (size.width.toFloat() - insetPx * 2f).coerceAtLeast(1f)
                    val fraction = ((offset.x - insetPx) / activeWidthPx).coerceIn(0f, 1f)
                    val raw = AUTO_SCROLL_MIN_SPEED + fraction * (AUTO_SCROLL_MAX_SPEED - AUTO_SCROLL_MIN_SPEED)
                    latestOnChange(raw)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val insetPx = 14.dp.toPx()
                    val activeWidthPx = (size.width.toFloat() - insetPx * 2f).coerceAtLeast(1f)
                    val fraction = ((change.position.x - insetPx) / activeWidthPx).coerceIn(0f, 1f)
                    val raw = AUTO_SCROLL_MIN_SPEED + fraction * (AUTO_SCROLL_MAX_SPEED - AUTO_SCROLL_MIN_SPEED)
                    latestOnChange(raw)
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val activeWidth = when {
            animatedFraction <= 0.001f -> 0.dp
            animatedFraction >= 0.999f -> maxWidth
            else -> (14.dp + (maxWidth - 28.dp) * animatedFraction).coerceAtLeast(0.dp)
        }

        if (activeWidth > 0.dp) {
            Box(
                modifier = Modifier
                    .width(activeWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }

        val stepCount = 18
        for (i in 0..stepCount) {
            val dotFraction = i / stepCount.toFloat()
            val xOffset = (14.dp + ((maxWidth - 28.dp) * dotFraction) - 1.5.dp).coerceAtLeast(0.dp)
            val stepValue = i * AUTO_SCROLL_STEP + AUTO_SCROLL_MIN_SPEED
            val isCovered = stepValue <= speed && speed > AUTO_SCROLL_MIN_SPEED
            val isSelected = stepValue <= speed
            val dotColor = when {
                isCovered -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
            }
            Box(
                modifier = Modifier
                    .offset(x = xOffset, y = 0.dp)
                    .size(if (i % 2 == 0) 3.5.dp else 2.5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .align(Alignment.CenterStart)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AutoScrollMorphIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    active: Boolean,
    size: Dp,
    iconSize: Dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val spatialDp = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val spatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val baseCorner = if (active) size * 0.30f else size / 2f
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) (baseCorner - 4.dp).coerceAtLeast(8.dp) else baseCorner,
        animationSpec = spatialDp,
        label = "AutoScrollBtnCorner"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spatialFloat,
        label = "AutoScrollBtnScale"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
            active -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = colorSpec,
        label = "AutoScrollBtnBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
            active -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "AutoScrollBtnFg"
    )

    Surface(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private fun formatAutoScrollSpeed(speed: Float): String =
    "${String.format(Locale.US, "%.1f", speed)}x"
