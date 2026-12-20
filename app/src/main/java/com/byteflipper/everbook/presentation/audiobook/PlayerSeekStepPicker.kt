/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.byteflipper.everbook.R
import kotlin.math.abs

val PLAYER_SEEK_STEP_OPTIONS = listOf(3, 5, 10, 15, 30)

enum class SeekStepPickerTarget { BACK, FORWARD }

@Stable
class SeekStepPickerState {
    var activeTarget by mutableStateOf<SeekStepPickerTarget?>(null)
        private set
    var lastTarget by mutableStateOf(SeekStepPickerTarget.BACK)
        private set

    fun open(target: SeekStepPickerTarget) {
        lastTarget = target
        activeTarget = target
    }

    fun dismiss() {
        activeTarget = null
    }
}

@Composable
fun rememberSeekStepPickerState(): SeekStepPickerState =
    remember { SeekStepPickerState() }

/**
 * Rounded Material 3 seek icon that renders the official circular arrow ring with any
 * chosen step duration (3, 5, 10, 15, 30, ...) centered inside and smoothly animated.
 */
@Composable
fun SeekStepIcon(
    seconds: Int,
    isForward: Boolean,
    tint: Color,
    iconSize: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(iconSize),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_replay),
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = if (isForward) -1f else 1f
                }
        )
        AnimatedContent(
            targetState = seconds,
            transitionSpec = {
                val dir = if (targetState >= initialState) 1 else -1
                (slideInVertically(tween(180, easing = FastOutSlowInEasing)) { dir * (it / 2) } +
                    fadeIn(tween(140))) togetherWith
                    (slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { -dir * (it / 2) } +
                        fadeOut(tween(100))) using SizeTransform(clip = false)
            },
            modifier = Modifier.offset(y = iconSize * 0.06f),
            label = "seek_step_icon_digits"
        ) { sec ->
            Text(
                text = sec.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (sec >= 10) 9.sp else 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-0.4).sp
                ),
                color = tint,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Rewind / Forward transport button: short tap seeks immediately, long press opens
 * [SeekStepFloatingPill] above the transport row and keeps it open for tap or slide selection.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SeekStepTransportButton(
    target: SeekStepPickerTarget,
    seconds: Int,
    buttonSize: Dp,
    iconSize: Dp,
    pickerState: SeekStepPickerState,
    interactionSource: MutableInteractionSource,
    cornerRadius: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    buttonWidth: Dp = buttonSize
) {
    val isForward = target == SeekStepPickerTarget.FORWARD
    val isActive = pickerState.activeTarget == target
    val haptic = LocalHapticFeedback.current

    val containerColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(160),
        label = "seek_step_btn_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(160),
        label = "seek_step_btn_fg"
    )
    val clickLabel = stringResource(
        id = if (isForward) {
            R.string.player_seek_forward_seconds_desc
        } else {
            R.string.player_seek_back_seconds_desc
        },
        seconds
    )
    val longClickLabel = stringResource(id = R.string.player_seek_step_long_press_desc)

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        modifier = modifier
            .size(width = buttonWidth, height = buttonSize)
            .clip(RoundedCornerShape(cornerRadius))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClickLabel = clickLabel,
                onLongClickLabel = longClickLabel,
                onClick = onTap,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    pickerState.open(target)
                }
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            SeekStepIcon(
                seconds = seconds,
                isForward = isForward,
                tint = contentColor,
                iconSize = iconSize
            )
        }
    }
}

/**
 * Fully-rounded horizontal Material 3 Expressive capsule popup shown on long press of a
 * seek button. Stays open until the user taps or glides their finger across the rounded
 * pill options (or taps outside to dismiss).
 */
