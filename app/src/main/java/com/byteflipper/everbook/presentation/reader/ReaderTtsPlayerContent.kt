/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.reader.ReaderText.Chapter
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private data class SpeakableLyricEntry(
    val readerTextIndex: Int,
    val text: String,
    val isChapter: Boolean
)

@Composable
internal fun FullscreenLyricsView(
    text: List<ReaderText>,
    ttsPlaying: Boolean,
    ttsSpokenIndex: Int?,
    ttsCharStart: Int?,
    ttsCharEnd: Int?,
    compactHeight: Boolean,
    onSeekToReaderIndex: (Int) -> Unit
) {
    val entries = remember(text) {
        text.mapIndexedNotNull { idx, item ->
            when (item) {
                is Chapter -> item.title.takeIf { it.isNotBlank() }?.let {
                    SpeakableLyricEntry(readerTextIndex = idx, text = it, isChapter = true)
                }

                is ReaderText.Text -> item.line.text.takeIf { it.isNotBlank() }?.let {
                    SpeakableLyricEntry(readerTextIndex = idx, text = it, isChapter = false)
                }

                else -> null
            }
        }
    }

    val activePos = remember(entries, ttsSpokenIndex) {
        if (entries.isEmpty()) {
            -1
        } else {
            val target = ttsSpokenIndex ?: 0
            entries.indexOfFirst { it.readerTextIndex == target }
                .takeIf { it >= 0 }
                ?: entries.indexOfLast { it.readerTextIndex <= target }.coerceAtLeast(0)
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var hasPerformedInitialScroll by remember { mutableStateOf(false) }

    LaunchedEffect(activePos, entries.size) {
        if (activePos !in entries.indices) return@LaunchedEffect
        val viewportHeight = listState.layoutInfo.viewportSize.height
        val centerOffset = -(viewportHeight / 4).coerceAtLeast(0)
        if (!hasPerformedInitialScroll) {
            listState.scrollToItem(index = activePos, scrollOffset = centerOffset)
            hasPerformedInitialScroll = true
        } else if (!listState.isScrollInProgress) {
            listState.animateScrollToItem(index = activePos, scrollOffset = centerOffset)
        }
    }

    if (entries.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(id = R.string.tts_no_speakable_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val isActiveVisible by remember(activePos, entries.size) {
        derivedStateOf {
            if (activePos !in entries.indices) {
                true
            } else {
                listState.layoutInfo.visibleItemsInfo.any { it.index == activePos }
            }
        }
    }

    val edgeFadeBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.07f to Color.Black,
            0.91f to Color.Black,
            1.0f to Color.Transparent
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = edgeFadeBrush,
                        blendMode = BlendMode.DstIn
                    )
                },
            contentPadding = PaddingValues(
                horizontal = 6.dp,
                vertical = if (compactHeight) 18.dp else 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 6.dp else 10.dp)
        ) {
            itemsIndexed(
                items = entries,
                key = { _, item -> item.readerTextIndex }
            ) { index, entry ->
                val isActive = index == activePos
                val distance = if (activePos >= 0) abs(index - activePos) else 1

                val targetAlpha = when {
                    isActive -> 1f
                    distance == 1 -> 0.55f
                    else -> 0.32f
                }
                val itemAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(220),
                    label = "lyrics_item_alpha"
                )

                val activeCardTarget = when {
                    isActive && ttsPlaying -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    isActive -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> Color.Transparent
                }
                val cardColor by animateColorAsState(
                    targetValue = activeCardTarget,
                    animationSpec = tween(220),
                    label = "lyrics_item_bg"
                )
                val primaryColor = MaterialTheme.colorScheme.primary
                val onSurfaceColor = MaterialTheme.colorScheme.onSurface

                if (entry.isChapter && !isActive) {
                    Surface(
                        onClick = { onSeekToReaderIndex(entry.readerTextIndex) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = itemAlpha }
                    ) {
                        Text(
                            text = entry.text.uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.2.sp
                            ),
                            color = primaryColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    Surface(
                        onClick = { onSeekToReaderIndex(entry.readerTextIndex) },
                        shape = RoundedCornerShape(24.dp),
                        color = cardColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeDisplayText = remember(
                            entry.text,
                            isActive,
                            ttsCharStart,
                            ttsCharEnd,
                            primaryColor,
                            onSurfaceColor
                        ) {
                            buildLyricsAnnotatedText(
                                raw = entry.text,
                                isActive = isActive,
                                charStart = ttsCharStart,
                                charEnd = ttsCharEnd,
                                highlightWordColor = primaryColor,
                                defaultColor = onSurfaceColor
                            )
                        }

                        Text(
                            text = activeDisplayText,
                            style = when {
                                entry.isChapter -> MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 25.sp
                                )

                                isActive -> MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (compactHeight) 18.sp else 20.sp,
                                    lineHeight = if (compactHeight) 25.sp else 29.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                else -> MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = if (compactHeight) 15.sp else 16.5.sp,
                                    lineHeight = if (compactHeight) 21.sp else 24.sp
                                )
                            },
                            textAlign = if (entry.isChapter) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 20.dp,
                                    vertical = if (isActive) 16.dp else 6.dp
                                )
                                .graphicsLayer { alpha = itemAlpha }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isActiveVisible && activePos in entries.indices,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Surface(
                onClick = {
                    coroutineScope.launch {
                        val viewportHeight = listState.layoutInfo.viewportSize.height
                        val centerOffset = -(viewportHeight / 4).coerceAtLeast(0)
                        listState.animateScrollToItem(index = activePos, scrollOffset = centerOffset)
                    }
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shadowElevation = 4.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_play_arrow_rounded_24px),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.tts_fullscreen_now_playing),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
internal fun FullscreenTtsBottomUtilityDock(
    speedLabel: String,
    ttsRate: Float,
    pitchSemitones: Int,
    linkPitchToSpeed: Boolean,
    voiceLabel: String,
    sleepTimerMode: TtsSleepTimerMode,
    sleepTimerLabel: String,
    compact: Boolean,
    onOpenSpeedPitchSheet: () -> Unit,
    onOpenVoiceSelection: () -> Unit,
    onOpenSleepTimerSheet: () -> Unit
) {
    val dockHeight = if (compact) 38.dp else 44.dp
    val speedActive = abs(ttsRate - 1.0f) > 0.02f || pitchSemitones != 0 || linkPitchToSpeed
    val timerActive = sleepTimerMode != TtsSleepTimerMode.OFF
    val idleTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)

    val speedInteraction = remember { MutableInteractionSource() }
    val speedPressed by speedInteraction.collectIsPressedAsState()
    val speedBg by animateColorAsState(
        targetValue = if (speedActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "tts_dock_speed_bg"
    )
    val speedFg by animateColorAsState(
        targetValue = if (speedActive) MaterialTheme.colorScheme.onSecondaryContainer else idleTint,
        animationSpec = tween(200),
        label = "tts_dock_speed_fg"
    )
    val speedScale by animateFloatAsState(
        targetValue = if (speedPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tts_dock_speed_scale"
    )

    val voiceInteraction = remember { MutableInteractionSource() }
    val voicePressed by voiceInteraction.collectIsPressedAsState()
    val voiceScale by animateFloatAsState(
        targetValue = if (voicePressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tts_dock_voice_scale"
    )

    val timerInteraction = remember { MutableInteractionSource() }
    val timerPressed by timerInteraction.collectIsPressedAsState()
    val timerBg by animateColorAsState(
        targetValue = if (timerActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "tts_dock_timer_bg"
    )
    val timerFg by animateColorAsState(
        targetValue = if (timerActive) MaterialTheme.colorScheme.onSecondaryContainer else idleTint,
        animationSpec = tween(200),
        label = "tts_dock_timer_fg"
    )
    val timerScale by animateFloatAsState(
        targetValue = if (timerPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tts_dock_timer_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Surface(
            onClick = onOpenSpeedPitchSheet,
            interactionSource = speedInteraction,
            shape = CircleShape,
            color = speedBg,
            modifier = Modifier
                .height(dockHeight)
                .widthIn(min = 52.dp)
                .graphicsLayer {
                    scaleX = speedScale
                    scaleY = speedScale
                }
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${speedLabel}x",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = speedFg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            onClick = onOpenVoiceSelection,
            interactionSource = voiceInteraction,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            modifier = Modifier
                .height(dockHeight)
                .widthIn(max = 188.dp)
                .graphicsLayer {
                    scaleX = voiceScale
                    scaleY = voiceScale
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_person_rounded_24px),
                    contentDescription = stringResource(id = R.string.tts_voice_option),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = voiceLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        Surface(
            onClick = onOpenSleepTimerSheet,
            interactionSource = timerInteraction,
            shape = CircleShape,
            color = timerBg,
            modifier = Modifier
                .height(dockHeight)
                .widthIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = timerScale
                    scaleY = timerScale
                }
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (timerActive) 13.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_timer_rounded_24px),
                    contentDescription = stringResource(id = R.string.tts_sleep_timer_title),
                    tint = timerFg,
                    modifier = Modifier.size(21.dp)
                )
                if (timerActive) {
                    Text(
                        text = sleepTimerLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = timerFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private fun buildLyricsAnnotatedText(
    raw: String,
    isActive: Boolean,
    charStart: Int?,
    charEnd: Int?,
    highlightWordColor: Color,
    defaultColor: Color
): AnnotatedString {
    if (!isActive || charStart == null || charEnd == null || charEnd <= charStart || charStart >= raw.length) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = defaultColor)) {
                append(raw)
            }
        }
    }
    val safeStart = charStart.coerceIn(0, raw.length)
    val safeEnd = charEnd.coerceIn(safeStart, raw.length)
    return buildAnnotatedString {
        if (safeStart > 0) {
            withStyle(SpanStyle(color = defaultColor)) {
                append(raw.substring(0, safeStart))
            }
        }
        if (safeEnd > safeStart) {
            withStyle(
                SpanStyle(
                    color = highlightWordColor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(raw.substring(safeStart, safeEnd))
            }
        }
        if (safeEnd < raw.length) {
            withStyle(SpanStyle(color = defaultColor.copy(alpha = 0.5f))) {
                append(raw.substring(safeEnd))
            }
        }
    }
}

fun formatTtsDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}
