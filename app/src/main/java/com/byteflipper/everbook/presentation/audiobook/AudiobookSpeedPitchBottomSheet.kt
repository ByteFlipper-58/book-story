/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SPEED_CENTER = 1.00f
val DEFAULT_PLAYER_SPEED_PRESETS = listOf(
    0.50f, 0.75f, 0.90f, 1.00f, 1.10f, 1.25f, 1.50f, 1.75f, 2.00f, 2.50f, 3.00f
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSpeedPitchBottomSheet(
    speed: Float,
    pitchSemitones: Int,
    linkPitchToSpeed: Boolean,
    minSpeed: Float = 0.25f,
    maxSpeed: Float = 3.00f,
    speedPresets: List<Float> = DEFAULT_PLAYER_SPEED_PRESETS,
    onChangeSpeed: (Float) -> Unit,
    onChangePitchSemitones: (Int) -> Unit,
    onToggleLinkPitchToSpeed: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val isModified = abs(speed - 1.0f) > 0.01f || pitchSemitones != 0 || linkPitchToSpeed
    val locale = Locale.getDefault()
    val speedFormatted = String.format(locale, "%.2f\u00D7", speed)
    val pitchFormatted = AudiobookTimeline.formatSemitones(pitchSemitones)
    val visiblePresets = remember(speedPresets, minSpeed, maxSpeed) {
        speedPresets.filter { it in minSpeed..maxSpeed }
    }
    val presetOptions = visiblePresets.map { preset ->
        ConnectedPresetOption(
            key = preset,
            label = String.format(locale, "%.2f\u00D7", preset),
            selected = abs(speed - preset) < 0.024f,
            onClick = { onChangeSpeed(preset) }
        )
    }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp >= 560 && configuration.screenWidthDp > configuration.screenHeightDp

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
                        text = stringResource(R.string.audiobook_speed_and_pitch_title),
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

                // Natural snug height with pixel-equalized left & right columns
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left column: Speed card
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
                                        painter = painterResource(R.drawable.ic_speed),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.audiobook_speed_label).uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                InlineRollingValue(
                                    numericKey = (speed * 100f).roundToInt(),
                                    valueText = speedFormatted
                                )
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SpeedCenteredBarSlider(
                                    speed = speed,
                                    minSpeed = minSpeed,
                                    maxSpeed = maxSpeed,
                                    onChangeSpeed = onChangeSpeed,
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
                                        text = String.format(locale, "%.2f\u00D7", minSpeed),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(locale, "%.2f\u00D7", SPEED_CENTER),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(locale, "%.2f\u00D7", maxSpeed),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            ExpressiveConnectedPresetRow(
                                options = presetOptions,
                                compact = true,
                                unselectedColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            )
                        }
                    }

                    // Right column: Pitch card + Link pitch to speed toggle card
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.26f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .alpha(if (linkPitchToSpeed) 0.55f else 1f),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_tune_rounded_24px),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.audiobook_pitch_label).uppercase(),
                                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (linkPitchToSpeed) {
                                            Text(
                                                text = "· ${stringResource(R.string.audiobook_pitch_vinyl_badge)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    InlineRollingValue(
                                        numericKey = pitchSemitones,
                                        valueText = pitchFormatted
                                    )
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PitchTickedBarSlider(
                                        semitones = pitchSemitones,
                                        onChangeSemitones = onChangePitchSemitones,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "\u221212 st",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "0 st",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "+12 st",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        val linkCardShape = RoundedCornerShape(20.dp)
                        Surface(
                            shape = linkCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.92f)
                                .clip(linkCardShape)
                                .clickable { onToggleLinkPitchToSpeed(!linkPitchToSpeed) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.audiobook_link_pitch_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.audiobook_link_pitch_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = linkPitchToSpeed,
                                    onCheckedChange = onToggleLinkPitchToSpeed
                                )
                            }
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
                            text = stringResource(R.string.audiobook_speed_and_pitch_title),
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

                // Two side-by-side live readout tiles (SPEED | PITCH)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReadoutTileCard(
                        label = stringResource(R.string.audiobook_speed_label).uppercase(),
                        numericKey = (speed * 100f).roundToInt(),
                        valueText = speedFormatted,
                        subtitle = null,
                        modifier = Modifier.weight(1f)
                    )

                    ReadoutTileCard(
                        label = stringResource(R.string.audiobook_pitch_label).uppercase(),
                        numericKey = pitchSemitones,
                        valueText = pitchFormatted,
                        subtitle = if (linkPitchToSpeed) {
                            stringResource(R.string.audiobook_pitch_vinyl_badge)
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Speed control card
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
                                painter = painterResource(R.drawable.ic_speed),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.audiobook_speed_label).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        SpeedCenteredBarSlider(
                            speed = speed,
                            minSpeed = minSpeed,
                            maxSpeed = maxSpeed,
                            onChangeSpeed = onChangeSpeed,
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
                                text = String.format(locale, "%.2f\u00D7", minSpeed),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(locale, "%.2f\u00D7", SPEED_CENTER),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(locale, "%.2f\u00D7", maxSpeed),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ExpressiveConnectedPresetRow(
                            options = presetOptions,
                            compact = false,
                            unselectedColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        )
                    }
                }

                // Pitch control card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .alpha(if (linkPitchToSpeed) 0.55f else 1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tune_rounded_24px),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.audiobook_pitch_label).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        PitchTickedBarSlider(
                            semitones = pitchSemitones,
                            onChangeSemitones = onChangePitchSemitones,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "\u221212 st",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "0 st",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+12 st",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Link pitch to speed (Vinyl mode) toggle card
                val linkCardShape = RoundedCornerShape(22.dp)
                Surface(
                    shape = linkCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(linkCardShape)
                        .clickable { onToggleLinkPitchToSpeed(!linkPitchToSpeed) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.audiobook_link_pitch_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.audiobook_link_pitch_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = linkPitchToSpeed,
                            onCheckedChange = onToggleLinkPitchToSpeed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineRollingValue(
    numericKey: Int,
    valueText: String
) {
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
        label = "speed_pitch_inline_readout"
    ) { (_, text) ->
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

@Composable
private fun ReadoutTileCard(
    label: String,
    numericKey: Int,
    valueText: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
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
                label = "speed_pitch_readout"
            ) { (_, text) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Piecewise centered speed bar where 1.00x sits cleanly at 50% (left half [minSpeed]..1.00x,
 * right half 1.00x..[maxSpeed]) with a vertical Material 3 Expressive pill handle.
 */
@Composable
private fun SpeedCenteredBarSlider(
    speed: Float,
    minSpeed: Float,
    maxSpeed: Float,
    onChangeSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentSpeed by rememberUpdatedState(speed)
    val currentMin by rememberUpdatedState(minSpeed)
    val currentMax by rememberUpdatedState(maxSpeed)
    val currentOnChange by rememberUpdatedState(onChangeSpeed)

    fun speedToFraction(s: Float): Float {
        val lo = currentMin
        val hi = currentMax
        val c = s.coerceIn(lo, hi)
        return if (c <= SPEED_CENTER) {
            ((c - lo) / (SPEED_CENTER - lo).coerceAtLeast(0.01f)) * 0.5f
        } else {
            0.5f + ((c - SPEED_CENTER) / (hi - SPEED_CENTER).coerceAtLeast(0.01f)) * 0.5f
        }
    }

    fun fractionToSpeed(f: Float): Float {
        val lo = currentMin
        val hi = currentMax
        val clamped = f.coerceIn(0f, 1f)
        val raw = if (clamped <= 0.5f) {
            lo + (clamped / 0.5f) * (SPEED_CENTER - lo)
        } else {
            SPEED_CENTER + ((clamped - 0.5f) / 0.5f) * (hi - SPEED_CENTER)
        }
        return ((raw * 20f).roundToInt() / 20f).coerceIn(lo, hi)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = speedToFraction(speed),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "speed_bar_fraction"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeFillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    val handleColor = MaterialTheme.colorScheme.primary
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    fun dispatchX(x: Float, width: Float) {
        val inset = 8f
        val usable = (width - inset * 2f).coerceAtLeast(1f)
        val frac = ((x - inset) / usable).coerceIn(0f, 1f)
        val next = fractionToSpeed(frac)
        if (abs(next - currentSpeed) >= 0.02f) {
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
        val barHeight = 6.dp.toPx()

        // Base track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(inset, cy - barHeight / 2f),
            size = Size(usable, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )

        // End & center ticks
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val tx = inset + usable * frac
            val halfH = if (frac == 0.5f) 8.dp.toPx() else 6.dp.toPx()
            drawLine(
                color = tickColor,
                start = Offset(tx, cy - halfH),
                end = Offset(tx, cy + halfH),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Active fill between 1.00x center and current handle
        val centerX = inset + usable * 0.5f
        val handleX = inset + usable * animatedFraction
        val segLeft = minOf(centerX, handleX)
        val segWidth = abs(handleX - centerX)
        if (segWidth > 1f) {
            drawRoundRect(
                color = activeFillColor,
                topLeft = Offset(segLeft, cy - barHeight / 2f),
                size = Size(segWidth, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
            )
        }

        // Expressive vertical pill handle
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

/**
 * 25-tick discrete semitone bar slider (-12 st .. 0 st .. +12 st) matching the reference screenshot.
 */
@Composable
private fun PitchTickedBarSlider(
    semitones: Int,
    onChangeSemitones: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentSemitones by rememberUpdatedState(semitones)
    val currentOnChange by rememberUpdatedState(onChangeSemitones)

    val animatedFraction by animateFloatAsState(
        targetValue = ((semitones + 12) / 24f).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pitch_bar_fraction"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeFillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    val handleColor = MaterialTheme.colorScheme.primary
    val majorTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val minorTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)

    fun dispatchX(x: Float, width: Float) {
        val inset = 8f
        val usable = (width - inset * 2f).coerceAtLeast(1f)
        val frac = ((x - inset) / usable).coerceIn(0f, 1f)
        val next = (frac * 24f).roundToInt().coerceIn(0, 24) - 12
        if (next != currentSemitones) {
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

        // 25 discrete semitone ticks (-12..+12)
        for (i in 0..24) {
            val frac = i / 24f
            val tx = inset + usable * frac
            val isMajor = i % 6 == 0
            val halfH = if (isMajor) 8.dp.toPx() else 5.dp.toPx()
            drawLine(
                color = if (isMajor) majorTickColor else minorTickColor,
                start = Offset(tx, cy - halfH),
                end = Offset(tx, cy + halfH),
                strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val centerX = inset + usable * 0.5f
        val handleX = inset + usable * animatedFraction
        val segLeft = minOf(centerX, handleX)
        val segWidth = abs(handleX - centerX)
        if (segWidth > 1f) {
            drawRoundRect(
                color = activeFillColor,
                topLeft = Offset(segLeft, cy - barHeight / 2f),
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
