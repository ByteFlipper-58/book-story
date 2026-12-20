/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_SLEEP_MINUTES = 120

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSleepTimerBottomSheet(
    currentMode: TtsSleepTimerMode,
    currentMinutes: Int,
    currentRemainingSeconds: Int,
    initialFinishChapter: Boolean,
    initialFadeOut: Boolean,
    initialShakeToExtend: Boolean,
    hasMultipleChapters: Boolean,
    onStart: (minutes: Int, finishChapter: Boolean, fadeOut: Boolean, shakeToExtend: Boolean) -> Unit,
    onCancelActiveTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val isTimerActive = currentMode != TtsSleepTimerMode.OFF
    val isMinutesRunning = currentMode == TtsSleepTimerMode.MINUTES && currentRemainingSeconds > 0

    var userEdited by remember { mutableStateOf(false) }
    var editedMinutes by remember {
        mutableIntStateOf(
            when (currentMode) {
                TtsSleepTimerMode.MINUTES -> ((currentRemainingSeconds + 59) / 60).coerceIn(1, MAX_SLEEP_MINUTES)
                TtsSleepTimerMode.END_OF_CHAPTER -> 0
                TtsSleepTimerMode.OFF -> currentMinutes.coerceIn(5, MAX_SLEEP_MINUTES)
            }
        )
    }
    var finishChapter by remember {
        mutableStateOf(
            if (currentMode == TtsSleepTimerMode.END_OF_CHAPTER) true else initialFinishChapter
        )
    }
    var fadeOut by remember { mutableStateOf(initialFadeOut) }
    var shakeToExtend by remember { mutableStateOf(initialShakeToExtend) }

    // While a timer is actively counting down and the user hasn't edited the dial yet,
    // keep the dial and readout synchronized live with the running timer.
    val liveRemainingMinutes = if (isMinutesRunning) {
        ((currentRemainingSeconds + 59) / 60).coerceIn(1, MAX_SLEEP_MINUTES)
    } else {
        0
    }
    val showingLiveCountdown = isMinutesRunning && !userEdited
    val displayedMinutes = if (showingLiveCountdown) liveRemainingMinutes else editedMinutes
    val dialFractionMinutes = if (showingLiveCountdown) {
        (currentRemainingSeconds / 60f).coerceIn(0f, MAX_SLEEP_MINUTES.toFloat())
    } else {
        editedMinutes.toFloat()
    }

    val context = LocalContext.current
    val stopTimeFormatted = remember(showingLiveCountdown, currentRemainingSeconds, editedMinutes) {
        val offsetMs = when {
            showingLiveCountdown -> currentRemainingSeconds * 1000L
            editedMinutes > 0 -> editedMinutes * 60_000L
            else -> 0L
        }
        if (offsetMs <= 0L) ""
        else DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() + offsetMs))
    }

    val presets = remember { listOf(5, 10, 15, 30, 45, 60, 90, 120) }
    val canStart = displayedMinutes > 0 || (finishChapter && hasMultipleChapters)
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp >= 560 && configuration.screenWidthDp > configuration.screenHeightDp

    val add5Label = stringResource(R.string.audiobook_sleep_add_5m)
    val presetButtons = buildList {
        if (isMinutesRunning) {
            add(
                ConnectedPresetOption(
                    key = "add_5",
                    label = add5Label,
                    selected = false,
                    accent = true,
                    onClick = {
                        val base = if (userEdited) editedMinutes else liveRemainingMinutes
                        val extended = (base + 5).coerceAtMost(MAX_SLEEP_MINUTES)
                        userEdited = true
                        editedMinutes = extended
                    }
                )
            )
        }
        presets.forEach { presetMin ->
            add(
                ConnectedPresetOption(
                    key = presetMin,
                    label = formatPresetLabel(presetMin),
                    selected = !showingLiveCountdown && editedMinutes == presetMin,
                    accent = false,
                    onClick = {
                        userEdited = true
                        editedMinutes = presetMin
                    }
                )
            )
        }
    }

    val primaryLabel = when {
        isTimerActive && !userEdited -> stringResource(R.string.audiobook_sleep_add_10m)
        isTimerActive -> stringResource(R.string.audiobook_sleep_update)
        else -> stringResource(R.string.audiobook_sleep_start)
    }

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
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val sheetBodyH = if (maxHeight != Dp.Infinity) {
                    maxHeight.coerceAtMost(460.dp)
                } else {
                    (configuration.screenHeightDp - 44).coerceIn(280, 440).dp
                }
                val dialPaneW = ((maxWidth - 40.dp) * 0.40f).coerceIn(188.dp, 268.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sheetBodyH)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Compact landscape header with inline stop-time readout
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
                                color = if (isTimerActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_dark_mode_rounded_24px),
                                        contentDescription = null,
                                        tint = if (isTimerActive) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.tts_sleep_timer_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (stopTimeFormatted.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.audiobook_sleep_stops_at).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stopTimeFormatted,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (finishChapter && hasMultipleChapters) {
                                Text(
                                    text = stringResource(R.string.audiobook_sleep_stops_end_of_chapter).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Full-height 2-column body: larger radial dial on left, aligned controls on right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .width(dialPaneW)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            val dialSize = minOf(maxWidth, maxHeight, 260.dp).coerceAtLeast(172.dp)
                            SleepTimerRadialDial(
                                dialMinutes = dialFractionMinutes,
                                selectedMinutes = displayedMinutes,
                                liveCountdownSeconds = if (showingLiveCountdown) currentRemainingSeconds else null,
                                allowZero = finishChapter && hasMultipleChapters,
                                dialSize = dialSize,
                                onMinutesChange = { next ->
                                    userEdited = true
                                    editedMinutes = next
                                }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            // Isolate inner vertical scroll so overscroll/fling never drags the parent ModalBottomSheet
                            val blockSheetVerticalNestedScroll = remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource
                                    ): Offset = Offset(0f, available.y)

                                    override suspend fun onPostFling(
                                        consumed: Velocity,
                                        available: Velocity
                                    ): Velocity = Velocity(0f, available.y)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .nestedScroll(blockSheetVerticalNestedScroll)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExpressiveConnectedPresetRow(
                                    options = presetButtons,
                                    compact = true,
                                    contentPadding = PaddingValues(0.dp)
                                )

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    val topShape = RoundedCornerShape(
                                        topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp
                                    )
                                    val middleShape = RoundedCornerShape(6.dp)
                                    val bottomShape = RoundedCornerShape(
                                        topStart = 6.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 16.dp
                                    )

                                    if (hasMultipleChapters) {
                                        SleepTimerToggleCard(
                                            iconRes = R.drawable.ic_music_note,
                                            title = stringResource(R.string.audiobook_sleep_finish_chapter),
                                            subtitle = stringResource(R.string.audiobook_sleep_finish_chapter_desc),
                                            checked = finishChapter,
                                            shape = topShape,
                                            compact = true,
                                            onCheckedChange = {
                                                userEdited = true
                                                finishChapter = it
                                            }
                                        )
                                    }

                                    SleepTimerToggleCard(
                                        iconRes = R.drawable.ic_volume_up,
                                        title = stringResource(R.string.audiobook_sleep_fade_out),
                                        subtitle = stringResource(R.string.audiobook_sleep_fade_out_desc),
                                        checked = fadeOut,
                                        shape = if (hasMultipleChapters) middleShape else topShape,
                                        compact = true,
                                        onCheckedChange = {
                                            userEdited = true
                                            fadeOut = it
                                        }
                                    )

                                    SleepTimerToggleCard(
                                        iconRes = R.drawable.ic_vibration,
                                        title = stringResource(R.string.audiobook_shake_to_extend),
                                        subtitle = stringResource(R.string.audiobook_shake_to_extend_desc),
                                        checked = shakeToExtend,
                                        shape = bottomShape,
                                        compact = true,
                                        onCheckedChange = {
                                            userEdited = true
                                            shakeToExtend = it
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isTimerActive) onCancelActiveTimer() else onDismiss()
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isTimerActive) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                        contentColor = if (isTimerActive) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isTimerActive) R.string.audiobook_sleep_turn_off
                                            else R.string.cancel
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (isTimerActive && !userEdited) {
                                            val extended = (liveRemainingMinutes + 10).coerceIn(10, MAX_SLEEP_MINUTES)
                                            onStart(extended, finishChapter && hasMultipleChapters, fadeOut, shakeToExtend)
                                        } else {
                                            onStart(displayedMinutes, finishChapter && hasMultipleChapters, fadeOut, shakeToExtend)
                                        }
                                    },
                                    enabled = canStart || (isTimerActive && !userEdited),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(
                                        text = primaryLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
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
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 4.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(
                                if (isTimerActive) R.string.audiobook_sleep_active_overline
                                else R.string.audiobook_sleep_overline
                            ).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                            color = if (isTimerActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = stringResource(R.string.tts_sleep_timer_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isTimerActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_dark_mode_rounded_24px),
                                contentDescription = null,
                                tint = if (isTimerActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Interactive radial dial with animated center digits
                SleepTimerRadialDial(
                    dialMinutes = dialFractionMinutes,
                    selectedMinutes = displayedMinutes,
                    liveCountdownSeconds = if (showingLiveCountdown) currentRemainingSeconds else null,
                    allowZero = finishChapter && hasMultipleChapters,
                    onMinutesChange = { next ->
                        userEdited = true
                        editedMinutes = next
                    }
                )

                Spacer(Modifier.height(10.dp))

                // "STOPS AT 13:43" readout
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (stopTimeFormatted.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.audiobook_sleep_stops_at).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stopTimeFormatted,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (finishChapter && hasMultipleChapters) {
                        Text(
                            text = stringResource(R.string.audiobook_sleep_stops_end_of_chapter).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Horizontally scrollable Material 3 Expressive connected preset buttons
                ExpressiveConnectedPresetRow(
                    options = presetButtons,
                    compact = false,
                    contentPadding = PaddingValues(horizontal = 20.dp)
                )

                Spacer(Modifier.height(18.dp))

                // Grouped Material 3 Expressive toggle cards
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val topShape = RoundedCornerShape(
                        topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp
                    )
                    val middleShape = RoundedCornerShape(6.dp)
                    val bottomShape = RoundedCornerShape(
                        topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp
                    )

                    if (hasMultipleChapters) {
                        SleepTimerToggleCard(
                            iconRes = R.drawable.ic_music_note,
                            title = stringResource(R.string.audiobook_sleep_finish_chapter),
                            subtitle = stringResource(R.string.audiobook_sleep_finish_chapter_desc),
                            checked = finishChapter,
                            shape = topShape,
                            onCheckedChange = {
                                userEdited = true
                                finishChapter = it
                            }
                        )
                    }

                    SleepTimerToggleCard(
                        iconRes = R.drawable.ic_volume_up,
                        title = stringResource(R.string.audiobook_sleep_fade_out),
                        subtitle = stringResource(R.string.audiobook_sleep_fade_out_desc),
                        checked = fadeOut,
                        shape = if (hasMultipleChapters) middleShape else topShape,
                        onCheckedChange = {
                            userEdited = true
                            fadeOut = it
                        }
                    )

                    SleepTimerToggleCard(
                        iconRes = R.drawable.ic_vibration,
                        title = stringResource(R.string.audiobook_shake_to_extend),
                        subtitle = stringResource(R.string.audiobook_shake_to_extend_desc),
                        checked = shakeToExtend,
                        shape = bottomShape,
                        onCheckedChange = {
                            userEdited = true
                            shakeToExtend = it
                        }
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Bottom dual pill buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (isTimerActive) onCancelActiveTimer() else onDismiss()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTimerActive) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (isTimerActive) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isTimerActive) R.string.audiobook_sleep_turn_off
                                else R.string.cancel
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = {
                            if (isTimerActive && !userEdited) {
                                val extended = (liveRemainingMinutes + 10).coerceIn(10, MAX_SLEEP_MINUTES)
                                onStart(extended, finishChapter && hasMultipleChapters, fadeOut, shakeToExtend)
                            } else {
                                onStart(displayedMinutes, finishChapter && hasMultipleChapters, fadeOut, shakeToExtend)
                            }
                        },
                        enabled = canStart || (isTimerActive && !userEdited),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Immutable
data class ConnectedPresetOption(
    val key: Any,
    val label: String,
    val selected: Boolean,
    val accent: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Material 3 Expressive connected button strip: siblings sit closely joined with tight
 * inner seams (`6.dp`) and rounded outer caps, while the selected button smoothly springs
 * into a detached full-pill shape and pressed items morph interactively.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveConnectedPresetRow(
    options: List<ConnectedPresetOption>,
    compact: Boolean = false,
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    modifier: Modifier = Modifier
) {
    val count = options.size
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(options, key = { _, option -> option.key }) { index, option ->
            ExpressiveConnectedPresetButton(
                label = option.label,
                selected = option.selected,
                accent = option.accent,
                isFirst = index == 0,
                isLast = index == count - 1,
                compact = compact,
                unselectedColor = unselectedColor,
                onClick = option.onClick
            )
        }
    }
}

@Composable
private fun ExpressiveConnectedPresetButton(
    label: String,
    selected: Boolean,
    accent: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    compact: Boolean,
    unselectedColor: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val buttonHeight = if (compact) 34.dp else 38.dp
    val fullPillRadius = buttonHeight / 2f
    val connectedSeamRadius = 6.dp
    val pressedRadius = 10.dp
    val shapeSpring = spring<Dp>(dampingRatio = 0.62f, stiffness = 430f)

    val startCorner by animateDpAsState(
        targetValue = when {
            pressed -> pressedRadius
            selected || isFirst -> fullPillRadius
            else -> connectedSeamRadius
        },
        animationSpec = shapeSpring,
        label = "connected_preset_start_corner"
    )
    val endCorner by animateDpAsState(
        targetValue = when {
            pressed -> pressedRadius
            selected || isLast -> fullPillRadius
            else -> connectedSeamRadius
        },
        animationSpec = shapeSpring,
        label = "connected_preset_end_corner"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "connected_preset_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            accent -> MaterialTheme.colorScheme.secondaryContainer
            else -> unselectedColor
        },
        animationSpec = tween(180),
        label = "connected_preset_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimary
            accent -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(180),
        label = "connected_preset_fg"
    )

    val buttonShape = RoundedCornerShape(
        topStart = startCorner,
        bottomStart = startCorner,
        topEnd = endCorner,
        bottomEnd = endCorner
    )

    // Use non-clickable Surface + clip/clickable so Material 3's 48dp minimumInteractiveComponentSize
    // never injects extra invisible horizontal spacing between narrower connected sibling buttons.
    Surface(
        shape = buttonShape,
        color = containerColor,
        modifier = Modifier
            .height(buttonHeight)
            .widthIn(min = if (compact) 40.dp else 44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(buttonShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (compact) 12.dp else 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge)
                    .copy(fontFeatureSettings = "tnum"),
                fontWeight = if (selected || accent) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SleepTimerRadialDial(
    dialMinutes: Float,
    selectedMinutes: Int,
    liveCountdownSeconds: Int?,
    allowZero: Boolean,
    dialSize: Dp = 248.dp,
    onMinutesChange: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scaleFactor = dialSize.value / 248f
    val currentMinutes by rememberUpdatedState(selectedMinutes)
    val currentAllowZero by rememberUpdatedState(allowZero)
    val currentOnChange by rememberUpdatedState(onMinutesChange)

    val animatedMinutes by animateFloatAsState(
        targetValue = dialMinutes.coerceIn(0f, MAX_SLEEP_MINUTES.toFloat()),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sleep_dial_minutes"
    )

    val diskColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.42f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = MaterialTheme.colorScheme.primary
    val thumbDotColor = MaterialTheme.colorScheme.onPrimary
    val surfaceBgColor = MaterialTheme.colorScheme.surfaceContainerLow
    val tickColorMinor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val tickColorMajor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    val label2h = stringResource(R.string.audiobook_unit_hour_short, 2)
    val label1h = stringResource(R.string.audiobook_unit_hour_short, 1)
    val label15h = stringResource(R.string.audiobook_unit_15h_short)
    val unitMin = stringResource(R.string.audiobook_unit_min)
    val unitHour = stringResource(R.string.audiobook_unit_hour)
    val unitLeft = stringResource(R.string.audiobook_sleep_remaining_unit)

    val textPaint = remember(labelColor, density, scaleFactor) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor
            textAlign = Paint.Align.CENTER
            textSize = with(density) { (11.5f * scaleFactor).coerceAtLeast(9.5f).sp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    fun updateFromPointer(offset: Offset, width: Float, height: Float, isDrag: Boolean) {
        val cx = width / 2f
        val cy = height / 2f
        val dx = (offset.x - cx).toDouble()
        val dy = (offset.y - cy).toDouble()
        val deg = ((Math.toDegrees(atan2(dy, dx)) + 90.0) + 360.0) % 360.0
        val minAllowed = if (currentAllowZero) 0 else 1
        var target = ((deg / 360.0) * MAX_SLEEP_MINUTES).roundToInt().coerceIn(minAllowed, MAX_SLEEP_MINUTES)
        if (isDrag) {
            val prev = currentMinutes
            if (prev >= 100 && target <= 20) {
                target = MAX_SLEEP_MINUTES
            } else if (prev <= 20 && target >= 100) {
                target = minAllowed
            }
        } else if (target == 0 && !currentAllowZero) {
            target = MAX_SLEEP_MINUTES
        }
        if (target != currentMinutes) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnChange(target)
        }
    }

    Box(
        modifier = Modifier
            .size(dialSize)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    updateFromPointer(offset, size.width.toFloat(), size.height.toFloat(), isDrag = false)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        updateFromPointer(offset, size.width.toFloat(), size.height.toFloat(), isDrag = false)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        updateFromPointer(change.position, size.width.toFloat(), size.height.toFloat(), isDrag = true)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val strokePx = (11f * scaleFactor).dp.toPx()
            val radius = (size.minDimension / 2f) - (16f * scaleFactor).dp.toPx()

            drawCircle(
                color = diskColor,
                radius = radius - strokePx / 2f,
                center = Offset(cx, cy)
            )

            val tickOuter = radius - strokePx / 2f - (3.5f * scaleFactor).dp.toPx()
            for (i in 0 until 24) {
                val isMajor = i % 6 == 0
                val tickLen = (if (isMajor) 9.5f else 5.5f) * scaleFactor
                val tickLenPx = tickLen.dp.toPx()
                val angleRad = Math.toRadians(-90.0 + i * 15.0)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                drawLine(
                    color = if (isMajor) tickColorMajor else tickColorMinor,
                    start = Offset(cx + (tickOuter - tickLenPx) * cosA, cy + (tickOuter - tickLenPx) * sinA),
                    end = Offset(cx + tickOuter * cosA, cy + tickOuter * sinA),
                    strokeWidth = ((if (isMajor) 2.2f else 1.4f) * scaleFactor).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val labelRadius = tickOuter - (18f * scaleFactor).dp.toPx()
            val landmarks = listOf(
                0.0 to label2h,
                15.0 to "5",
                45.0 to "15",
                90.0 to "30",
                135.0 to "45",
                180.0 to label1h,
                270.0 to label15h
            )
            val fm = textPaint.fontMetrics
            val baselineOffset = -(fm.ascent + fm.descent) / 2f
            landmarks.forEach { (deg, text) ->
                val rad = Math.toRadians(-90.0 + deg)
                val lx = cx + labelRadius * cos(rad).toFloat()
                val ly = cy + labelRadius * sin(rad).toFloat() + baselineOffset
                drawContext.canvas.nativeCanvas.drawText(text, lx, ly, textPaint)
            }

            drawCircle(
                color = trackColor,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx)
            )

            val sweepDeg = (animatedMinutes / MAX_SLEEP_MINUTES.toFloat()).coerceIn(0f, 1f) * 360f
            if (sweepDeg > 0.5f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            val thumbAngleRad = Math.toRadians(-90.0 + sweepDeg.toDouble())
            val tx = cx + radius * cos(thumbAngleRad).toFloat()
            val ty = cy + radius * sin(thumbAngleRad).toFloat()
            drawCircle(
                color = surfaceBgColor,
                radius = (15f * scaleFactor).dp.toPx(),
                center = Offset(tx, ty)
            )
            drawCircle(
                color = activeColor,
                radius = (12.5f * scaleFactor).dp.toPx(),
                center = Offset(tx, ty)
            )
            drawCircle(
                color = thumbDotColor,
                radius = (3.8f * scaleFactor).dp.toPx(),
                center = Offset(tx, ty)
            )
        }

        // Animated rolling center readout (shows live MM:SS when running, or rolling minutes while editing)
        val numericKey = liveCountdownSeconds ?: (selectedMinutes * 60)
        val (bigText, unitText) = if (liveCountdownSeconds != null) {
            val h = liveCountdownSeconds / 3600
            val m = (liveCountdownSeconds % 3600) / 60
            val s = liveCountdownSeconds % 60
            val formatted = if (h > 0) {
                String.format(Locale.US, "%d:%02d:%02d", h, m, s)
            } else {
                String.format(Locale.US, "%d:%02d", m, s)
            }
            formatted to unitLeft
        } else {
            when {
                selectedMinutes <= 0 -> "0" to unitMin
                selectedMinutes < 60 -> selectedMinutes.toString() to unitMin
                selectedMinutes == 60 -> "1" to unitHour
                selectedMinutes == 120 -> "2" to unitHour
                else -> String.format(Locale.US, "1:%02d", selectedMinutes - 60) to unitHour
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = numericKey to bigText,
                transitionSpec = {
                    val increasing = targetState.first >= initialState.first
                    val dir = if (increasing) 1 else -1
                    (slideInVertically(tween(190, easing = FastOutSlowInEasing)) { dir * (it / 2) } +
                        fadeIn(tween(150)) +
                        scaleIn(tween(190), initialScale = 0.88f)) togetherWith
                        (slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -dir * (it / 2) } +
                            fadeOut(tween(120)) +
                            scaleOut(tween(160), targetScale = 0.88f)) using
                        SizeTransform(clip = false)
                },
                label = "sleep_dial_rolling_digits"
            ) { (_, text) ->
                val baseFont = when {
                    text.length >= 6 -> 30f
                    text.length >= 4 -> 36f
                    else -> 48f
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = (baseFont * scaleFactor).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }

            AnimatedContent(
                targetState = unitText,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "sleep_dial_unit"
            ) { unit ->
                Text(
                    text = unit,
                    style = if (scaleFactor < 0.85f) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SleepTimerToggleCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    compact: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 14.dp,
                    vertical = if (compact) 5.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(if (compact) 32.dp else 40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(if (compact) 17.dp else 20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (compact) {
                    Modifier.graphicsLayer {
                        scaleX = 0.85f
                        scaleY = 0.85f
                    }
                } else {
                    Modifier
                }
            )
        }
    }
}

@Composable
private fun formatPresetLabel(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.audiobook_preset_min, minutes)
    minutes % 60 == 0 -> stringResource(R.string.audiobook_unit_hour_short, minutes / 60)
    else -> stringResource(R.string.audiobook_preset_hm, minutes / 60, minutes % 60)
}
