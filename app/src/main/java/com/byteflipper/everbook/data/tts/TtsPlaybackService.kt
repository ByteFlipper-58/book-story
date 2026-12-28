/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes as SystemAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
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
import com.byteflipper.everbook.domain.statistics.ReadingSession
import com.byteflipper.everbook.domain.tts.TtsController
import com.byteflipper.everbook.domain.tts.TtsControllerEvent
import com.byteflipper.everbook.domain.tts.TtsPlaybackSnapshot
import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import com.byteflipper.everbook.domain.tts.TtsPlaybackStore
import com.byteflipper.everbook.domain.tts.TtsSessionState
import com.byteflipper.everbook.domain.tts.TtsTimeline
import com.byteflipper.everbook.domain.use_case.book.GetBookById
import com.byteflipper.everbook.domain.use_case.book.GetText
import com.byteflipper.everbook.ui.main.MainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.abs

@UnstableApi
@AndroidEntryPoint
class TtsPlaybackService : MediaSessionService() {

    private data class PlayerSyncKey(
        val effectiveStatus: Int,
        val bookId: Int,
        val totalUnits: Int,
        val durationBucket: Long,
        val positionBucket: Long,
        val rate: Float,
        val chapterTitle: String,
        val seekBackSeconds: Int,
        val seekForwardSeconds: Int
    )

    @Inject lateinit var ttsController: TtsController
    @Inject lateinit var playbackStore: TtsPlaybackStore
    @Inject lateinit var appNotifications: AppNotificationManager
    @Inject lateinit var getBookById: GetBookById
    @Inject lateinit var getText: GetText
    @Inject lateinit var persistence: TtsPlaybackPersistence
    @Inject lateinit var coverArtLoader: TtsCoverArtLoader
    @Inject lateinit var textSourceResolver: com.byteflipper.everbook.domain.tts.TtsTextSourceResolver
    @Inject lateinit var audiobookController: com.byteflipper.everbook.data.audiobook.AudiobookController

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var player: TtsPlayer? = null
    private var isStopping = false
    private var lastSessionBookId: Int = Int.MIN_VALUE
    private var lastCustomLayoutRate: Float = Float.NaN
    private var lastPlayerSyncKey: PlayerSyncKey? = null
    private var lastSavedSnapshot: TtsPlaybackSnapshot? = null
    private var lastSnapshotSaveMs = 0L
    private var lastObservedSessionState: TtsSessionState = TtsSessionState()

