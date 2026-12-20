package com.byteflipper.everbook.presentation.core.components.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.progress_indicator.CircularProgressIndicator

@Composable
internal fun PlaybackIcon(loading: Boolean, playing: Boolean, compact: Boolean, playContentColor: Color) {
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
