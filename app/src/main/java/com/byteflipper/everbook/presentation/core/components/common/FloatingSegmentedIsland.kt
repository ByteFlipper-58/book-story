/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Immutable
data class FloatingIslandOption<T>(
    val value: T,
    val label: String
)

private data class SegmentBounds(
    val startPx: Int,
    val widthPx: Int
)

private class SegmentBoundsHolder {
    var positions: List<SegmentBounds> = emptyList()
}

@Composable
fun <T> FloatingSegmentedIsland(
    options: List<FloatingIslandOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    equalWidth: Boolean = false,
    scrollable: Boolean = false
) {
    if (options.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    val indicatorColor = MaterialTheme.colorScheme.primary
    val labelTypography = MaterialTheme.typography.labelLarge
    val boldLabelStyle = remember(labelTypography) {
        labelTypography.copy(fontWeight = FontWeight.SemiBold)
    }

    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val itemHeight = 42.dp
    val itemHorizontalPadding = 14.dp
    val minSegmentWidth = 48.dp

    val naturalWidthsPx = remember(options, boldLabelStyle, density) {
        val horizontalPaddingPx = with(density) { (itemHorizontalPadding * 2).roundToPx() }
        val minWidthPx = with(density) { minSegmentWidth.roundToPx() }
        IntArray(options.size) { index ->
            val textWidthPx = textMeasurer.measure(
                text = options[index].label,
                style = boldLabelStyle,
                maxLines = 1
            ).size.width
            (textWidthPx + horizontalPaddingPx).coerceAtLeast(minWidthPx)
        }
    }

    val boundsHolder = remember { SegmentBoundsHolder() }
    var measuredPositions by remember { mutableStateOf<List<SegmentBounds>>(emptyList()) }
    var hasInitialized by remember { mutableStateOf(false) }
    var lastAnimatedIndex by remember { mutableIntStateOf(selectedIndex) }
    val indicatorOffsetPx = remember { Animatable(0f) }
    val indicatorWidthPx = remember { Animatable(0f) }

    LaunchedEffect(selectedIndex, measuredPositions) {
        val target = measuredPositions.getOrNull(selectedIndex) ?: return@LaunchedEffect
        val targetStart = target.startPx.toFloat()
        val targetWidth = target.widthPx.toFloat()
        if (!hasInitialized) {
            indicatorOffsetPx.snapTo(targetStart)
            indicatorWidthPx.snapTo(targetWidth)
            lastAnimatedIndex = selectedIndex
            hasInitialized = true
        } else if (lastAnimatedIndex != selectedIndex) {
            lastAnimatedIndex = selectedIndex
            val springSpec = spring<Float>(
                dampingRatio = 0.58f,
                stiffness = 340f
            )
            launch { indicatorOffsetPx.animateTo(targetStart, springSpec) }
            launch { indicatorWidthPx.animateTo(targetWidth, springSpec) }
            if (scrollable) {
                val centerTarget = (target.startPx + target.widthPx / 2 - scrollState.viewportSize / 2)
                    .coerceIn(0, scrollState.maxValue)
                launch {
                    scrollState.animateScrollTo(
                        value = centerTarget,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        } else {
            indicatorOffsetPx.snapTo(targetStart)
            indicatorWidthPx.snapTo(targetWidth)
        }
    }

    val surfaceModifier = when {
        scrollable -> modifier.widthIn(max = 520.dp)
        equalWidth -> modifier
            .widthIn(max = 304.dp)
            .fillMaxWidth()
        else -> modifier.widthIn(max = 420.dp)
    }

    Surface(
        modifier = surfaceModifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
        )
    ) {
        val innerScrollModifier = if (scrollable) {
            Modifier
                .padding(5.dp)
                .clip(CircleShape)
                .horizontalScroll(scrollState)
        } else {
            Modifier
                .padding(5.dp)
                .clip(CircleShape)
        }
        Layout(
            modifier = innerScrollModifier
                .drawBehind {
                    val fallback = boundsHolder.positions.getOrNull(selectedIndex)
                    val startPx = if (hasInitialized) {
                        indicatorOffsetPx.value
                    } else {
                        fallback?.startPx?.toFloat() ?: return@drawBehind
                    }
                    val widthPx = if (hasInitialized) {
                        indicatorWidthPx.value
                    } else {
                        fallback?.widthPx?.toFloat() ?: return@drawBehind
                    }
                    val leftPx = if (layoutDirection == LayoutDirection.Rtl) {
                        size.width - startPx - widthPx
                    } else {
                        startPx
                    }
                    val radius = size.height / 2f
                    drawRoundRect(
                        color = indicatorColor,
                        topLeft = Offset(leftPx, 0f),
                        size = Size(widthPx.coerceAtLeast(0f), size.height),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                }
                .onPlaced {
                    val current = boundsHolder.positions
                    if (measuredPositions != current) {
                        measuredPositions = current
                    }
                },
            content = {
                options.forEach { option ->
                    val isSelected = option.value == selectedValue
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(180),
                        label = "floating_segmented_island_text_color"
                    )

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .semantics { selected = isSelected }
                            .clickable(role = Role.Tab) {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(option.value)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        StyledText(
                            text = option.label,
                            modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                            style = labelTypography.copy(
                                color = contentColor,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                textAlign = TextAlign.Center
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        ) { measurables, constraints ->
            val heightPx = itemHeight.roundToPx()
            val maxAvailableWidth = if (!scrollable && constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                naturalWidthsPx.sum()
            }
            val segmentWidths = if (scrollable) {
                naturalWidthsPx.copyOf()
            } else {
                computeFloatingIslandSegmentWidths(
                    naturalWidthsPx = naturalWidthsPx,
                    maxWidthPx = maxAvailableWidth,
                    equalWidth = equalWidth
                )
            }

            val placeables = measurables.mapIndexed { index, measurable ->
                val width = segmentWidths.getOrElse(index) { 0 }.coerceAtLeast(0)
                measurable.measure(Constraints.fixed(width = width, height = heightPx))
            }

            var cursor = 0
            val positions = List(placeables.size) { index ->
                val width = placeables[index].width
                SegmentBounds(startPx = cursor, widthPx = width).also {
                    cursor += width
                }
            }
            boundsHolder.positions = positions

            val totalWidth = cursor.coerceIn(constraints.minWidth, constraints.maxWidth)
            layout(width = totalWidth, height = heightPx) {
                placeables.forEachIndexed { index, placeable ->
                    placeable.placeRelative(x = positions[index].startPx, y = 0)
                }
            }
        }
    }
}

internal fun computeFloatingIslandSegmentWidths(
    naturalWidthsPx: IntArray,
    maxWidthPx: Int,
    equalWidth: Boolean
): IntArray {
    val count = naturalWidthsPx.size
    if (count == 0) return IntArray(0)
    val safeMaxWidth = maxWidthPx.coerceAtLeast(0)

    if (equalWidth) {
        val base = safeMaxWidth / count
        val remainder = safeMaxWidth % count
        return IntArray(count) { index -> base + if (index < remainder) 1 else 0 }
    }

    val totalNatural = naturalWidthsPx.fold(0L) { acc, value -> acc + value }
    if (totalNatural <= safeMaxWidth) {
        return naturalWidthsPx.copyOf()
    }

    val result = IntArray(count)
    val remainingIndices = naturalWidthsPx.indices.toMutableList()
    var remainingBudget = safeMaxWidth

    while (remainingIndices.isNotEmpty()) {
        val share = remainingBudget / remainingIndices.size
        val fitting = remainingIndices.filter { naturalWidthsPx[it] <= share }
        if (fitting.isEmpty()) {
            val remainder = remainingBudget % remainingIndices.size
            remainingIndices.forEachIndexed { pos, index ->
                result[index] = share + if (pos < remainder) 1 else 0
            }
            break
        } else {
            for (index in fitting) {
                result[index] = naturalWidthsPx[index]
                remainingBudget -= naturalWidthsPx[index]
            }
            remainingIndices.removeAll(fitting)
        }
    }
    return result
}
