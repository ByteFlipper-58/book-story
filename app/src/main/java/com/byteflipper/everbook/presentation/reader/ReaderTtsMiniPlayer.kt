/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.AsyncCoverImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReaderTtsMiniPlayer(
    bookTitle: String,
    author: String,
    playing: Boolean,
    loading: Boolean,
    currentPositionMs: Long,
    totalDurationMs: Long,
    onExpand: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
    coverUri: Uri? = null,
    isAudiobook: Boolean = false,
    bottomInset: Dp = 0.dp,
    floating: Boolean = false,
    onStop: (() -> Unit)? = null
) {
    val duration = totalDurationMs.coerceAtLeast(0L)
    val position = currentPositionMs.coerceIn(0L, duration)
    val progress = if (duration > 0L) {
        (position.toDouble() / duration).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(400),
        label = "tts_mini_progress"
    )

    val surfaceShape = if (floating) RoundedCornerShape(34.dp) else RectangleShape
    val surfaceColor = if (floating) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val surfaceBorder = if (floating) {
        BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    } else {
        null
    }

    Surface(
        onClick = onExpand,
        modifier = modifier
            .fillMaxWidth()
            .then(if (floating) Modifier.padding(horizontal = 16.dp) else Modifier),
        shape = surfaceShape,
        color = surfaceColor,
        tonalElevation = if (floating) 2.dp else 0.dp,
        shadowElevation = if (floating) 6.dp else 0.dp,
        border = surfaceBorder
    ) {
        Row(
            modifier = Modifier.padding(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 8.dp + bottomInset
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiniPlayerCoverRing(
                coverUri = coverUri,
                isAudiobook = isAudiobook,
                progress = progress,
                animatedProgress = animatedProgress
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = bookTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE),
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (author.isNotBlank()) {
                    Text(
                        text = author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee(iterations = Int.MAX_VALUE),
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            MiniPlayerConnectedControls(
                playing = playing,
                loading = loading,
                onTogglePlayPause = if (playing) onPause else onPlay,
                onStop = onStop
            )
        }
    }
}

@Composable
private fun MiniPlayerCoverRing(
    coverUri: Uri?,
    isAudiobook: Boolean,
    progress: Float,
    animatedProgress: Float
) {
    val ringColor = MaterialTheme.colorScheme.primary
    val trackColor = ringColor.copy(alpha = 0.16f)

    Box(
        modifier = Modifier.size(52.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(1.5.dp)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                }
        ) {
            val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color = trackColor, style = stroke)
            if (animatedProgress > 0.001f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    style = stroke
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(41.dp)
        ) {
            if (coverUri != null) {
                AsyncCoverImage(
                    uri = coverUri,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            id = if (isAudiobook) {
                                R.drawable.ic_headphones
                            } else {
                                R.drawable.ic_auto_stories_rounded_24px
                            }
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MiniPlayerConnectedControls(
    playing: Boolean,
    loading: Boolean,
    onTogglePlayPause: () -> Unit,
    onStop: (() -> Unit)?
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnStop by rememberUpdatedState(onStop)

    val buttonHeight = 44.dp
    val fullCircleRadius = buttonHeight / 2f
    val connectedSeamRadius = 6.dp
    val pressedCornerRadius = 11.dp
    val shapeSpring = spring<Dp>(dampingRatio = 0.62f, stiffness = 430f)
    val scaleSpring = spring<Float>(dampingRatio = 0.65f, stiffness = 460f)

    // Leading Play / Pause button state:
    // Playing = connected pill half (rounded outer, tight 6dp inner seam);
    // Paused = detaches smoothly into a full circle.
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val isPaused = !playing && !loading
    val playOuterCorner by animateDpAsState(
        targetValue = if (playPressed) pressedCornerRadius else fullCircleRadius,
        animationSpec = shapeSpring,
        label = "mini_play_outer_corner"
    )
    val playInnerCorner by animateDpAsState(
        targetValue = when {
            playPressed -> pressedCornerRadius
            onStop == null || isPaused -> fullCircleRadius
            else -> connectedSeamRadius
        },
        animationSpec = shapeSpring,
        label = "mini_play_inner_corner"
    )
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.93f else 1f,
        animationSpec = scaleSpring,
        label = "mini_play_scale"
    )
    val playContainerColor by animateColorAsState(
        targetValue = if (playing || loading) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(200),
        label = "mini_play_bg"
    )
    val playContentColor by animateColorAsState(
        targetValue = if (playing || loading) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(200),
        label = "mini_play_fg"
    )
    val playDescription = stringResource(
        if (playing) R.string.tts_pause_content_desc else R.string.tts_play_content_desc
    )

    // Trailing Stop button state:
    // Idle = connected pill half; on press/click morphs into accent (primary) full circle
    // before stopping playback and smoothly hiding the mini player.
    val stopInteraction = remember { MutableInteractionSource() }
    val stopPressed by stopInteraction.collectIsPressedAsState()
    var stopTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(playing, loading) {
        if (playing || loading) {
            stopTriggered = false
        }
    }
    val stopMorphed = stopPressed || stopTriggered
    val stopInnerCorner by animateDpAsState(
        targetValue = when {
            stopPressed -> pressedCornerRadius
            stopTriggered -> fullCircleRadius
            else -> connectedSeamRadius
        },
        animationSpec = shapeSpring,
        label = "mini_stop_inner_corner"
    )
    val stopOuterCorner by animateDpAsState(
        targetValue = if (stopPressed) pressedCornerRadius else fullCircleRadius,
        animationSpec = shapeSpring,
        label = "mini_stop_outer_corner"
    )
    val stopScale by animateFloatAsState(
        targetValue = if (stopMorphed) 0.93f else 1f,
        animationSpec = scaleSpring,
        label = "mini_stop_scale"
    )
    val stopContainerColor by animateColorAsState(
        targetValue = if (stopMorphed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = tween(160),
        label = "mini_stop_bg"
    )
    val stopContentColor by animateColorAsState(
        targetValue = if (stopMorphed) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = tween(160),
        label = "mini_stop_fg"
    )
    val stopDescription = stringResource(R.string.tts_stop_content_desc)

    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = {
                if (!stopTriggered) {
                    onTogglePlayPause()
                }
            },
            interactionSource = playInteraction,
            color = playContainerColor,
            shape = RoundedCornerShape(
                topStart = playOuterCorner,
                bottomStart = playOuterCorner,
                topEnd = playInnerCorner,
                bottomEnd = playInnerCorner
            ),
            modifier = Modifier
                .width(buttonHeight)
                .height(buttonHeight)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .semantics { contentDescription = playDescription }
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = when {
                        loading -> 0
                        playing -> 1
                        else -> 2
                    },
                    transitionSpec = {
                        (fadeIn(tween(160)) + scaleIn(initialScale = 0.78f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                    },
                    label = "tts_mini_play_icon"
                ) { icon ->
                    if (icon == 0) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = playContentColor
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                if (icon == 1) R.drawable.ic_pause_rounded_24px
                                else R.drawable.ic_play_arrow_rounded_24px
                            ),
                            contentDescription = null,
                            tint = playContentColor,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }

        if (onStop != null) {
            Surface(
                onClick = {
                    if (stopTriggered) return@Surface
                    stopTriggered = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        // Let the button visibly morph into the accent circle
                        // before stopping playback and sliding the mini player away.
                        delay(150L)
                        latestOnStop?.invoke()
                        delay(300L)
                        stopTriggered = false
                    }
                },
                interactionSource = stopInteraction,
                color = stopContainerColor,
                shape = RoundedCornerShape(
                    topStart = stopInnerCorner,
                    bottomStart = stopInnerCorner,
                    topEnd = stopOuterCorner,
                    bottomEnd = stopOuterCorner
                ),
                modifier = Modifier
                    .width(buttonHeight)
                    .height(buttonHeight)
                    .graphicsLayer {
                        scaleX = stopScale
                        scaleY = stopScale
                    }
                    .semantics { contentDescription = stopDescription }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stop_rounded_24px),
                        contentDescription = null,
                        tint = stopContentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Preview(name = "Playing", widthDp = 411)
@Preview(name = "Paused", widthDp = 411)
@Preview(name = "Dark", widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MiniPlayerPreview() {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReaderTtsMiniPlayer(
                bookTitle = "Мастер и Маргарита",
                author = "Михаил Булгаков",
                playing = true,
                loading = false,
                currentPositionMs = 1_920_000L,
                totalDurationMs = 5_400_000L,
                onExpand = {},
                onPlay = {},
                onPause = {},
                onStop = {}
            )
            ReaderTtsMiniPlayer(
                bookTitle = "Дюна",
                author = "Фрэнк Герберт",
                isAudiobook = true,
                playing = false,
                loading = false,
                currentPositionMs = 3_100_000L,
                totalDurationMs = 5_400_000L,
                onExpand = {},
                onPlay = {},
                onPause = {},
                onStop = {}
            )
        }
    }
}
