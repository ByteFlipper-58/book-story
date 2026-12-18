package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.progress_indicator.CircularProgressIndicator

@Composable
internal fun FullscreenExpressiveTransportControls(
    ttsPlaying: Boolean,
    ttsLoading: Boolean,
    compactWidth: Boolean,
    compactHeight: Boolean,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSkip: (Int) -> Unit,
    onSkipChapter: (Int) -> Unit
) {
    val compact = compactWidth || compactHeight
    val stepButtonWidth = if (compact) 52.dp else 56.dp
    val stepButtonHeight = if (compact) 52.dp else 56.dp
    val playButtonSize = if (compact) 64.dp else 72.dp
    val spacing = if (compactWidth) 16.dp else 22.dp

    val playContainerColor by animateColorAsState(
        targetValue = if (ttsPlaying) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(220),
        label = "fullscreen_play_bg"
    )
    val playContentColor by animateColorAsState(
        targetValue = if (ttsPlaying) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(220),
        label = "fullscreen_play_fg"
    )

    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val basePlayCorner = if (ttsPlaying) playButtonSize * 0.28f else playButtonSize / 2f
    val playCorner by animateDpAsState(
        targetValue = if (playPressed) (basePlayCorner - 6.dp).coerceAtLeast(8.dp) else basePlayCorner,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fullscreen_play_corner"
    )
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "fullscreen_play_scale"
    )

    val prevStepInteraction = remember { MutableInteractionSource() }
    val prevStepPressed by prevStepInteraction.collectIsPressedAsState()
    val prevStepCorner by animateDpAsState(
        targetValue = if (prevStepPressed) 18.dp else stepButtonWidth / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fullscreen_prev_step_corner"
    )

    val nextStepInteraction = remember { MutableInteractionSource() }
    val nextStepPressed by nextStepInteraction.collectIsPressedAsState()
    val nextStepCorner by animateDpAsState(
        targetValue = if (nextStepPressed) 18.dp else stepButtonWidth / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fullscreen_next_step_corner"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)
    ) {
        Surface(
            shape = RoundedCornerShape(prevStepCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .size(width = stepButtonWidth, height = stepButtonHeight)
                .clip(RoundedCornerShape(prevStepCorner))
                .combinedClickable(
                    interactionSource = prevStepInteraction,
                    indication = LocalIndication.current,
                    onClickLabel = stringResource(id = R.string.tts_previous_content_desc),
                    onLongClickLabel = stringResource(id = R.string.tts_previous_chapter_content_desc),
                    onClick = { onSkip(-1) },
                    onLongClick = { onSkipChapter(-1) }
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_skip_previous_rounded_24px),
                    contentDescription = stringResource(id = R.string.tts_previous_content_desc),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (compact) 24.dp else 26.dp)
                )
            }
        }

        Surface(
            onClick = { if (ttsPlaying) onPause() else onPlay() },
            interactionSource = playInteraction,
            shape = RoundedCornerShape(playCorner),
            color = playContainerColor,
            shadowElevation = 0.dp,
            modifier = Modifier
                .size(playButtonSize)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = when {
                        ttsLoading -> 0
                        ttsPlaying -> 1
                        else -> 2
                    },
                    transitionSpec = {
                        (fadeIn(tween(160)) + scaleIn(initialScale = 0.8f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                    },
                    label = "fullscreen_play_icon"
                ) { iconState ->
                    when (iconState) {
                        0 -> CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = playContentColor
                        )

                        else -> Icon(
                            painter = painterResource(
                                id = if (iconState == 1) {
                                    R.drawable.ic_pause_rounded_24px
                                } else {
                                    R.drawable.ic_play_arrow_rounded_24px
                                }
                            ),
                            contentDescription = stringResource(
                                id = if (iconState == 1) {
                                    R.string.tts_pause_content_desc
                                } else {
                                    R.string.tts_play_content_desc
                                }
                            ),
                            tint = playContentColor,
                            modifier = Modifier.size(if (compact) 30.dp else 34.dp)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(nextStepCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .size(width = stepButtonWidth, height = stepButtonHeight)
                .clip(RoundedCornerShape(nextStepCorner))
                .combinedClickable(
                    interactionSource = nextStepInteraction,
                    indication = LocalIndication.current,
                    onClickLabel = stringResource(id = R.string.tts_next_content_desc),
                    onLongClickLabel = stringResource(id = R.string.tts_next_chapter_content_desc),
                    onClick = { onSkip(1) },
                    onLongClick = { onSkipChapter(1) }
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_skip_next_rounded_24px),
                    contentDescription = stringResource(id = R.string.tts_next_content_desc),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (compact) 24.dp else 26.dp)
                )
            }
        }
    }
}
