package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun FullscreenSpeedInlinePanel(
    ttsRate: Float,
    speedLabel: String,
    onChangeRate: (Float) -> Unit
) {
    val presets = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    painter = painterResource(id = R.drawable.ic_speed),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(id = R.string.tts_rate_option),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "${speedLabel}x",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        ReaderFloatingSpeedTrack(
            value = ttsRate,
            valueRange = 0.5f..2.5f,
            steps = 20,
            onValueChange = { raw ->
                val rounded = (Math.round(raw * 10.0) / 10.0).toFloat()
                onChangeRate(rounded)
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                val isSelected = abs(ttsRate - preset) < 0.04f
                val label = if (preset == 1.0f || preset == 2.0f || preset == 1.5f) {
                    String.format(Locale.US, "%.1fx", preset)
                } else {
                    String.format(Locale.US, "%.2fx", preset)
                }
                Surface(
                    onClick = { onChangeRate(preset) },
                    shape = if (isSelected) RoundedCornerShape(12.dp) else CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FullscreenSleepTimerInlinePanel(
    sleepTimerMode: TtsSleepTimerMode,
    sleepTimerMinutes: Int,
    sleepTimerLabel: String,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onToggleSleepTimerChapter: () -> Unit
) {
    val isEndOfChapter = sleepTimerMode == TtsSleepTimerMode.END_OF_CHAPTER
    val sliderMinutes = if (sleepTimerMode == TtsSleepTimerMode.MINUTES) sleepTimerMinutes.toFloat() else 0f
    val badgeText = when (sleepTimerMode) {
        TtsSleepTimerMode.OFF -> stringResource(id = R.string.tts_sleep_timer_off)
        TtsSleepTimerMode.END_OF_CHAPTER -> stringResource(id = R.string.tts_sleep_timer_chapter)
        TtsSleepTimerMode.MINUTES ->
            "${stringResource(id = R.string.tts_sleep_timer_minutes_format, sleepTimerMinutes)} · $sleepTimerLabel"
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    painter = painterResource(id = R.drawable.ic_timer_rounded_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(id = R.string.tts_sleep_timer_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
        ReaderFloatingSpeedTrack(
            value = sliderMinutes,
            valueRange = 0f..60f,
            steps = 12,
            onValueChange = { raw -> onSetSleepTimerMinutes(raw.roundToInt().coerceIn(0, 60)) }
        )
        Surface(
            onClick = onToggleSleepTimerChapter,
            shape = CircleShape,
            color = if (isEndOfChapter) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth().height(36.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isEndOfChapter) R.drawable.ic_check_rounded_24px
                            else R.drawable.ic_bookmark_rounded_24px
                    ),
                    contentDescription = null,
                    tint = if (isEndOfChapter) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(id = R.string.tts_sleep_timer_chapter),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isEndOfChapter) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun ReaderFloatingSpeedTrack(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    val min = valueRange.start
    val max = valueRange.endInclusive
    val span = (max - min).coerceAtLeast(0.001f)
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    val insetPx = 14.dp.toPx()
                    val activeWidthPx = (size.width.toFloat() - insetPx * 2).coerceAtLeast(1f)
                    val fraction = ((offset.x - insetPx) / activeWidthPx).coerceIn(0f, 1f)
                    onValueChange(min + fraction * span)
                }
            }
            .pointerInput(min, max) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val insetPx = 14.dp.toPx()
                    val activeWidthPx = (size.width.toFloat() - insetPx * 2).coerceAtLeast(1f)
                    val fraction = ((change.position.x - insetPx) / activeWidthPx).coerceIn(0f, 1f)
                    onValueChange(min + fraction * span)
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val fraction = ((value - min) / span).coerceIn(0f, 1f)
        val animatedFraction by animateFloatAsState(
            targetValue = fraction,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "speed_track_fraction"
        )
        val activeWidth = when {
            animatedFraction <= 0.001f -> 0.dp
            animatedFraction >= 0.999f -> maxWidth
            else -> (14.dp + ((maxWidth - 28.dp) * animatedFraction)).coerceAtLeast(0.dp)
        }
        if (activeWidth > 0.dp) {
            Box(
                modifier = Modifier.width(activeWidth).fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        val stepCount = steps.coerceAtLeast(1)
        for (i in 0..stepCount) {
            val dotFraction = i / stepCount.toFloat()
            val xOffset = (14.dp + ((maxWidth - 28.dp) * dotFraction) - 1.5.dp).coerceAtLeast(0.dp)
            val isCovered = dotFraction <= animatedFraction && animatedFraction > 0.001f
            val isSelected = dotFraction <= animatedFraction
            val targetDotColor = if (isCovered) {
                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
            } else if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            }
            val dotColor by animateColorAsState(
                targetValue = targetDotColor,
                animationSpec = tween(durationMillis = 120),
                label = "track_dot_color"
            )
            Box(
                modifier = Modifier.offset(x = xOffset, y = 0.dp).size(3.dp)
                    .clip(CircleShape).background(dotColor).align(Alignment.CenterStart)
            )
        }
    }
}
