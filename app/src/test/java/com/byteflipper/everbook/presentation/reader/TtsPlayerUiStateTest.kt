package com.byteflipper.everbook.presentation.reader

import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsPlayerUiStateTest {
    @Test fun preparingAndBufferingKeepSessionControlsActive() {
        for (status in listOf(TtsPlaybackStatus.Preparing, TtsPlaybackStatus.Buffering)) {
            val state = TtsPlayerUiState(status = status)
            assertTrue(state.ttsPlaying)
            assertTrue(state.ttsSessionActive)
        }
    }

    @Test fun pausedSessionDoesNotClaimToBePlaying() {
        val state = TtsPlayerUiState(status = TtsPlaybackStatus.Paused)
        assertTrue(state.ttsSessionActive)
        assertFalse(state.ttsPlaying)
        assertFalse(state.ttsLoading)
    }

    @Test fun highlightIsDisabledOutsideSessionOrByPreference() {
        assertNull(TtsPlayerUiState(ttsSpokenIndex = 7).ttsHighlightIndex)
        assertNull(TtsPlayerUiState(
            status = TtsPlaybackStatus.Playing, ttsSpokenIndex = 7, highlightEnabled = false
        ).ttsHighlightIndex)
    }
}
