/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.navigation_bar

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.domain.navigator.NavigatorItem
import com.byteflipper.everbook.presentation.navigator.LocalNavigator

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavigationBar(
    tabs: List<NavigatorItem>,
    onTabReselected: (NavigatorItem) -> Unit = {}
) {
    if (tabs.isEmpty()) return

    val navigator = LocalNavigator.current
    val lastItem = navigator.lastItem.collectAsStateWithLifecycle()

    val currentTab = remember { mutableStateOf(lastItem.value) }
    LaunchedEffect(lastItem.value) {
        if (tabs.any { it.screen::class == lastItem.value::class }) {
            currentTab.value = lastItem.value
        }
    }

    val selectedIndex = tabs
        .indexOfFirst { currentTab.value::class == it.screen::class }
        .coerceAtLeast(0)
    val indicatorPosition = remember { Animatable(selectedIndex.toFloat()) }
    val indicatorMotionSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    LaunchedEffect(selectedIndex) {
        indicatorPosition.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = indicatorMotionSpec
        )
    }

    val indicatorColor = MaterialTheme.colorScheme.secondaryContainer
    val layoutDirection = LocalLayoutDirection.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        val count = tabs.size
                        if (count <= 0 || size.width <= 0f || size.height <= 0f) return@drawBehind
                        val slotWidth = size.width / count
                        val maxIndex = (count - 1).toFloat()
                        val rawPos = indicatorPosition.value
                        val visualPos = if (layoutDirection == LayoutDirection.Rtl) {
                            maxIndex - rawPos
                        } else {
                            rawPos
                        }
                        // Cushion expressive spring overshoot cleanly against capsule walls.
                        val (left, pillWidth) = when {
                            visualPos < 0f -> {
                                val squashed = (slotWidth * (1f + visualPos * 0.35f))
                                    .coerceIn(slotWidth * 0.88f, slotWidth)
                                0f to squashed
                            }

                            visualPos > maxIndex -> {
                                val overflow = visualPos - maxIndex
                                val squashed = (slotWidth * (1f - overflow * 0.35f))
                                    .coerceIn(slotWidth * 0.88f, slotWidth)
                                (size.width - squashed) to squashed
                            }

                            else -> (visualPos * slotWidth) to slotWidth
                        }
                        val radius = size.height / 2f
                        drawRoundRect(
                            color = indicatorColor,
                            topLeft = Offset(x = left, y = 0f),
                            size = Size(width = pillWidth, height = size.height),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            item = tab,
                            isSelected = currentTab.value::class == tab.screen::class
                        ) {
                            if (currentTab.value::class == tab.screen::class) {
                                onTabReselected(tab)
                            } else {
                                navigator.push(tab.screen)
                            }
                        }
                    }
                }
            }
        }
    }
}
