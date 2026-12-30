/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val SettingsCardOuterRadius = 24.dp
val SettingsCardInnerRadius = 6.dp
val SettingsCardGap = 2.dp
val SettingsSectionHorizontalPadding = 16.dp

/**
 * Container color override for segmented settings cards.
 *
 * Defaults to `surfaceContainer` on standard `surface` settings screens, and is elevated to
 * `surfaceContainerHigh` inside `surfaceContainerLow` hosts such as `ModalBottomSheet` and
 * `StartSettingsScaffold`.
 */
val LocalSettingsCardContainerColor = compositionLocalOf<Color?> { null }

/**
 * Computes Material 3 Expressive segmented card corners for a known static position within a group:
 * `24.dp` on outer group ends and `6.dp` on inner adjacent edges.
 */
fun settingsSegmentedShape(
    index: Int,
    count: Int,
    outerRadius: Dp = SettingsCardOuterRadius,
    innerRadius: Dp = SettingsCardInnerRadius
): RoundedCornerShape {
    val top = if (index <= 0) outerRadius else innerRadius
    val bottom = if (index >= count - 1) outerRadius else innerRadius
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomEnd = bottom,
        bottomStart = bottom
    )
}

internal data class RecordedSettingsItem(
    val key: Any?,
    val content: @Composable LazyItemScope.() -> Unit
)

internal class RecordingSettingsListScope : LazyListScope {
    val entries = mutableListOf<RecordedSettingsItem>()

    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit
    ) {
        entries += RecordedSettingsItem(key = key, content = content)
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit
    ) {
        for (index in 0 until count) {
            entries += RecordedSettingsItem(
                key = key?.invoke(index),
                content = { itemContent(index) }
            )
        }
    }
}

/**
 * Material 3 Expressive segmented card stack for settings subcategories.
 *
 * Measures each child once inside a full-width tonal card container and dynamically assigns
 * outer (`24.dp`) and inner (`6.dp`) rounded corners plus `2.dp` gaps ONLY across children
 * whose measured height is greater than zero, so conditionally hidden or animating options
 * (`ExpandingTransition`, early returns) never leave empty gaps or broken corners.
 */
@Composable
internal fun SettingsSegmentedGroup(
    entries: List<RecordedSettingsItem>,
    lazyItemScope: LazyItemScope,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalSettingsCardContainerColor.current
        ?: MaterialTheme.colorScheme.surfaceContainer,
    outerRadius: Dp = SettingsCardOuterRadius,
    innerRadius: Dp = SettingsCardInnerRadius,
    gap: Dp = SettingsCardGap
) {
    if (entries.isEmpty()) return

    val density = LocalDensity.current
    val gapPx = with(density) { gap.roundToPx() }
    val singleShape = remember(outerRadius) { RoundedCornerShape(outerRadius) }
    val topShape = remember(outerRadius, innerRadius) {
        RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomEnd = innerRadius,
            bottomStart = innerRadius
        )
    }
    val middleShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val bottomShape = remember(outerRadius, innerRadius) {
        RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomEnd = outerRadius,
            bottomStart = outerRadius
        )
    }

    Layout(
        content = {
            entries.forEachIndexed { index, entry ->
                key(entry.key ?: index) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(containerColor)
                    ) {
                        entry.content(lazyItemScope)
                    }
                }
            }
        },
        modifier = modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }
        val visibleIndices = placeables.indices.filter { placeables[it].height > 0 }
        if (visibleIndices.isEmpty()) {
            return@Layout layout(constraints.minWidth, 0) {}
        }

        val totalHeight = visibleIndices.sumOf { placeables[it].height } +
            gapPx * (visibleIndices.size - 1)
        val width = visibleIndices
            .maxOf { placeables[it].width }
            .coerceAtLeast(constraints.minWidth)

        layout(width, totalHeight) {
            var y = 0
            val lastVisiblePos = visibleIndices.lastIndex
            visibleIndices.forEachIndexed { visiblePos, index ->
                val itemShape = when {
                    lastVisiblePos == 0 -> singleShape
                    visiblePos == 0 -> topShape
                    visiblePos == lastVisiblePos -> bottomShape
                    else -> middleShape
                }
                placeables[index].placeWithLayer(x = 0, y = y) {
                    clip = true
                    shape = itemShape
                }
                y += placeables[index].height + gapPx
            }
        }
    }
}
