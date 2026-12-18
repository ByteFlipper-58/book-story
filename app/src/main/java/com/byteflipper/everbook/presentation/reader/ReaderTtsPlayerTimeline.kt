package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private fun pointerFractionInTrack(
    pointerX: Float, totalWidthPx: Float, insetPx: Float, isRtl: Boolean
): Float {
    val widthPx = (totalWidthPx - insetPx * 2f).coerceAtLeast(1f)
    val rawFraction = ((pointerX - insetPx) / widthPx).coerceIn(0f, 1f)
    return if (isRtl) 1f - rawFraction else rawFraction
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FullscreenExpressiveWavyScrubber(
    ttsPlaying: Boolean,
    currentPositionMs: Long,
    totalDurationMs: Long,
    chapterStartPositionMs: Long,
    chapterDurationMs: Long,
    scopeChapter: Boolean,
    compactWidth: Boolean,
    onSeekToBookPositionMs: (Long) -> Unit
) {
    val activeTotal = if (scopeChapter) chapterDurationMs.coerceAtLeast(1L)
        else totalDurationMs.coerceAtLeast(1L)
    val rawPosInScope = if (scopeChapter) {
        (currentPositionMs - chapterStartPositionMs).coerceIn(0L, activeTotal)
    } else currentPositionMs.coerceIn(0L, activeTotal)
    var isDragging by remember { mutableStateOf(false) }
    var dragPosInScope by remember { mutableStateOf(rawPosInScope) }
    LaunchedEffect(scopeChapter) {
        isDragging = false
        dragPosInScope = rawPosInScope
    }
    val displayedPos = if (isDragging) dragPosInScope.coerceIn(0L, activeTotal) else rawPosInScope
    val fraction = (displayedPos.toFloat() / activeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = if (isDragging) spring(stiffness = Spring.StiffnessHigh)
            else tween(durationMillis = 160),
        label = "fullscreen_expressive_fraction"
    )
    val dispatchSeek: (Long) -> Unit = { posInScope ->
        val bookMax = totalDurationMs.coerceAtLeast(1L)
        val bookTargetMs = if (scopeChapter) {
            val clampedScopePos = posInScope.coerceIn(0L, activeTotal)
            val chapterMax = (chapterStartPositionMs + activeTotal - 1L)
                .coerceIn(chapterStartPositionMs, bookMax)
            (chapterStartPositionMs + clampedScopePos).coerceIn(chapterStartPositionMs, chapterMax)
        } else posInScope.coerceIn(0L, bookMax)
        onSeekToBookPositionMs(bookTargetMs)
    }
    val currentActiveTotal by rememberUpdatedState(activeTotal)
    val currentDispatchSeek by rememberUpdatedState(dispatchSeek)
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val onPrimaryContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
    val inactiveTrackColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
    val pillBgIdle = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val strokeWidthDp by animateDpAsState(
        targetValue = if (isDragging) 6.5.dp else 5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "expressive_scrubber_stroke"
    )
    val strokeWidthPx = with(density) { strokeWidthDp.toPx() }
    val indicatorStroke = remember(strokeWidthPx) { Stroke(width = strokeWidthPx, cap = StrokeCap.Round) }
    val trackStroke = remember(strokeWidthPx) { Stroke(width = strokeWidthPx, cap = StrokeCap.Round) }
    val timeStyle = if (compactWidth) {
        MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum")
    } else {
        MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum")
    }
    val timePillBg by animateColorAsState(
        targetValue = if (isDragging) primaryContainerColor else pillBgIdle,
        animationSpec = tween(160), label = "scrubber_time_pill_bg"
    )
    val timeColor by animateColorAsState(
        targetValue = if (isDragging) onPrimaryContainerColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160), label = "scrubber_time_pill_fg"
    )
    var trackBoxWidthPx by remember { mutableIntStateOf(0) }
    var tooltipWidthPx by remember { mutableIntStateOf(0) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 6.dp else 8.dp)
    ) {
        Surface(shape = CircleShape, color = timePillBg) {
            Text(
                text = formatTtsDuration(displayedPos), style = timeStyle,
                fontWeight = FontWeight.SemiBold, color = timeColor,
                maxLines = 1, softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Box(
            modifier = Modifier.weight(1f).height(44.dp)
                .onSizeChanged { trackBoxWidthPx = it.width }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(current = fraction, range = 0f..1f)
                    setProgress { target ->
                        currentDispatchSeek((target.coerceIn(0f, 1f) * currentActiveTotal).toLong())
                        true
                    }
                }
                .pointerInput(isRtl) {
                    detectTapGestures { offset ->
                        val f = pointerFractionInTrack(offset.x, size.width.toFloat(), 4.dp.toPx(), isRtl)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentDispatchSeek((f * currentActiveTotal).toLong())
                    }
                }
                .pointerInput(isRtl) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val f = pointerFractionInTrack(offset.x, size.width.toFloat(), 4.dp.toPx(), isRtl)
                            dragPosInScope = (f * currentActiveTotal).toLong()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val f = pointerFractionInTrack(change.position.x, size.width.toFloat(), 4.dp.toPx(), isRtl)
                            dragPosInScope = (f * currentActiveTotal).toLong()
                        },
                        onDragEnd = {
                            currentDispatchSeek(dragPosInScope)
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            LinearWavyProgressIndicator(
                progress = { animatedFraction }, modifier = Modifier.fillMaxWidth(),
                color = primaryColor, trackColor = inactiveTrackColor,
                stroke = indicatorStroke, trackStroke = trackStroke,
                gapSize = WavyProgressIndicatorDefaults.LinearIndicatorTrackGapSize,
                stopSize = WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize,
                amplitude = { progressValue ->
                    if (ttsPlaying && !isDragging && progressValue > 0.002f && progressValue < 0.998f) 1f else 0f
                },
                wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength,
                waveSpeed = if (ttsPlaying && !isDragging) WavyProgressIndicatorDefaults.LinearDeterminateWavelength
                    else 0.dp
            )
            if (isDragging && trackBoxWidthPx > 0) {
                val insetPx = with(density) { 4.dp.toPx() }
                val usablePx = (trackBoxWidthPx.toFloat() - insetPx * 2f).coerceAtLeast(1f)
                val visualFraction = if (isRtl) 1f - animatedFraction else animatedFraction
                val thumbCenterPx = insetPx + usablePx * visualFraction
                val badgeX = (thumbCenterPx - tooltipWidthPx / 2f).roundToInt()
                    .coerceIn(0, (trackBoxWidthPx - tooltipWidthPx).coerceAtLeast(0))
                Surface(
                    shape = CircleShape, color = primaryColor, shadowElevation = 4.dp,
                    modifier = Modifier.align(Alignment.TopStart)
                        .onSizeChanged { tooltipWidthPx = it.width }
                        .offset { IntOffset(x = badgeX, y = -with(density) { 26.dp.roundToPx() }) }
                ) {
                    Text(
                        text = formatTtsDuration(displayedPos),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold, color = onPrimaryColor, maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Surface(shape = CircleShape, color = timePillBg) {
            Text(
                text = "-${formatTtsDuration((activeTotal - displayedPos).coerceAtLeast(0L))}",
                style = timeStyle, fontWeight = FontWeight.SemiBold, color = timeColor,
                maxLines = 1, softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
