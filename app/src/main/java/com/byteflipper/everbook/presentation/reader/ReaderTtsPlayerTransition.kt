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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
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
    onExpandedChange: (Boolean) -> Unit,
    miniPlayerModifier: Modifier,
    miniPlayer: @Composable (onExpand: () -> Unit) -> Unit,
    fullscreenPlayer: @Composable (onCollapse: () -> Unit) -> Unit
) {
    val progress = remember(bookId) { Animatable(if (expanded) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val changeExpanded by rememberUpdatedState(onExpandedChange)
    var dragging by remember(bookId) { mutableStateOf(false) }
    var settling by remember(bookId) { mutableStateOf(false) }
    var targetExpanded by remember(bookId) { mutableStateOf(expanded) }
    var dragProgress by remember(bookId) { mutableFloatStateOf(progress.value) }
    var dragTravelPx by remember(bookId) { mutableFloatStateOf(1f) }
    var miniHeightPx by remember(bookId) {
        mutableIntStateOf(with(density) { 76.dp.roundToPx() })
    }
    var capturedMiniHeightPx by remember(bookId) { mutableIntStateOf(miniHeightPx) }
    var capturedBottom by remember(bookId) { mutableStateOf(collapsedBottom) }
    var generation by remember(bookId) { mutableIntStateOf(0) }
    var animationJob by remember(bookId) { mutableStateOf<Job?>(null) }
    var seekJob by remember(bookId) { mutableStateOf<Job?>(null) }

    DisposableEffect(bookId) {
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
        if (!sessionActive) {
            generation++
            animationJob?.cancel()
            seekJob?.cancel()
            progress.snapTo(0f)
            animationJob = null
            dragging = false
            settling = false
            targetExpanded = false
            changeExpanded(false)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fraction = progress.value
        if (!sessionActive && !expanded && fraction == 0f) return@BoxWithConstraints

        val fullHeightPx = with(density) { maxHeight.roundToPx() }
        val bottom = if (dragging || settling) capturedBottom else collapsedBottom
        val miniHeight = if (dragging || settling) capturedMiniHeightPx else miniHeightPx
        val bottomPx = with(density) { bottom.toPx() }
        val travelPx = (fullHeightPx - bottomPx - miniHeight).coerceAtLeast(1f)
        val topPx = travelPx * (1f - fraction)
        val sheetHeightPx = miniHeight + (fullHeightPx - miniHeight) * fraction
        val shape = RoundedCornerShape(
            topStart = 16.dp * (1f - fraction),
            topEnd = 16.dp * (1f - fraction)
        )
        val fullAlpha = (fraction / 0.16f).coerceIn(0f, 1f)
        val miniAlpha = 1f - fullAlpha
        val flingThreshold = with(density) { 600.dp.toPx() }
        val draggableState = rememberDraggableState { delta ->
            if (!sessionActive) return@rememberDraggableState
            dragProgress = (dragProgress - delta / dragTravelPx).coerceIn(0f, 1f)
            seekJob?.cancel()
            seekJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                progress.snapTo(dragProgress)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .offset { IntOffset(0, topPx.roundToInt()) }
                .fillMaxWidth()
                .height(with(density) { sheetHeightPx.toDp() })
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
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
    fixedHeightPx: Int? = null,
    placeContent: Boolean,
    onMeasured: (Int) -> Unit = {},
    content: @Composable () -> Unit
) {
    Layout(modifier = modifier, content = content) { measurables, constraints ->
        val child = measurables.single().measure(
            Constraints(
                minWidth = constraints.maxWidth,
                maxWidth = constraints.maxWidth,
                minHeight = fixedHeightPx ?: 0,
                maxHeight = fixedHeightPx ?: Constraints.Infinity
            )
        )
        onMeasured(child.height)
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (placeContent) child.place(0, 0)
        }
    }
}
