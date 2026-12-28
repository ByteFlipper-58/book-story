/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.notification.AppNotificationManager
import com.byteflipper.everbook.data.notification.NotificationChannelType
import com.byteflipper.everbook.ui.main.MainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.SettableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

@UnstableApi
@AndroidEntryPoint
class AudiobookPlaybackService : MediaSessionService() {

    @Inject lateinit var controller: AudiobookController
    @Inject lateinit var playbackStore: AudiobookPlaybackStore
    @Inject lateinit var appNotifications: AppNotificationManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var lastBookId: Int = Int.MIN_VALUE
    private var lastSpeed: Float = Float.NaN

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(COMMAND_CYCLE_SPEED)
                .add(COMMAND_ADD_BOOKMARK)
                .add(COMMAND_STOP_AUDIOBOOK)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .setCustomLayout(session.customLayout)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                ACTION_CYCLE_SPEED -> {
                    controller.cycleSpeedPreset()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_ADD_BOOKMARK -> {
                    controller.addBookmarkAtCurrentPosition()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_STOP_AUDIOBOOK -> {
                    controller.stop()
                    stopSelf()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                else -> super.onCustomCommand(session, controllerInfo, customCommand, args)
            }
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controllerInfo: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val job = serviceScope.launch {
                try {
                    if (controller.state.value.bookId < 0) {
                        val bookId = withContext(Dispatchers.IO) { playbackStore.lastBookId() }
                        if (bookId == null) {
                            future.setException(IllegalStateException("No previous audiobook session"))
                            return@launch
                        }
                        val loaded = controller.loadBookById(bookId, autoPlay = false)
                        check(loaded) { "Audiobook unavailable for resumption" }
                    }
                    val player = controller.requirePlayer()
                    val items = List(player.mediaItemCount) { idx -> player.getMediaItemAt(idx) }
                    val startIdx = player.currentMediaItemIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    val startPos = player.currentPosition.coerceAtLeast(0L)
                    future.set(MediaSession.MediaItemsWithStartPosition(items, startIdx, startPos))
                } catch (e: CancellationException) {
                    future.cancel(false)
                    throw e
                } catch (e: Exception) {
                    future.setException(e)
                }
            }
            future.addListener({ if (future.isCancelled) job.cancel() }, MoreExecutors.directExecutor())
            return future
        }
    }

    override fun onCreate() {
        super.onCreate()
        appNotifications.ensureChannel(NotificationChannelType.AudiobookPlayback)
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NotificationChannelType.AudiobookPlayback.channelId)
            .setChannelName(R.string.audiobook_playback_notification_channel)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_headphones)
            }
        setMediaNotificationProvider(notificationProvider)

        val player = object : androidx.media3.common.ForwardingPlayer(controller.requirePlayer()) {
            override fun play() = controller.play()
            override fun pause() = controller.pause()
            override fun getSeekBackIncrement() = controller.backMs
            override fun getSeekForwardIncrement() = controller.forwardMs
            override fun seekBack() = controller.seekBy(-controller.backMs)
            override fun seekForward() = controller.seekBy(controller.forwardMs)
        }
        val initial = controller.state.value
        lastBookId = initial.bookId
        lastSpeed = initial.speed

        val session = MediaSession.Builder(this, player)
            .setId(SESSION_ID)
            .setSessionActivity(buildSessionActivityPendingIntent(initial.bookId))
            .setCallback(sessionCallback)
            .setCustomLayout(buildCustomButtons(initial.speed))
            .build()
        mediaSession = session
        addSession(session)

        serviceScope.launch {
            controller.state.collect { state ->
                if (state.bookId != lastBookId) {
                    lastBookId = state.bookId
                    mediaSession?.setSessionActivity(buildSessionActivityPendingIntent(state.bookId))
                }
                if (lastSpeed.isNaN() || abs(state.speed - lastSpeed) > 0.01f) {
                    lastSpeed = state.speed
                    mediaSession?.setCustomLayout(buildCustomButtons(state.speed))
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.release()
        mediaSession = null
        controller.releasePlayerIfIdle()
        super.onDestroy()
    }

    private fun buildSessionActivityPendingIntent(bookId: Int): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (bookId >= 0) {
                putExtra(EXTRA_OPEN_AUDIOBOOK_ID, bookId)
            }
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_AUDIOBOOK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildCustomButtons(speed: Float): List<CommandButton> {
        val speedLabel = String.format(Locale.US, "%.2gx", speed)
        val speedButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(speedLabel)
            .setCustomIconResId(R.drawable.ic_speed)
            .setSessionCommand(COMMAND_CYCLE_SPEED)
            .build()
        val bookmarkButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(getString(R.string.audiobook_add_bookmark))
            .setCustomIconResId(R.drawable.ic_bookmark_add)
            .setSessionCommand(COMMAND_ADD_BOOKMARK)
            .build()
        val stopButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(getString(R.string.tts_stop_content_desc))
            .setCustomIconResId(R.drawable.ic_stop_rounded_24px)
            .setSessionCommand(COMMAND_STOP_AUDIOBOOK)
            .build()
        return listOf(speedButton, bookmarkButton, stopButton)
    }

    companion object {
        const val EXTRA_OPEN_AUDIOBOOK_ID = "com.byteflipper.everbook.EXTRA_OPEN_AUDIOBOOK_ID"
        private const val SESSION_ID = "everbook_audiobook_session"
        private const val REQUEST_CODE_OPEN_AUDIOBOOK = 4102
        private const val ACTION_CYCLE_SPEED = "com.byteflipper.everbook.AUDIOBOOK_CYCLE_SPEED"
        private const val ACTION_ADD_BOOKMARK = "com.byteflipper.everbook.AUDIOBOOK_ADD_BOOKMARK"
        private const val ACTION_STOP_AUDIOBOOK = "com.byteflipper.everbook.AUDIOBOOK_STOP"
        private val COMMAND_CYCLE_SPEED = SessionCommand(ACTION_CYCLE_SPEED, Bundle.EMPTY)
        private val COMMAND_ADD_BOOKMARK = SessionCommand(ACTION_ADD_BOOKMARK, Bundle.EMPTY)
        private val COMMAND_STOP_AUDIOBOOK = SessionCommand(ACTION_STOP_AUDIOBOOK, Bundle.EMPTY)
    }
}
