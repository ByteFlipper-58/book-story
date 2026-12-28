/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import kotlin.math.roundToInt

object Transitions {
    val DefaultTransitionIn = fadeIn(tween(300))
    val DefaultTransitionOut = fadeOut(tween(300))

    val FadeTransitionIn = fadeIn(tween(250)) + scaleIn(tween(250), initialScale = 0.975f)
    val FadeTransitionOut = fadeOut(tween(250))

    val SlidingTransitionIn = fadeIn(tween(350)) +
            slideInHorizontally(tween(350)) { it / 16 }
    val BackSlidingTransitionIn = fadeIn(tween(350)) +
            slideInHorizontally(tween(350)) { -it / 16 }

    val SlidingTransitionOut = fadeOut(tween(350)) +
            slideOutHorizontally(tween(350)) { -it / 16 }
    val BackSlidingTransitionOut = fadeOut(tween(350)) +
            slideOutHorizontally(tween(350)) { it / 16 }

    val PlayerExpand = slideInVertically(tween(325, easing = FastOutSlowInEasing)) { it } +
        fadeIn(tween(155))
    val PlayerCollapse = slideOutVertically(tween(275, easing = FastOutSlowInEasing)) { it } +
        fadeOut(tween(140, delayMillis = 135))
    val PlayerUnderlayEnter = fadeIn(tween(275), initialAlpha = 0.88f)
    val PlayerUnderlayExit = fadeOut(tween(325), targetAlpha = 0.88f)

    val VoiceSelectionEnter = slideInVertically(
        tween(400, easing = FastOutSlowInEasing)
    ) { it } + fadeIn(tween(180))
    val VoiceSelectionExit = slideOutVertically(
        tween(320, easing = FastOutSlowInEasing)
    ) { it } + fadeOut(tween(220))
    val VoiceSelectionUnderlayEnter = fadeIn(tween(320), initialAlpha = 0.9f)
    val VoiceSelectionUnderlayExit = fadeOut(tween(400), targetAlpha = 0.9f)

    val NoEnterAnimation = fadeIn(tween(0))
    val NoExitAnimation = fadeOut(tween(0))
}

@Composable
fun DefaultTransition(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = Transitions.DefaultTransitionIn,
        exit = Transitions.DefaultTransitionOut
    ) {
        content()
    }
}

@Composable
fun SlidingTransition(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(tween(300)) {
            with(density) { -12.dp.toPx() }.roundToInt()
        } + fadeIn(tween(300)),
        exit = slideOutVertically(tween(150)) {
            with(density) { -10.dp.toPx() }.roundToInt()
        } + fadeOut(tween(100)),
        content = content
    )
}

@Composable
fun ExpandingTransition(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(tween(400)) +
                fadeIn(tween(400)),
        exit = shrinkVertically(tween(350)) +
                fadeOut(tween(200)),
        content = content
    )
}

@Composable
fun HorizontalExpandingTransition(
    visible: Boolean,
    startDirection: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val enterAnimation = remember(startDirection) {
        val springSpec = spring<androidx.compose.ui.unit.IntSize>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
        val fadeSpec = tween<Float>(durationMillis = 300)
        val slideSpec = spring<androidx.compose.ui.unit.IntOffset>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )
        if (startDirection) {
            expandHorizontally(animationSpec = springSpec, expandFrom = Alignment.Start) +
                    fadeIn(animationSpec = fadeSpec) +
                    slideInHorizontally(animationSpec = slideSpec) { -it }
        } else {
            expandHorizontally(animationSpec = springSpec) +
                    fadeIn(animationSpec = fadeSpec) +
                    slideInHorizontally(animationSpec = slideSpec) { it }
        }
    }
    val exitAnimation = remember(startDirection) {
        val springSpec = spring<androidx.compose.ui.unit.IntSize>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        val fadeSpec = tween<Float>(durationMillis = 200)
        val slideSpec = spring<androidx.compose.ui.unit.IntOffset>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        if (startDirection) {
            shrinkHorizontally(animationSpec = springSpec, shrinkTowards = Alignment.Start) +
                    fadeOut(animationSpec = fadeSpec) +
                    slideOutHorizontally(animationSpec = slideSpec) { -it }
        } else {
            shrinkHorizontally(animationSpec = springSpec) +
                    fadeOut(animationSpec = fadeSpec) +
                    slideOutHorizontally(animationSpec = slideSpec) { it }
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enterAnimation,
        exit = exitAnimation
    ) {
        content()
    }
}

@Composable
fun FadeTransitionPreservingSpace(
    visible: Boolean,
    modifier: Modifier = Modifier,
    animationSpec: AnimationSpec<Float> = tween(durationMillis = 300, easing = EaseInOut),
    content: @Composable () -> Unit
) {
    val alpha by animateFloatAsState(
        if (visible) 1f else 0f,
        label = "",
        animationSpec = animationSpec
    )

    Box(modifier = modifier.alpha(alpha)) {
        content.invoke()
    }
}