    private var listeningSessionBookId: Int = -1
    private var listeningSessionStartTime: Long? = null
    private var listeningSessionStartIndex: Int = 0
    private var listeningSessionStartProgress: Float = 0f

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var pausedByTransientFocusLoss = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (pausedByTransientFocusLoss &&
                    ttsController.state.value.status == TtsPlaybackStatus.Paused
                ) {
                    pausedByTransientFocusLoss = false
                    ttsController.resume()
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                val status = ttsController.state.value.status
                if (status == TtsPlaybackStatus.Playing ||
                    status == TtsPlaybackStatus.Preparing ||
                    status == TtsPlaybackStatus.Buffering
                ) {
                    pausedByTransientFocusLoss = true
                    ttsController.pause()
                }
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByTransientFocusLoss = false
                abandonAudioFocusIfHeld()
                if (ttsController.state.value.status != TtsPlaybackStatus.Idle) {
                    ttsController.pause()
                }
            }
        }
    }

    private val becomingNoisyReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pausedByTransientFocusLoss = false
                ttsController.pause()
                player?.invalidateFromController()
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(COMMAND_CYCLE_SPEED)
                .add(COMMAND_STOP_TTS)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setCustomLayout(session.customLayout)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                ACTION_CYCLE_SPEED -> {
                    val nextRate = nextSpeedPreset(ttsController.state.value.rate)
                    ttsController.updateRate(nextRate)
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_STOP_TTS -> {
                    pausedByTransientFocusLoss = false
                    ttsController.stop()
                    stopSelfSafely()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                else -> super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val job = serviceScope.launch {
                try {
                    if (ttsController.state.value.totalUnits == 0) {
                        val generation = ttsController.restorationGeneration()
                            ?: throw CancellationException("TTS load already in progress")
                        val snapshot = withContext(Dispatchers.IO) { playbackStore.load() }
                        if (snapshot == null || snapshot.bookId < 0) {
                            future.setException(IllegalStateException("No previous TTS session"))
                            return@launch
                        }
                        val book = withContext(Dispatchers.IO) { getBookById.execute(snapshot.bookId) }
                        val original = withContext(Dispatchers.IO) { getText.execute(snapshot.bookId) }
                        if (book == null || original.isEmpty()) {
                            future.setException(IllegalStateException("Book unavailable for TTS resumption"))
                            return@launch
                        }
                        val text = textSourceResolver.resolve(book.id, original, snapshot.textSource)
                        val coverArtBytes = coverArtLoader.load(book.coverImage)
                        if (generation != ttsController.restorationGeneration()) {
                            throw CancellationException("TTS restore superseded")
                        }
                        val loaded = ttsController.loadBook(
                            bookId = book.id,
                            bookTitle = book.title,
                            bookAuthor = book.author.asString(this@TtsPlaybackService),
                            coverArtBytes = coverArtBytes,
                            text = text,
                            startReaderTextIndex = snapshot.readerTextIndex.coerceAtLeast(0),
                            textSource = snapshot.textSource,
                            resumeSnapshot = snapshot
                        )
                        check(loaded) { "TTS plan superseded or unavailable" }
                    }
                    if (ttsController.state.value.status == TtsPlaybackStatus.Error) {
                        ttsController.dismissError()
                    }
                    ttsController.resume()
                    val currentState = ttsController.state.value
                    val mediaItem = checkNotNull(player) { "Playback service is destroyed" }
                        .buildMediaItem(currentState)
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(
                            listOf(mediaItem),
                            0,
                            TtsTimeline.toMediaTime(currentState.currentPositionMs, currentState.rate)
                        )
                    )
                } catch (e: CancellationException) {
                    future.cancel(false)
                    throw e
                } catch (e: Exception) {
                    future.setException(e)
                }
            }
            future.addListener({ if (future.isCancelled) job.cancel() }, MoreExecutors.directExecutor())
            job.invokeOnCompletion { cause ->
                if (cause is CancellationException) future.cancel(false)
            }
            return future
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
        appNotifications.ensureChannel(NotificationChannelType.TtsPlayback)
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NotificationChannelType.TtsPlayback.channelId)
            .setChannelName(R.string.tts_playback_notification_channel)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_auto_stories_rounded_24px)
            }
        setMediaNotificationProvider(notificationProvider)

        val ttsPlayer = TtsPlayer(mainLooper, ttsController)
        player = ttsPlayer

        val initialState = ttsController.state.value
        lastSessionBookId = initialState.bookId
        lastCustomLayoutRate = initialState.rate

        val session = MediaSession.Builder(this, ttsPlayer)
            .setSessionActivity(
                buildSessionActivityPendingIntent(initialState.bookId)
            )
            .setCallback(sessionCallback)
            .setCustomLayout(buildCustomButtons(initialState.rate))
            .build()
        mediaSession = session
        addSession(session)

        ContextCompat.registerReceiver(
            this,
            becomingNoisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        serviceScope.launch {
            ttsController.state.collect { sessionState ->
                val isActive = sessionState.status == TtsPlaybackStatus.Playing ||
                    sessionState.status == TtsPlaybackStatus.Preparing ||
                    sessionState.status == TtsPlaybackStatus.Buffering

                if (isActive) {
                    isStopping = false
                    pausedByTransientFocusLoss = false
                    if (audiobookController.state.value.isPlaying) {
                        audiobookController.pause()
                    }
                    if (!requestAudioFocusIfNeeded()) {
                        ttsController.pause()
                    }
                } else if (sessionState.status == TtsPlaybackStatus.Idle ||
                    sessionState.status == TtsPlaybackStatus.Error
                ) {
                    pausedByTransientFocusLoss = false
                    abandonAudioFocusIfHeld()
                } else if (!pausedByTransientFocusLoss) {
                    abandonAudioFocusIfHeld()
                }

                if (sessionState.bookId != lastSessionBookId) {
                    lastSessionBookId = sessionState.bookId
                    mediaSession?.setSessionActivity(
                        buildSessionActivityPendingIntent(sessionState.bookId)
                    )
                }

                if (lastCustomLayoutRate.isNaN() || abs(sessionState.rate - lastCustomLayoutRate) > 0.005f) {
                    lastCustomLayoutRate = sessionState.rate
                    mediaSession?.setCustomLayout(buildCustomButtons(sessionState.rate))
                }

                val effectiveStatus = when (sessionState.status) {
                    TtsPlaybackStatus.Playing -> 1
                    TtsPlaybackStatus.Preparing,
                    TtsPlaybackStatus.Buffering -> 2
                    TtsPlaybackStatus.Paused -> 3
                    TtsPlaybackStatus.Idle,
                    TtsPlaybackStatus.Error -> 0
                }
                val syncKey = PlayerSyncKey(
                    effectiveStatus = effectiveStatus,
                    bookId = sessionState.bookId,
                    totalUnits = sessionState.totalUnits,
                    durationBucket = sessionState.totalDurationMs / 5_000L,
                    positionBucket = sessionState.currentPositionMs / 1_000L,
                    rate = sessionState.rate,
                    chapterTitle = sessionState.chapterTitle,
                    seekBackSeconds = sessionState.seekBackSeconds,
                    seekForwardSeconds = sessionState.seekForwardSeconds
                )
                if (syncKey != lastPlayerSyncKey) {
                    lastPlayerSyncKey = syncKey
                    player?.invalidateFromController()
                }

                val snapshot = ttsController.snapshot()
                val now = android.os.SystemClock.elapsedRealtime()
                val importantChange = snapshot?.let {
                    val previous = lastSavedSnapshot
                    previous == null || previous.bookId != it.bookId ||
                        previous.unitIndex != it.unitIndex || previous.wasPlaying != it.wasPlaying ||
                        previous.textSource != it.textSource
                } == true
                if (snapshot != null && snapshot != lastSavedSnapshot &&
                    (importantChange || !isActive || now - lastSnapshotSaveMs >= 2_000L)) {
                    lastSavedSnapshot = snapshot
                    lastSnapshotSaveMs = now
                    persistence.save(snapshot, ttsController.totalReaderTextCount())
                }

                when (sessionState.status) {
                    TtsPlaybackStatus.Playing -> {
                        if (listeningSessionStartTime == null || listeningSessionBookId != sessionState.bookId) {
                            if (listeningSessionStartTime != null) {
                                flushListeningSession(lastObservedSessionState)
                            }
                            listeningSessionBookId = sessionState.bookId
                            listeningSessionStartTime = System.currentTimeMillis()
                            listeningSessionStartIndex = sessionState.readerTextIndex
                            listeningSessionStartProgress = sessionState.progress
                        }
                    }

                    TtsPlaybackStatus.Paused,
                    TtsPlaybackStatus.Idle,
                    TtsPlaybackStatus.Error -> {
                        flushListeningSession(sessionState)
                    }

                    TtsPlaybackStatus.Preparing,
                    TtsPlaybackStatus.Buffering -> Unit
                }
                lastObservedSessionState = sessionState
            }
        }

        serviceScope.launch {
            ttsController.events.collect { event ->
                when (event) {
                    is TtsControllerEvent.NotifyPlayerSeeked -> {
                        player?.invalidateFromController()
                    }
                    is TtsControllerEvent.ScrollToReaderText -> Unit
                    is TtsControllerEvent.RequestStopService -> stopSelfSafely()
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        ttsController.onTaskRemoved()
        val sessionPlayer = mediaSession?.player
        if (sessionPlayer == null ||
            !sessionPlayer.playWhenReady ||
            sessionPlayer.playbackState == Player.STATE_IDLE ||
            sessionPlayer.playbackState == Player.STATE_ENDED
        ) {
            stopSelfSafely()
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(becomingNoisyReceiver)
        } catch (_: Exception) {
        }
        abandonAudioFocusIfHeld()
        flushListeningSession(lastObservedSessionState)
        val snapshot = ttsController.snapshot()?.copy(wasPlaying = false)
        if (snapshot != null) {
            persistence.save(snapshot, ttsController.totalReaderTextCount())
        }
        ttsController.releasePlaybackResources()
        ttsController.clearSessionIfIdle(-1)
        mediaSession?.run {
            if (isSessionAdded(this)) {
                removeSession(this)
            }
            player.release()
            release()
            mediaSession = null
        }
        player = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildSessionActivityPendingIntent(bookId: Int): PendingIntent {
        return PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_TTS_READER
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TTS_BOOK_ID, bookId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildCustomButtons(rate: Float): List<CommandButton> {
        val speedButton = CommandButton.Builder(speedIconFor(rate))
            .setSessionCommand(COMMAND_CYCLE_SPEED)
            .setDisplayName("${formatRate(rate)}x")
            .build()
        val stopButton = CommandButton.Builder(CommandButton.ICON_STOP)
            .setCustomIconResId(R.drawable.ic_stop_rounded_24px)
            .setSessionCommand(COMMAND_STOP_TTS)
            .setDisplayName(getString(R.string.tts_stop_button))
            .build()
        return listOf(speedButton, stopButton)
    }

    private fun requestAudioFocusIfNeeded(): Boolean {
        if (hasAudioFocus) return true
        val manager = audioManager ?: return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    SystemAudioAttributes.Builder()
                        .setUsage(SystemAudioAttributes.USAGE_MEDIA)
                        .setContentType(SystemAudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
                .also { audioFocusRequest = it }
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasAudioFocus
    }

    private fun abandonAudioFocusIfHeld() {
        if (!hasAudioFocus) return
        val manager = audioManager
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(audioFocusChangeListener)
            }
        }
        hasAudioFocus = false
    }

    private fun flushListeningSession(
        endState: TtsSessionState
    ) {
        val startTime = listeningSessionStartTime ?: return
        val bookId = listeningSessionBookId
        val startIndex = listeningSessionStartIndex
        val startProgress = listeningSessionStartProgress
        listeningSessionStartTime = null
        listeningSessionBookId = -1
        if (bookId < 0) return

        val endTime = System.currentTimeMillis()
        val pagesRead = (endState.readerTextIndex - startIndex).coerceAtLeast(0)
        val progressEnd = endState.progress.coerceIn(0f, 1f)
        val session = ReadingSession(
            bookId = bookId,
            startTime = startTime,
            endTime = endTime,
            progressStart = startProgress,
            progressEnd = progressEnd,
            pagesRead = pagesRead
        )
        persistence.record(session)
    }

    private fun stopSelfSafely() {
        if (isStopping) return
        isStopping = true
        pausedByTransientFocusLoss = false
        abandonAudioFocusIfHeld()
        player?.invalidateFromController()
        stopSelf()
    }

    private fun speedIconFor(rate: Float): Int {
        return when {
            rate <= 0.65f -> CommandButton.ICON_PLAYBACK_SPEED_0_5
            rate <= 0.9f -> CommandButton.ICON_PLAYBACK_SPEED_0_8
            rate <= 1.12f -> CommandButton.ICON_PLAYBACK_SPEED_1_0
            rate <= 1.37f -> CommandButton.ICON_PLAYBACK_SPEED_1_2
            rate <= 1.65f -> CommandButton.ICON_PLAYBACK_SPEED_1_5
            rate <= 1.9f -> CommandButton.ICON_PLAYBACK_SPEED_1_8
            else -> CommandButton.ICON_PLAYBACK_SPEED_2_0
        }
    }

    private fun nextSpeedPreset(currentRate: Float): Float {
        return SPEED_PRESETS.firstOrNull { it > currentRate + 0.01f } ?: SPEED_PRESETS.first()
    }

    private fun formatRate(rate: Float): String {
        val roundedTwoDecimals = ((rate * 100f).toInt() / 100f)
        return when {
            abs(roundedTwoDecimals - roundedTwoDecimals.toInt()) < 0.01f ->
                roundedTwoDecimals.toInt().toString()

            abs(roundedTwoDecimals * 10f - (roundedTwoDecimals * 10f).toInt()) < 0.05f ->
                String.format(java.util.Locale.US, "%.1f", roundedTwoDecimals)

            else -> String.format(java.util.Locale.US, "%.2f", roundedTwoDecimals)
        }
    }

    companion object {
        const val EXTRA_OPEN_TTS_BOOK_ID = "tts_open_book_id"
        private const val ACTION_OPEN_TTS_READER = "com.byteflipper.everbook.action.OPEN_TTS_READER"
        private const val ACTION_CYCLE_SPEED = "com.byteflipper.everbook.action.CYCLE_TTS_SPEED"
        private const val ACTION_STOP_TTS = "com.byteflipper.everbook.action.STOP_TTS"
        private val COMMAND_CYCLE_SPEED = SessionCommand(ACTION_CYCLE_SPEED, Bundle.EMPTY)
        private val COMMAND_STOP_TTS = SessionCommand(ACTION_STOP_TTS, Bundle.EMPTY)
        private val SPEED_PRESETS = floatArrayOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    }
}
