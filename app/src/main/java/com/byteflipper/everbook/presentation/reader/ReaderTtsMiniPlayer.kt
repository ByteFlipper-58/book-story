/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import java.util.Locale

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
    bottomInset: Dp = 0.dp,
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
    val elapsed = miniPlayerTime(position)
    val remaining = miniPlayerTime(duration - position)
    val elapsedDescription = stringResource(R.string.tts_elapsed_time, elapsed)
    val remainingDescription = stringResource(R.string.tts_remaining_time, remaining)

    Surface(
        onClick = onExpand,
        modifier = modifier
            .fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                start = 12.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 8.dp + bottomInset
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(60.dp),
                contentAlignment = Alignment.Center
            ) {
                val ringColor = MaterialTheme.colorScheme.primary
                val trackColor = ringColor.copy(alpha = 0.15f)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        }
                ) {
                    val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(color = trackColor, style = stroke)
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        style = stroke
                    )
                }
                MiniPlayerPlayButton(
                    playing = playing,
                    loading = loading,
                    onClick = if (playing) onPause else onPlay
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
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
                Text(
                    text = bookTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE),
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onStop != null) {
                IconButton(onClick = onStop) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stop_rounded_24px),
                        contentDescription = stringResource(R.string.tts_stop_content_desc)
                    )
                }
            } else Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = elapsed,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = elapsedDescription
                    },
                    maxLines = 1
                )
                Text(
                    text = "\u2212$remaining",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = remainingDescription
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerPlayButton(
    playing: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    val description = stringResource(
        if (playing) R.string.tts_pause_content_desc else R.string.tts_play_content_desc
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "tts_mini_play_press"
    )
    val color by animateColorAsState(
        targetValue = if (playing) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.primaryContainer,
        label = "tts_mini_play_color"
    )
    val contentColor by animateColorAsState(
        targetValue = if (playing) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onPrimaryContainer,
        label = "tts_mini_play_content"
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        color = color,
        shape = CircleShape,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = when {
                    loading -> 0
                    playing -> 1
                    else -> 2
                },
                transitionSpec = {
                    (fadeIn(tween(160)) + scaleIn(initialScale = 0.8f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                },
                label = "tts_mini_play_icon"
            ) { icon ->
                if (icon == 0) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = contentColor
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (icon == 1) R.drawable.ic_pause_rounded_24px
                            else R.drawable.ic_play_arrow_rounded_24px
                        ),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

private fun miniPlayerTime(positionMs: Long): String {
    val seconds = positionMs / 1000L
    return if (seconds >= 3600L) {
        String.format(Locale.US, "%d:%02d:%02d", seconds / 3600L, seconds / 60L % 60L, seconds % 60L)
    } else {
        String.format(Locale.US, "%d:%02d", seconds / 60L, seconds % 60L)
    }
}

@Preview(name = "Compact", widthDp = 320, fontScale = 1.3f)
@Preview(name = "Phone", widthDp = 411)
@Preview(name = "Wide", widthDp = 720)
@Preview(name = "Dark", widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MiniPlayerPreview() {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        ReaderTtsMiniPlayer(
            bookTitle = "Мастер и Маргарита",
            author = "Михаил Булгаков",
            playing = true,
            loading = false,
            currentPositionMs = 1_920_000L,
            totalDurationMs = 5_400_000L,
            onExpand = {},
            onPlay = {},
            onPause = {}
        )
    }
}