@Composable
fun SeekStepFloatingPill(
    pickerState: SeekStepPickerState,
    backSeconds: Int,
    forwardSeconds: Int,
    onChangeSeekSteps: (backSeconds: Int, forwardSeconds: Int) -> Unit
) {
    val visible = pickerState.activeTarget != null
    val transitionState = remember { MutableTransitionState(false) }
    LaunchedEffect(visible) {
        transitionState.targetState = visible
    }

    if (!transitionState.currentState && !transitionState.targetState) {
        return
    }

    val effectiveTarget = pickerState.activeTarget ?: pickerState.lastTarget
    val isForward = effectiveTarget == SeekStepPickerTarget.FORWARD
    val selectedSeconds = if (isForward) forwardSeconds else backSeconds

    val latestTarget by rememberUpdatedState(effectiveTarget)
    val latestBack by rememberUpdatedState(backSeconds)
    val latestForward by rememberUpdatedState(forwardSeconds)
    val latestOnChange by rememberUpdatedState(onChangeSeekSteps)

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val offsetY = -with(density) { 68.dp.roundToPx() }
    val pivotX = if (isForward) 0.68f else 0.32f
    val verticalSlopPx = with(density) { 28.dp.toPx() }
    val horizontalSlopPx = with(density) { 16.dp.toPx() }

    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val chipCoords = remember { mutableStateMapOf<Int, LayoutCoordinates>() }
    var hoveredSeconds by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(visible) {
        if (!visible) hoveredSeconds = null
    }

    fun commitSelection(chosen: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (latestTarget == SeekStepPickerTarget.FORWARD) {
            latestOnChange(latestBack, chosen)
        } else {
            latestOnChange(chosen, latestForward)
        }
        pickerState.dismiss()
    }

    fun resolveHovered(posInContainer: Offset): Int? {
        val host = containerCoords ?: return null
        if (!host.isAttached || chipCoords.isEmpty()) return null
        val rects = HashMap<Int, Rect>(chipCoords.size)
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for ((sec, coords) in chipCoords) {
            if (!coords.isAttached) continue
            val rect = host.localBoundingBoxOf(coords, clipBounds = false)
            rects[sec] = rect
            if (rect.left < minX) minX = rect.left
            if (rect.right > maxX) maxX = rect.right
            if (rect.top < minY) minY = rect.top
            if (rect.bottom > maxY) maxY = rect.bottom
        }
        if (rects.isEmpty()) return null
        val inside =
            posInContainer.y in (minY - verticalSlopPx)..(maxY + verticalSlopPx) &&
                posInContainer.x in (minX - horizontalSlopPx)..(maxX + horizontalSlopPx)
        if (!inside) return null
        return rects.entries.minByOrNull { (_, rect) ->
            abs(posInContainer.x - rect.center.x)
        }?.key
    }

    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, offsetY),
        onDismissRequest = { pickerState.dismiss() },
        properties = PopupProperties(
            focusable = true,
            clippingEnabled = false
        )
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = fadeIn(tween(140)) +
                scaleIn(
                    initialScale = 0.78f,
                    transformOrigin = TransformOrigin(pivotX, 1f),
                    animationSpec = spring(
                        dampingRatio = 0.65f,
                        stiffness = 460f
                    )
                ) +
                slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = 460f
                    )
                ) { it / 2 },
            exit = fadeOut(tween(120)) +
                scaleOut(
                    targetScale = 0.84f,
                    transformOrigin = TransformOrigin(pivotX, 1f),
                    animationSpec = tween(140, easing = FastOutSlowInEasing)
                ) +
                slideOutVertically(
                    animationSpec = tween(140, easing = FastOutSlowInEasing)
                ) { it / 3 }
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shadowElevation = 10.dp,
                    tonalElevation = 3.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .onGloballyPositioned { containerCoords = it }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    var currentHovered = resolveHovered(down.position)
                                    hoveredSeconds = currentHovered
                                    if (currentHovered != null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                            if (change == null) {
                                                hoveredSeconds = null
                                                break
                                            }
                                            change.consume()
                                            if (!change.pressed) {
                                                val chosen = currentHovered
                                                hoveredSeconds = null
                                                if (chosen != null) {
                                                    commitSelection(chosen)
                                                }
                                                break
                                            }
                                            val nextHovered = resolveHovered(change.position)
                                            if (nextHovered != currentHovered) {
                                                currentHovered = nextHovered
                                                hoveredSeconds = nextHovered
                                                if (nextHovered != null) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    } catch (t: Throwable) {
                                        hoveredSeconds = null
                                        throw t
                                    }
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val anyHovered = hoveredSeconds != null
                            PLAYER_SEEK_STEP_OPTIONS.forEach { sec ->
                                val isHovered = hoveredSeconds == sec
                                val isSelected = selectedSeconds == sec
                                FloatingPillStepOption(
                                    label = stringResource(id = R.string.player_seek_seconds_short, sec),
                                    hovered = isHovered,
                                    selected = isSelected,
                                    anyHovered = anyHovered,
                                    onPositioned = { coords -> chipCoords[sec] = coords },
                                    onAccessibilityClick = { commitSelection(sec) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingPillStepOption(
    label: String,
    hovered: Boolean,
    selected: Boolean,
    anyHovered: Boolean,
    onPositioned: (LayoutCoordinates) -> Unit,
    onAccessibilityClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = when {
            hovered -> 1.08f
            anyHovered -> 0.96f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = 460f
        ),
        label = "seek_pill_chip_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            hovered -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.secondaryContainer.copy(
                alpha = if (anyHovered) 0.55f else 1f
            )
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "seek_pill_chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            hovered -> MaterialTheme.colorScheme.onPrimary
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(140),
        label = "seek_pill_chip_fg"
    )

    Box(
        modifier = Modifier
            .zIndex(if (hovered) 2f else 0f)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    onPositioned(coords)
                }
            }
            .semantics {
                role = Role.Button
                this.selected = selected
                onClick(label = label) {
                    onAccessibilityClick()
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            shadowElevation = if (hovered) 2.dp else 0.dp,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = if (hovered || selected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
