/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.modal_drawer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.presentation.core.constants.providePrimaryScrollbar
import com.byteflipper.everbook.presentation.core.util.noRippleClickable
import my.nanihadesuka.compose.InternalLazyColumnScrollbar
import kotlin.math.abs

/**
 * Edge-to-Edge Material 3 Expressive Modal Drawer.
 * Does not require wrapping screen's content and works independently.
 * Do not wrap in if(show) { ... }, use [show].
 * Should be placed at the bottom of the composable to be shown on top.
 *
 * @param show Whether should be shown. Animates enter and exit.
 * @param startIndex Start index of the item to show when opening drawer or changing [scrollResetKey].
 * @param scrollResetKey Optional key (such as an active tab index) that triggers scrolling to [startIndex].
 * @param onDismissRequest Dismiss callback. Called when dragging, pressing back or clicking outside drawer.
 * @param header Header of the drawer. Shown at the top under safe status/cutout insets.
 * @param content Content inside drawer.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModalDrawer(
    show: Boolean,
    startIndex: Int = 0,
    scrollResetKey: Any? = null,
    onDismissRequest: () -> Unit,
    header: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    val offsetPx = remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val offsetDp = remember {
        derivedStateOf {
            with(density) { offsetPx.floatValue.toDp() }
        }
    }

    val dragProgress = (1f - (abs(offsetDp.value.value) / 220f)).coerceIn(0f, 1f)
    val animatedScrimAlpha by animateFloatAsState(
        targetValue = if (show) 0.42f * dragProgress else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "ModalDrawerScrimAlpha"
    )
    val animatedOffset by animateDpAsState(
        targetValue = offsetDp.value,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "ModalDrawerOffset"
    )
    val displayOffsetDp = if (isDragging) offsetDp.value else animatedOffset

    LaunchedEffect(show) {
        if (show) {
            isDragging = false
            offsetPx.floatValue = 0f
        }
    }

    val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val drawerShape = RoundedCornerShape(
        topStart = 0.dp,
        bottomStart = 0.dp,
        topEnd = 28.dp,
        bottomEnd = 28.dp
    )
    val drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow

    val topSafeInsets = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top)
    )
    val startSafeInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Start)
    val bottomSafePadding = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
        .asPaddingValues()
        .calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = animatedScrimAlpha))
            .then(
                if (!show) Modifier
                else Modifier.noRippleClickable(onClick = onDismissRequest)
            )
    ) {
        AnimatedVisibility(
            visible = show,
            enter = slideInHorizontally(animationSpec = slideSpec) { width ->
                if (layoutDirection == LayoutDirection.Ltr) -width else width
            },
            exit = slideOutHorizontally(animationSpec = slideSpec) { width ->
                if (layoutDirection == LayoutDirection.Ltr) -width else width
            }
        ) {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex.coerceAtLeast(0))
            val scrollbarEnabled = remember {
                derivedStateOf {
                    listState.canScrollBackward || listState.canScrollForward
                }
            }

            LaunchedEffect(show, scrollResetKey) {
                if (show) {
                    listState.scrollToItem(startIndex.coerceAtLeast(0))
                }
            }

            Surface(
                modifier = Modifier
                    .offset {
                        val px = displayOffsetDp.roundToPx()
                        IntOffset(
                            x = if (layoutDirection == LayoutDirection.Ltr) px else -px,
                            y = 0
                        )
                    }
                    .fillMaxHeight()
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 360.dp)
                    .noRippleClickable {}
                    .pointerInput(layoutDirection) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDragging = true
                                offsetPx.floatValue = 0f
                            },
                            onDragCancel = {
                                isDragging = false
                                offsetPx.floatValue = 0f
                            },
                            onDragEnd = {
                                isDragging = false
                                if (offsetPx.floatValue.toDp() < (-72).dp) {
                                    onDismissRequest()
                                } else {
                                    offsetPx.floatValue = 0f
                                }
                            }
                        ) { _, dragAmount ->
                            val directedDelta = if (layoutDirection == LayoutDirection.Ltr) {
                                dragAmount
                            } else {
                                -dragAmount
                            }
                            offsetPx.floatValue = (offsetPx.floatValue + directedDelta).coerceAtMost(0f)
                        }
                    },
                shape = drawerShape,
                color = drawerContainerColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 2.dp,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(startSafeInsets)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(topSafeInsets)
                            .padding(top = 10.dp, bottom = 6.dp)
                    ) {
                        header()
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 6.dp,
                                bottom = 18.dp + bottomSafePadding
                            ),
                            content = content
                        )

                        if (scrollbarEnabled.value) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(
                                        top = 6.dp,
                                        bottom = 12.dp + bottomSafePadding,
                                        end = 2.dp
                                    )
                            ) {
                                InternalLazyColumnScrollbar(
                                    state = listState,
                                    settings = providePrimaryScrollbar()
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(10.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            drawerContainerColor,
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(bottomSafePadding + 20.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            drawerContainerColor.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            BackHandler {
                onDismissRequest()
            }
        }
    }
}