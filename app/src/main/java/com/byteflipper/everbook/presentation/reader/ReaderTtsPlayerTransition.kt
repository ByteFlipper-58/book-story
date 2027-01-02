/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * One bottom-anchored sheet, not two independently moving/fading player surfaces.
 * The expanded layout keeps its full-screen size and is revealed from the top of
 * the moving sheet, so neither text nor controls are stretched during a drag.
 */
@Composable
internal fun ReaderTtsPlayerTransition(
    bookId: Int,
    sessionActive: Boolean,
    expanded: Boolean,
    collapsedBottom: Dp,
    floatingCollapsed: Boolean = false,
    collapsedMaxWidth: Dp = Dp.Unspecified,
    onExpandedChange: (Boolean) -> Unit,
    miniPlayerModifier: Modifier,
    miniPlayer: @Composable (onExpand: () -> Unit) -> Unit,
    fullscreenPlayer: @Composable (onCollapse: () -> Unit) -> Unit
) {
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    val miniVisibility = remember { Animatable(if (sessionActive) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val changeExpanded by rememberUpdatedState(onExpandedChange)
    var dragging by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(false) }
    var targetExpanded by remember { mutableStateOf(expanded) }
    var dragProgress by remember { mutableFloatStateOf(progress.value) }
    var dragTravelPx by remember { mutableFloatStateOf(1f) }
    var miniHeightPx by remember {
        mutableIntStateOf(with(density) { 68.dp.roundToPx() })
    }
    var capturedMiniHeightPx by remember { mutableIntStateOf(miniHeightPx) }
    var capturedBottom by remember { mutableStateOf(collapsedBottom) }
    var generation by remember { mutableIntStateOf(0) }
    var animationJob by remember { mutableStateOf<Job?>(null) }
    var seekJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            animationJob?.cancel()
            seekJob?.cancel()
        }
    }

    val settle: (Boolean) -> Unit = { target ->
        val run = ++generation
        animationJob?.cancel()
        seekJob?.cancel()
        if (!dragging && !settling) {
            capturedBottom = collapsedBottom
            capturedMiniHeightPx = miniHeightPx
        }
        dragging = false
        settling = true
        targetExpanded = target
        val distance = abs(progress.value - if (target) 1f else 0f)
        animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                progress.animateTo(
                    targetValue = if (target) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = (120 + 240 * distance).roundToInt(),
                        easing = FastOutSlowInEasing
                    )
                )
                changeExpanded(target)
            } finally {
                if (generation == run) {
                    settling = false
                    animationJob = null
                }
            }
        }
    }

    LaunchedEffect(bookId, expanded) {
        if (!dragging && expanded != targetExpanded) {
            settle(expanded)
        }
    }
    LaunchedEffect(bookId, sessionActive) {
        if (sessionActive) {
            miniVisibility.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        } else {
            generation++
            animationJob?.cancel()
            seekJob?.cancel()
            progress.snapTo(0f)
            animationJob = null
            dragging = false
            settling = false
            targetExpanded = false
            changeExpanded(false)
            miniVisibility.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
            )
        }
    }

    val safeHorizontalInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .asPaddingValues()
    val maxSideInset = maxOf(
        safeHorizontalInsets.calculateStartPadding(layoutDirection),
        safeHorizontalInsets.calculateEndPadding(layoutDirection)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fraction = progress.value
        val visibleAlpha = miniVisibility.value
        if (!sessionActive && !expanded && fraction == 0f && visibleAlpha <= 0.001f) {
            return@BoxWithConstraints
        }

        val fullWidthPx = with(density) { maxWidth.roundToPx() }
        val fullHeightPx = with(density) { maxHeight.roundToPx() }
        val bottom = if (dragging || settling) capturedBottom else collapsedBottom
        val miniHeight = if (dragging || settling) capturedMiniHeightPx else miniHeightPx
        val bottomPx = with(density) { bottom.toPx() }
        val travelPx = (fullHeightPx - bottomPx - miniHeight).coerceAtLeast(1f)
        val hideOffsetPx = if (fraction == 0f) (1f - visibleAlpha) * (miniHeight + bottomPx) else 0f
        val topPx = travelPx * (1f - fraction) + hideOffsetPx
        val sheetHeightPx = miniHeight + (fullHeightPx - miniHeight) * fraction
        val collapseWeight = (1f - fraction).coerceIn(0f, 1f)
        val horizontalMargin = if (floatingCollapsed) 16.dp * collapseWeight else 0.dp
        val useCappedFloatingWidth = floatingCollapsed && collapsedMaxWidth != Dp.Unspecified
        val collapsedWidth = if (useCappedFloatingWidth) {
            (maxWidth - (16.dp + maxSideInset) * 2)
                .coerceAtMost(collapsedMaxWidth)
                .coerceAtLeast(0.dp)
        } else {
            maxWidth
        }
        val sheetWidth = collapsedWidth + (maxWidth - collapsedWidth) * fraction
        val shape = if (floatingCollapsed) {
            RoundedCornerShape(34.dp * collapseWeight)
        } else {
            RoundedCornerShape(
                topStart = 16.dp * collapseWeight,
                topEnd = 16.dp * collapseWeight
            )
        }
        val floatingShadow = if (floatingCollapsed) 6.dp * collapseWeight else 0.dp
        val floatingBorderAlpha = if (floatingCollapsed) 0.45f * collapseWeight else 0f
        val fullAlpha = (fraction / 0.16f).coerceIn(0f, 1f)
        val miniAlpha = (1f - fullAlpha) * (if (fraction == 0f) visibleAlpha else 1f)
        val flingThreshold = with(density) { 600.dp.toPx() }
        val draggableState = rememberDraggableState { delta ->
            if (!sessionActive) return@rememberDraggableState
            dragProgress = (dragProgress - delta / dragTravelPx).coerceIn(0f, 1f)
            seekJob?.cancel()
            seekJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                progress.snapTo(dragProgress)
            }
        }

        val sheetBaseColor = if (fraction > 0.02f) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, topPx.roundToInt()) }
                .then(
                    if (useCappedFloatingWidth) {
                        Modifier.width(sheetWidth)
                    } else {
                        Modifier
                            .padding(horizontal = horizontalMargin)
                            .fillMaxWidth()
                    }
                )
                .height(with(density) { sheetHeightPx.toDp() })
                .graphicsLayer {
                    alpha = if (fraction == 0f) visibleAlpha else 1f
                }
                .then(
                    if (floatingShadow > 0.2.dp) {
                        Modifier.shadow(elevation = floatingShadow, shape = shape, clip = false)
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(sheetBaseColor)
                .then(
                    if (floatingBorderAlpha > 0.01f) {
                        Modifier.border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = floatingBorderAlpha),
                            shape = shape
                        )
                    } else {
                        Modifier
                    }
                )
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Vertical,
                    enabled = sessionActive,
                    // Always require touch slop. Immediate dragging steals button taps.
                    startDragImmediately = false,
                    onDragStarted = {
                        generation++
                        animationJob?.cancel()
                        seekJob?.cancel()
                        animationJob = null
                        capturedBottom = bottom
                        capturedMiniHeightPx = miniHeight
                        settling = false
                        dragging = true
                        dragProgress = progress.value
                        dragTravelPx = travelPx
                    },
                    onDragStopped = { velocity ->
                        seekJob?.join()
                        settle(
                            when {
                                !sessionActive -> false
                                velocity < -flingThreshold -> true
                                velocity > flingThreshold -> false
                                else -> dragProgress >= 0.5f
                            }
                        )
                    }
                )
        ) {
            // Full-screen controls are never remeasured into a thin mini-player strip.
            if (fraction > 0f || targetExpanded) {
                PlayerSheetLayer(
                    modifier = Modifier.graphicsLayer { alpha = fullAlpha },
                    fixedWidthPx = fullWidthPx,
                    fixedHeightPx = fullHeightPx,
                    placeContent = fullAlpha > 0f
                ) {
                    fullscreenPlayer { settle(false) }
                }
            }
            // Measure the mini layout even while expanded, but do not place invisible
            // content: an unplaced child cannot intercept clicks or accessibility focus.
            PlayerSheetLayer(
                modifier = Modifier.graphicsLayer { alpha = miniAlpha },
                placeContent = miniAlpha > 0f,
                onMeasured = { if (miniHeightPx != it) miniHeightPx = it }
            ) {
                androidx.compose.foundation.layout.Box(modifier = miniPlayerModifier) {
                    miniPlayer { settle(true) }
                }
            }
        }
    }
}

@Composable
private fun PlayerSheetLayer(
    modifier: Modifier = Modifier,
    fixedWidthPx: Int? = null,
    fixedHeightPx: Int? = null,
    placeContent: Boolean,
    onMeasured: (Int) -> Unit = {},
    content: @Composable () -> Unit
) {
    Layout(modifier = modifier, content = content) { measurables, constraints ->
        val childWidth = fixedWidthPx ?: constraints.maxWidth
        val childConstraints = Constraints(
            minWidth = childWidth,
            maxWidth = childWidth,
            minHeight = fixedHeightPx ?: 0,
            maxHeight = fixedHeightPx ?: Constraints.Infinity
        )
        val placeables = measurables.map { it.measure(childConstraints) }
        onMeasured(placeables.maxOfOrNull { it.height } ?: 0)
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (placeContent) {
                val xOffset = if (fixedWidthPx != null) {
                    (constraints.maxWidth - fixedWidthPx) / 2
                } else {
                    0
                }
                placeables.forEach { it.place(xOffset, 0) }
            }
        }
    }
}
