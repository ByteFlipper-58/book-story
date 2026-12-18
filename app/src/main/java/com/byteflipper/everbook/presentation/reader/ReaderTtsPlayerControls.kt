package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal enum class FullscreenTtsSubPanel { NONE, SPEED, SLEEP_TIMER }

/** Swaps the complete timeline/transport area for a settings panel, never stacks them. */
@Composable
internal fun FullscreenControlDeck(
    player: TtsPlayerUiState,
    actions: TtsPlayerActions,
    speedLabel: String,
    sleepTimerLabel: String,
    subPanel: FullscreenTtsSubPanel,
    timelineScopeChapter: Boolean,
    compactHeight: Boolean,
    compactWidth: Boolean,
    onToggleScope: () -> Unit,
    onSelectPanel: (FullscreenTtsSubPanel) -> Unit
) {
    val canToggleScope = player.ttsChapterDurationMs > 0L
    val scopeChapter = timelineScopeChapter && canToggleScope
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 3.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FullscreenQuickActionsTrio(
            speedLabel, player.ttsRate, scopeChapter, canToggleScope,
            player.ttsSleepTimerMode, sleepTimerLabel, subPanel, compactWidth || compactHeight,
            { onSelectPanel(FullscreenTtsSubPanel.SPEED) }, onToggleScope,
            { onSelectPanel(FullscreenTtsSubPanel.SLEEP_TIMER) }
        )
        AnimatedContent(
            targetState = subPanel, modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
            transitionSpec = {
                (fadeIn(tween(200, delayMillis = 70)) +
                    slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 10 })
                    .togetherWith(fadeOut(tween(130)) + slideOutVertically(tween(180)) { -it / 12 })
                    .using(SizeTransform { _, _ -> tween(300, easing = FastOutSlowInEasing) })
            }, label = "tts_control_deck_panel"
        ) { panel ->
            if (panel == FullscreenTtsSubPanel.NONE) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (compactHeight) 2.dp else 4.dp)
                ) {
                    if (player.ttsTotalDurationMs > 0L) FullscreenExpressiveWavyScrubber(
                        player.ttsPlaying, player.ttsCurrentPositionMs, player.ttsTotalDurationMs,
                        player.ttsChapterStartPositionMs, player.ttsChapterDurationMs,
                        scopeChapter, compactWidth, actions.onTtsSeekToPositionMs
                    )
                    FullscreenExpressiveTransportControls(
                        player.ttsPlaying, player.ttsLoading, compactWidth, compactHeight,
                        actions.onTtsPlay, actions.onTtsPause, actions.onTtsSkip, actions.onTtsSkipChapter
                    )
                }
            } else {
                Surface(
                    Modifier.fillMaxWidth().heightIn(min = if (compactHeight) 112.dp else 120.dp),
                    shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    when (panel) {
                        FullscreenTtsSubPanel.SPEED -> FullscreenSpeedInlinePanel(
                            player.ttsRate, speedLabel, actions.onTtsChangeRate
                        )
                        FullscreenTtsSubPanel.SLEEP_TIMER -> FullscreenSleepTimerInlinePanel(
                            player.ttsSleepTimerMode, player.ttsSleepTimerMinutes, sleepTimerLabel,
                            actions.onTtsSetSleepTimerMinutes, actions.onTtsToggleSleepTimerChapter
                        )
                        FullscreenTtsSubPanel.NONE -> Unit
                    }
                }
            }
        }
    }
}
