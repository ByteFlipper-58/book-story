package com.byteflipper.everbook.presentation.reader

import com.byteflipper.everbook.presentation.core.components.common.PlaybackIcon
import androidx.compose.animation.animateColorAsState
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
import com.byteflipper.everbook.presentation.audiobook.SeekStepFloatingPill
import com.byteflipper.everbook.presentation.audiobook.SeekStepPickerTarget
import com.byteflipper.everbook.presentation.audiobook.SeekStepTransportButton
import com.byteflipper.everbook.presentation.audiobook.rememberSeekStepPickerState

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FullscreenExpressiveTransportControls(
    backSeconds: Int,
    forwardSeconds: Int,
    ttsPlaying: Boolean,
    ttsLoading: Boolean,
    compactWidth: Boolean,
    compactHeight: Boolean,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onChangeSeekSteps: (backSeconds: Int, forwardSeconds: Int) -> Unit,
    onSkip: (Int) -> Unit,
    onSkipChapter: (Int) -> Unit
) {
    val pickerState = rememberSeekStepPickerState()

    val compact = compactWidth || compactHeight
    val paragraphBtnSize = if (compact) 42.dp else 46.dp
    val seekBtnSize = if (compact) 50.dp else 56.dp
    val playBtnSize = if (compact) 64.dp else 72.dp
    val spacing = if (compactWidth) 10.dp else 14.dp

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
    val basePlayCorner = if (ttsPlaying) playBtnSize * 0.28f else playBtnSize / 2f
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

    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val backCorner by animateDpAsState(
        targetValue = if (backPressed || pickerState.activeTarget == SeekStepPickerTarget.BACK) 16.dp else seekBtnSize / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fullscreen_back_corner"
    )

    val forwardInteraction = remember { MutableInteractionSource() }
    val forwardPressed by forwardInteraction.collectIsPressedAsState()
    val forwardCorner by animateDpAsState(
        targetValue = if (forwardPressed || pickerState.activeTarget == SeekStepPickerTarget.FORWARD) 16.dp else seekBtnSize / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fullscreen_forward_corner"
    )

    val prevParagraphInteraction = remember { MutableInteractionSource() }
    val prevParagraphPressed by prevParagraphInteraction.collectIsPressedAsState()
    val prevParagraphCorner by animateDpAsState(
        targetValue = if (prevParagraphPressed) 14.dp else paragraphBtnSize / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fullscreen_prev_paragraph_corner"
    )

    val nextParagraphInteraction = remember { MutableInteractionSource() }
    val nextParagraphPressed by nextParagraphInteraction.collectIsPressedAsState()
    val nextParagraphCorner by animateDpAsState(
        targetValue = if (nextParagraphPressed) 14.dp else paragraphBtnSize / 2f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fullscreen_next_paragraph_corner"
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
            // Outer left: tap = previous paragraph, long press = previous chapter
            Surface(
                shape = RoundedCornerShape(prevParagraphCorner),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .size(paragraphBtnSize)
                    .clip(RoundedCornerShape(prevParagraphCorner))
                    .combinedClickable(
                        interactionSource = prevParagraphInteraction,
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Inner left: tap = rewind N seconds, long press = choose step (3/5/10/15/30s)
            SeekStepTransportButton(
                target = SeekStepPickerTarget.BACK,
                seconds = backSeconds,
                buttonSize = seekBtnSize,
                iconSize = if (compact) 26.dp else 28.dp,
                pickerState = pickerState,
                interactionSource = backInteraction,
                cornerRadius = backCorner,
                onTap = onSeekBack
            )

            // Center: Play / Pause
            Surface(
                onClick = { if (ttsPlaying) onPause() else onPlay() },
                interactionSource = playInteraction,
                shape = RoundedCornerShape(playCorner),
                color = playContainerColor,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .size(playBtnSize)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PlaybackIcon(ttsLoading, ttsPlaying, compact, playContentColor)
                }
            }

            // Inner right: tap = forward N seconds, long press = choose step (3/5/10/15/30s)
            SeekStepTransportButton(
                target = SeekStepPickerTarget.FORWARD,
                seconds = forwardSeconds,
                buttonSize = seekBtnSize,
                iconSize = if (compact) 26.dp else 28.dp,
                pickerState = pickerState,
                interactionSource = forwardInteraction,
                cornerRadius = forwardCorner,
                onTap = onSeekForward
            )

            // Outer right: tap = next paragraph, long press = next chapter
            Surface(
                shape = RoundedCornerShape(nextParagraphCorner),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .size(paragraphBtnSize)
                    .clip(RoundedCornerShape(nextParagraphCorner))
                    .combinedClickable(
                        interactionSource = nextParagraphInteraction,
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
