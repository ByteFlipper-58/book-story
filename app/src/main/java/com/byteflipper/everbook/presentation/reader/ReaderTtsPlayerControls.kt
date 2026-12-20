package com.byteflipper.everbook.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun FullscreenControlDeck(
    player: TtsPlayerUiState,
    actions: TtsPlayerActions,
    timelineScopeChapter: Boolean,
    canToggleScope: Boolean,
    compactHeight: Boolean,
    compactWidth: Boolean,
    onToggleScope: () -> Unit
) {
    val scopeChapter = timelineScopeChapter && canToggleScope
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 10.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        player.ttsErrorMessage?.takeIf { it.isNotBlank() }?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        if (player.ttsTotalDurationMs > 0L) {
            FullscreenExpressiveWavyScrubber(
                ttsPlaying = player.ttsPlaying,
                currentPositionMs = player.ttsCurrentPositionMs,
                totalDurationMs = player.ttsTotalDurationMs,
                chapterStartPositionMs = player.ttsChapterStartPositionMs,
                chapterDurationMs = player.ttsChapterDurationMs,
                scopeChapter = scopeChapter,
                compactWidth = compactWidth,
                onSeekToBookPositionMs = actions.onTtsSeekToPositionMs,
                canToggleScope = canToggleScope,
                onToggleScope = onToggleScope
            )
        }

        FullscreenExpressiveTransportControls(
            backSeconds = player.ttsSeekBackSeconds,
            forwardSeconds = player.ttsSeekForwardSeconds,
            ttsPlaying = player.ttsPlaying,
            ttsLoading = player.ttsLoading,
            compactWidth = compactWidth,
            compactHeight = compactHeight,
            onPlay = actions.onTtsPlay,
            onPause = actions.onTtsPause,
            onSeekBack = { actions.onTtsSeekByDeltaMs(-player.ttsSeekBackSeconds * 1_000L) },
            onSeekForward = { actions.onTtsSeekByDeltaMs(player.ttsSeekForwardSeconds * 1_000L) },
            onChangeSeekSteps = actions.onTtsChangeSeekSteps,
            onSkip = actions.onTtsSkip,
            onSkipChapter = actions.onTtsSkipChapter
        )
    }
}
