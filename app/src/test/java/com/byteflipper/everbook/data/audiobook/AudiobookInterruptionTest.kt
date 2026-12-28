package com.byteflipper.everbook.data.audiobook

import android.app.Application
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class AudiobookInterruptionTest {
    @Test fun pauseOnAudioRouteLoss() {
        val app = RuntimeEnvironment.getApplication()
        val player = newAudiobookPlayer(app)
        try {
            assertEquals(C.AUDIO_CONTENT_TYPE_SPEECH, player.audioAttributes.contentType)
            player.setMediaItem(MediaItem.fromUri("file:///sample.mp3"), 1234L)
            player.play()
            assertTrue(player.playWhenReady)
            app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(player.playWhenReady)
            assertEquals(1234L, player.currentPosition)
        } finally {
            player.release()
        }
    }

    @Test fun transientCallInterruptionSuppressesPlaybackUntilFocusReturns() {
        val app = RuntimeEnvironment.getApplication()
        val player = newAudiobookPlayer(app)
        try {
            player.setMediaSource(androidx.media3.exoplayer.source.SilenceMediaSource.Factory().setDurationUs(60_000_000L).createMediaSource())
            player.prepare()
            player.play()
            val manager = app.getSystemService(AudioManager::class.java)
            val requested = shadowOf(manager).lastAudioFocusRequest
            val listener = requireNotNull(requested.listener)
            listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS, player.playbackSuppressionReason)
            listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(Player.PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason)
            listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(player.playWhenReady)
        } finally {
            player.release()
        }
    }
}
