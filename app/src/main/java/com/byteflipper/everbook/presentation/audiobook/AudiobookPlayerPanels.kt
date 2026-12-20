/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import com.byteflipper.everbook.presentation.core.components.common.PlaybackIcon
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.presentation.reader.formatTtsDuration
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AudiobookBottomUtilityDock(
    speedLabel: String,
    speed: Float,
    pitchSemitones: Int,
    linkPitchToSpeed: Boolean,
    hasAudioFxActive: Boolean,
    sleepTimerMode: TtsSleepTimerMode,
    sleepTimerLabel: String,
    bookPositionMs: Long,
    compact: Boolean,
    onOpenSpeedPitchSheet: () -> Unit,
    onOpenAudioFxSheet: () -> Unit,
    onQuickBookmark: () -> Unit,
    onBookmarkWithNote: () -> Unit,
    onOpenSleepTimerSheet: () -> Unit
) {
    val dockHeight = if (compact) 38.dp else 44.dp
    val speedActive = abs(speed - 1.0f) > 0.02f || pitchSemitones != 0 || linkPitchToSpeed
    val timerActive = sleepTimerMode != TtsSleepTimerMode.OFF
    val idleTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)

    val speedInteraction = remember { MutableInteractionSource() }
    val speedPressed by speedInteraction.collectIsPressedAsState()
    val speedBg by animateColorAsState(
        targetValue = if (speedActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "ab_dock_speed_bg"
    )
    val speedFg by animateColorAsState(
        targetValue = if (speedActive) MaterialTheme.colorScheme.onSecondaryContainer else idleTint,
        animationSpec = tween(200),
        label = "ab_dock_speed_fg"
    )
    val speedScale by animateFloatAsState(
        targetValue = if (speedPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ab_dock_speed_scale"
    )

    val fxInteraction = remember { MutableInteractionSource() }
    val fxPressed by fxInteraction.collectIsPressedAsState()
    val fxBg by animateColorAsState(
        targetValue = if (hasAudioFxActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "ab_dock_fx_bg"
    )
    val fxFg by animateColorAsState(
        targetValue = if (hasAudioFxActive) MaterialTheme.colorScheme.onSecondaryContainer else idleTint,
        animationSpec = tween(200),
        label = "ab_dock_fx_fg"
    )
    val fxScale by animateFloatAsState(
        targetValue = if (fxPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ab_dock_fx_scale"
    )

    val bmInteraction = remember { MutableInteractionSource() }
    val bmPressed by bmInteraction.collectIsPressedAsState()
    val bmTint by animateColorAsState(
        targetValue = if (bmPressed) MaterialTheme.colorScheme.primary else idleTint,
        animationSpec = tween(160),
        label = "ab_dock_bm_fg"
    )
    val bmScale by animateFloatAsState(
        targetValue = if (bmPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ab_dock_bm_scale"
    )

    val timerInteraction = remember { MutableInteractionSource() }
    val timerPressed by timerInteraction.collectIsPressedAsState()
    val timerBg by animateColorAsState(
        targetValue = if (timerActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "ab_dock_timer_bg"
    )
    val timerFg by animateColorAsState(
        targetValue = if (timerActive) MaterialTheme.colorScheme.onSecondaryContainer else idleTint,
        animationSpec = tween(200),
        label = "ab_dock_timer_fg"
    )
    val timerScale by animateFloatAsState(
        targetValue = if (timerPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ab_dock_timer_scale"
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
            onClick = onOpenAudioFxSheet,
            interactionSource = fxInteraction,
            shape = CircleShape,
            color = fxBg,
            modifier = Modifier
                .height(dockHeight)
                .widthIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = fxScale
                    scaleY = fxScale
                }
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_graphic_eq),
                    contentDescription = stringResource(R.string.audiobook_audio_fx_title),
                    tint = fxFg,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .height(dockHeight)
                .widthIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = bmScale
                    scaleY = bmScale
                }
                .clip(CircleShape)
                .combinedClickable(
                    interactionSource = bmInteraction,
                    indication = LocalIndication.current,
                    onClick = onQuickBookmark,
                    onLongClick = onBookmarkWithNote
                )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bookmark_add),
                    contentDescription = stringResource(
                        R.string.audiobook_bookmark_at_format,
                        formatTtsDuration(bookPositionMs)
                    ),
                    tint = bmTint,
                    modifier = Modifier.size(22.dp)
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
                    painter = painterResource(R.drawable.ic_timer_rounded_24px),
                    contentDescription = stringResource(R.string.tts_sleep_timer_title),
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

@Composable
internal fun AudiobookTransportControls(
    backSeconds: Int,
    forwardSeconds: Int,
    playing: Boolean,
    loading: Boolean,
    hasMultipleChapters: Boolean,
    compactWidth: Boolean,
    compactHeight: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onChangeSeekSteps: (backSeconds: Int, forwardSeconds: Int) -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit
) {
    val pickerState = rememberSeekStepPickerState()

    val compact = compactWidth || compactHeight
    val chapterBtnSize = if (compact) 42.dp else 46.dp
    val skipBtnSize = if (compact) 50.dp else 56.dp
    val playBtnSize = if (compact) 64.dp else 72.dp
    val spacing = if (compactWidth) 10.dp else 14.dp

    val playContainerColor by animateColorAsState(
        targetValue = if (playing) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(220),
        label = "audiobook_play_bg"
    )
    val playContentColor by animateColorAsState(
        targetValue = if (playing) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(220),
        label = "audiobook_play_fg"
    )
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val baseCorner = if (playing) playBtnSize * 0.28f else playBtnSize / 2f
    val playCorner by animateDpAsState(
        targetValue = if (playPressed) (baseCorner - 6.dp).coerceAtLeast(8.dp) else baseCorner,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "audiobook_play_corner"
    )
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "audiobook_play_scale"
    )
    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val backCorner by animateDpAsState(
        targetValue = if (backPressed || pickerState.activeTarget == SeekStepPickerTarget.BACK) 16.dp else skipBtnSize / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "audiobook_back_corner"
    )
    val fwdInteraction = remember { MutableInteractionSource() }
    val fwdPressed by fwdInteraction.collectIsPressedAsState()
    val fwdCorner by animateDpAsState(
        targetValue = if (fwdPressed || pickerState.activeTarget == SeekStepPickerTarget.FORWARD) 16.dp else skipBtnSize / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "audiobook_fwd_corner"
    )

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        SeekStepFloatingPill(
            pickerState = pickerState,
            backSeconds = backSeconds,
            forwardSeconds = forwardSeconds,
            onChangeSeekSteps = onChangeSeekSteps
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)
        ) {
            if (hasMultipleChapters) {
                Surface(
                    onClick = onPreviousChapter,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.size(chapterBtnSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous_rounded_24px),
                            contentDescription = stringResource(R.string.tts_previous_chapter_content_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            SeekStepTransportButton(
                target = SeekStepPickerTarget.BACK,
                seconds = backSeconds,
                buttonSize = skipBtnSize,
                iconSize = if (compact) 26.dp else 28.dp,
                pickerState = pickerState,
                interactionSource = backInteraction,
                cornerRadius = backCorner,
                onTap = onSeekBack
            )

            Surface(
                onClick = onTogglePlayPause,
                interactionSource = playInteraction,
                shape = RoundedCornerShape(playCorner),
                color = playContainerColor,
                modifier = Modifier
                    .size(playBtnSize)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PlaybackIcon(loading, playing, compact, playContentColor)
                }
            }

            SeekStepTransportButton(
                target = SeekStepPickerTarget.FORWARD,
                seconds = forwardSeconds,
                buttonSize = skipBtnSize,
                iconSize = if (compact) 26.dp else 28.dp,
                pickerState = pickerState,
                interactionSource = fwdInteraction,
                cornerRadius = fwdCorner,
                onTap = onSeekForward
            )

            if (hasMultipleChapters) {
                Surface(
                    onClick = onNextChapter,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.size(chapterBtnSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next_rounded_24px),
                            contentDescription = stringResource(R.string.tts_next_chapter_content_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AudiobookBookmarkNoteDialog(
    editingBookmark: AudiobookBookmark?,
    currentPositionMs: Long,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var noteText by remember(editingBookmark?.id) {
        mutableStateOf(editingBookmark?.note.orEmpty())
    }
    val timestamp = formatTtsDuration(editingBookmark?.bookPositionMs ?: currentPositionMs)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingBookmark != null) {
                    stringResource(R.string.edit_annotation)
                } else {
                    stringResource(R.string.audiobook_bookmark_at_format, timestamp)
                }
            )
        },
        text = {
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = { Text(stringResource(R.string.audiobook_bookmark_note_hint)) },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(noteText) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
