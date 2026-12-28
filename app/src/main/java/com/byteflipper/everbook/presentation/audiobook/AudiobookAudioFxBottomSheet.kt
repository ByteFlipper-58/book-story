/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import kotlin.math.roundToInt

private val BOOST_DB_PRESETS = listOf(0, 3, 6, 9, 12, 15)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerAudioFxBottomSheet(
    skipSilence: Boolean,
    boostDb: Int,
    onToggleSkipSilence: (Boolean) -> Unit,
    onChangeBoostDb: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val isModified = skipSilence || boostDb > 0
    val offText = stringResource(R.string.tts_sleep_timer_off)
    val onText = stringResource(R.string.audiobook_audio_fx_on)
    val silenceValueText = if (skipSilence) onText else offText
    val boostValueText = if (boostDb == 0) offText else "+$boostDb dB"
    val boostOptions = BOOST_DB_PRESETS.map { preset ->
        ConnectedPresetOption(
            key = preset,
            label = if (preset == 0) offText else "+$preset dB",
            selected = boostDb == preset,
            onClick = { onChangeBoostDb(preset) }
        )
    }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp >= 560 && configuration.screenWidthDp > configuration.screenHeightDp

    val silenceBadgeBg by animateColorAsState(
        targetValue = if (skipSilence) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(200),
        label = "audio_fx_silence_badge_bg"
    )
    val silenceBadgeFg by animateColorAsState(
        targetValue = if (skipSilence) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "audio_fx_silence_badge_fg"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetGesturesEnabled = true,
        skipPartiallyExpanded = true,
        sheetMaxWidth = if (isLandscape) 780.dp else BottomSheetDefaults.SheetMaxWidth,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isLandscape) 8.dp else 12.dp, bottom = if (isLandscape) 2.dp else 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
            }
        }
    ) {
        if (isLandscape) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.audiobook_audio_fx_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onReset,
                        enabled = isModified,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_restart_alt_rounded_24px),
                            contentDescription = stringResource(R.string.audiobook_speed_pitch_reset),
                            tint = if (isModified) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Natural snug height with equal-height left & right cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left column: Skip Silence card
                    val silenceCardShape = RoundedCornerShape(22.dp)
                    Surface(
                        shape = silenceCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(silenceCardShape)
                            .clickable { onToggleSkipSilence(!skipSilence) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = silenceBadgeBg,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_graphic_eq),
                                                contentDescription = null,
                                                tint = silenceBadgeFg,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.audiobook_audio_fx_silence_short).uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AudioFxInlineValue(
                                    numericKey = if (skipSilence) 1 else 0,
                                    valueText = silenceValueText,
                                    accented = skipSilence
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.audiobook_skip_silence),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.audiobook_skip_silence_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = skipSilence,
                                    onCheckedChange = onToggleSkipSilence
                                )
                            }
                        }
                    }

                    // Right column: Volume Boost card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_volume_up),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.audiobook_volume_boost).uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AudioFxInlineValue(
                                    numericKey = boostDb,
                                    valueText = boostValueText,
                                    accented = boostDb > 0
                                )
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                BoostTickedBarSlider(
                                    boostDb = boostDb,
                                    onChangeBoostDb = onChangeBoostDb,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "0 dB",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "+5 dB",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "+10 dB",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "+15 dB",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            ExpressiveConnectedPresetRow(
                                options = boostOptions,
                                compact = true,
                                unselectedColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.audiobook_sleep_overline).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.audiobook_audio_fx_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = onReset,
                        enabled = isModified
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_restart_alt_rounded_24px),
                            contentDescription = stringResource(R.string.audiobook_speed_pitch_reset),
                            tint = if (isModified) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Two live readout tiles (SILENCE | BOOST) matching Speed & Pitch sheet
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AudioFxReadoutTile(
                        label = stringResource(R.string.audiobook_audio_fx_silence_short).uppercase(),
                        numericKey = if (skipSilence) 1 else 0,
                        valueText = silenceValueText,
                        accented = skipSilence,
                        modifier = Modifier.weight(1f)
                    )

                    AudioFxReadoutTile(
                        label = stringResource(R.string.audiobook_audio_fx_boost_short).uppercase(),
                        numericKey = boostDb,
                        valueText = boostValueText,
                        accented = boostDb > 0,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Skip Silence expressive toggle card
                val silenceCardShape = RoundedCornerShape(22.dp)
                Surface(
                    shape = silenceCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(silenceCardShape)
                        .clickable { onToggleSkipSilence(!skipSilence) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = silenceBadgeBg,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_graphic_eq),
                                    contentDescription = null,
                                    tint = silenceBadgeFg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.audiobook_skip_silence),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.audiobook_skip_silence_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = skipSilence,
                            onCheckedChange = onToggleSkipSilence
                        )
                    }
                }

                // Volume Boost card with ticked expressive bar slider + preset chips
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_volume_up),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.audiobook_volume_boost).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        BoostTickedBarSlider(
                            boostDb = boostDb,
                            onChangeBoostDb = onChangeBoostDb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "0 dB",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+5 dB",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+10 dB",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+15 dB",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ExpressiveConnectedPresetRow(
                            options = boostOptions,
                            compact = false,
                            unselectedColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioFxInlineValue(
    numericKey: Int,
    valueText: String,
    accented: Boolean
) {
    val valueColor by animateColorAsState(
        targetValue = if (accented) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(200),
        label = "audio_fx_inline_color"
    )
    AnimatedContent(
        targetState = numericKey to valueText,
        transitionSpec = {
            val dir = if (targetState.first >= initialState.first) 1 else -1
            (slideInVertically(tween(180, easing = FastOutSlowInEasing)) { dir * (it / 2) } +
                fadeIn(tween(140)) +
                scaleIn(tween(180), initialScale = 0.9f)) togetherWith
                (slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { -dir * (it / 2) } +
                    fadeOut(tween(110)) +
                    scaleOut(tween(150), targetScale = 0.9f)) using
                SizeTransform(clip = false)
        },
        label = "audio_fx_inline_val"
    ) { (_, text) ->
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun AudioFxReadoutTile(
    label: String,
    numericKey: Int,
    valueText: String,
    accented: Boolean,
    modifier: Modifier = Modifier
) {
    val valueColor by animateColorAsState(
        targetValue = if (accented) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(200),
        label = "audio_fx_readout_color"
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            AnimatedContent(
                targetState = numericKey to valueText,
                transitionSpec = {
                    val dir = if (targetState.first >= initialState.first) 1 else -1
                    (slideInVertically(tween(180, easing = FastOutSlowInEasing)) { dir * (it / 2) } +
                        fadeIn(tween(140)) +
                        scaleIn(tween(180), initialScale = 0.9f)) togetherWith
                        (slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { -dir * (it / 2) } +
                            fadeOut(tween(110)) +
                            scaleOut(tween(150), targetScale = 0.9f)) using
                        SizeTransform(clip = false)
                },
                label = "audio_fx_readout_val"
            ) { (_, text) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = valueColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BoostTickedBarSlider(
    boostDb: Int,
    onChangeBoostDb: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentBoost by rememberUpdatedState(boostDb)
    val currentOnChange by rememberUpdatedState(onChangeBoostDb)

    val animatedFraction by animateFloatAsState(
        targetValue = (boostDb / 15f).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "boost_bar_fraction"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeFillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.52f)
    val handleColor = MaterialTheme.colorScheme.primary
    val majorTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val minorTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)

    fun dispatchX(x: Float, width: Float) {
        val inset = 8f
        val usable = (width - inset * 2f).coerceAtLeast(1f)
        val frac = ((x - inset) / usable).coerceIn(0f, 1f)
        val next = (frac * 15f).roundToInt().coerceIn(0, 15)
        if (next != currentBoost) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnChange(next)
        }
    }

    Canvas(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset -> dispatchX(offset.x, size.width.toFloat()) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> dispatchX(offset.x, size.width.toFloat()) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dispatchX(change.position.x, size.width.toFloat())
                    }
                )
            }
    ) {
        val inset = 6.dp.toPx()
        val usable = (size.width - inset * 2f).coerceAtLeast(1f)
        val cy = size.height / 2f
        val barHeight = 5.dp.toPx()

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(inset, cy - barHeight / 2f),
            size = Size(usable, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )

        // 16 discrete dB ticks (0..+15 dB), major ticks every 5 dB
        for (i in 0..15) {
            val frac = i / 15f
            val tx = inset + usable * frac
            val isMajor = i % 5 == 0
            val halfH = if (isMajor) 8.dp.toPx() else 5.dp.toPx()
            drawLine(
                color = if (isMajor) majorTickColor else minorTickColor,
                start = Offset(tx, cy - halfH),
                end = Offset(tx, cy + halfH),
                strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val handleX = inset + usable * animatedFraction
        val segWidth = (handleX - inset).coerceAtLeast(0f)
        if (segWidth > 1f) {
            drawRoundRect(
                color = activeFillColor,
                topLeft = Offset(inset, cy - barHeight / 2f),
                size = Size(segWidth, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
            )
        }

        val handleW = 6.dp.toPx()
        val handleH = 26.dp.toPx()
        drawRoundRect(
            color = handleColor,
            topLeft = Offset(handleX - handleW / 2f, cy - handleH / 2f),
            size = Size(handleW, handleH),
            cornerRadius = CornerRadius(handleW / 2f, handleW / 2f)
        )
    }
}
