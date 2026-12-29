/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.navigation_rail

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.domain.navigator.NavigatorItem
import com.byteflipper.everbook.presentation.navigator.LocalNavigator

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavigationRail(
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
    val railInsets = WindowInsets.navigationBars
        .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
        .union(WindowInsets.statusBars.only(WindowInsetsSides.Top))

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(railInsets)
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.width(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Box(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        val count = tabs.size
                        if (count <= 0 || size.width <= 0f || size.height <= 0f) return@drawBehind
                        val slotHeight = size.height / count
                        val maxIndex = (count - 1).toFloat()
                        val rawPos = indicatorPosition.value
                        // Cushion expressive spring overshoot cleanly against capsule ends.
                        val (top, pillHeight) = when {
                            rawPos < 0f -> {
                                val squashed = (slotHeight * (1f + rawPos * 0.35f))
                                    .coerceIn(slotHeight * 0.88f, slotHeight)
                                0f to squashed
                            }

                            rawPos > maxIndex -> {
                                val overflow = rawPos - maxIndex
                                val squashed = (slotHeight * (1f - overflow * 0.35f))
                                    .coerceIn(slotHeight * 0.88f, slotHeight)
                                (size.height - squashed) to squashed
                            }

                            else -> (rawPos * slotHeight) to slotHeight
                        }
                        val radius = size.width / 2f
                        drawRoundRect(
                            color = indicatorColor,
                            topLeft = Offset(x = 0f, y = top),
                            size = Size(width = size.width, height = pillHeight),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    }
            ) {
                Column(
                    modifier = Modifier.selectableGroup(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    tabs.forEach { tab ->
                        NavigationRailItem(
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
