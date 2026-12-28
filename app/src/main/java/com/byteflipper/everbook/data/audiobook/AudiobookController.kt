/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.annotation.MainThread
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.tts.TtsCoverArtLoader
import com.byteflipper.everbook.data.tts.TtsPlaybackStarter
import com.byteflipper.everbook.domain.audiobook.AudiobookBookmark
import com.byteflipper.everbook.domain.audiobook.AudiobookChapter
import com.byteflipper.everbook.domain.audiobook.AudiobookPlaybackStatus
import com.byteflipper.everbook.domain.audiobook.AudiobookSessionState
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.audiobook.AudiobookTrack
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import com.byteflipper.everbook.domain.tts.TtsController
import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.domain.use_case.book.GetBookById
import com.byteflipper.everbook.domain.use_case.statistics.RecordReadingSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val AUDIOBOOK_CTRL = "AudiobookController"
private const val POLL_INTERVAL_MS = 250L
private const val SEEK_BACK_MS = 10_000L
private const val SEEK_FORWARD_MS = 30_000L
private const val PREVIOUS_CHAPTER_RESTART_THRESHOLD_MS = 5_000L

/**
 * Single-session ExoPlayer audiobook orchestrator shared by [AudiobookPlaybackService],
 * the fullscreen audiobook player, and the library mini-player.
 */
@UnstableApi
@Singleton
class AudiobookController @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val audiobookRepository: AudiobookRepository,
    private val playbackStore: AudiobookPlaybackStore,
    private val playbackStarter: AudiobookPlaybackStarter,
    private val coverArtLoader: TtsCoverArtLoader,
    private val getBookById: GetBookById,
    private val recordReadingSession: RecordReadingSession,
    private val ttsController: TtsController,
    private val ttsPlaybackStarter: TtsPlaybackStarter,
    shakeDetector: SleepTimerShakeDetector
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudiobookSessionState())
    val state: StateFlow<AudiobookSessionState> = _state.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private val writer = AudiobookProgress(scope, audiobookRepository, playbackStore)
    private val effects = AudiobookEffects()
    private val timer = AudiobookSleepTimer(
        appContext, scope, _state, playbackStore, shakeDetector, writer::enqueueWrite,
        setVolume = { exoPlayer?.volume = it },
        pause = {
            if (_state.value.isPlaying) addBookmarkAtCurrentPosition(appContext.getString(R.string.audio_sleep_mark))
            pause()
        },
        play = ::play
    )

    fun startSleepTimer(minutes: Int, finishCurrentChapter: Boolean, fadeOut: Boolean, shakeToExtend: Boolean) =
        timer.startSleepTimer(minutes, finishCurrentChapter, fadeOut, shakeToExtend)

    fun clearSleepTimer() = timer.clearSleepTimer()

    private var pollJob: Job? = null
    private data class SleepTimerPrefs(
        val shakeEnabled: Boolean,
        val fadeOut: Boolean,
        val finishChapter: Boolean,
        val lastMinutes: Int
    )

    init {
        scope.launch {
            val prefs = withContext(Dispatchers.IO) {
                SleepTimerPrefs(
                    shakeEnabled = playbackStore.isShakeToExtendEnabled(),
                    fadeOut = playbackStore.isSleepFadeOutEnabled(),
                    finishChapter = playbackStore.isSleepFinishChapterEnabled(),
                    lastMinutes = playbackStore.getLastSleepTimerMinutes()
                )
            }
            _state.update {
                it.copy(
                    sleepTimerShakeToExtend = prefs.shakeEnabled,
                    sleepTimerFadeOut = prefs.fadeOut,
                    sleepTimerFinishChapter = prefs.finishChapter,
                    sleepTimerMinutes = if (it.sleepTimerMode == TtsSleepTimerMode.OFF) {
                        prefs.lastMinutes
                    } else {
                        it.sleepTimerMinutes
                    }
                )
            }
        }
    }

    private var loadGeneration = 0L
    private var lastPausedElapsedMs = 0L
    private val statistics = AudiobookStatistics(scope, recordReadingSession)
    private val playlist = AudiobookPlaylist(appContext)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                statistics.start(_state.value)
                startPolling()
            } else {
                statistics.flush(_state.value)
                stopPolling()
                if (_state.value.status == AudiobookPlaybackStatus.Playing) {
                    lastPausedElapsedMs = SystemClock.elapsedRealtime()
                }
            }
            syncFromPlayer(forcePersist = !isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    reconcileTrackDurationFromPlayer()
                    effects.applyLoudnessBoost(exoPlayer?.audioSessionId ?: 0, _state.value.boostDb)
                }
                Player.STATE_ENDED -> {
                    statistics.flush(_state.value)
                    if (_state.value.sleepTimerMode != TtsSleepTimerMode.OFF) addBookmarkAtCurrentPosition(appContext.getString(R.string.audio_sleep_mark))
                    timer.clearSleepTimer()
                    val current = _state.value
                    val total = current.totalDurationMs
                    val lastTrackIdx = current.tracks.lastIndex.coerceAtLeast(0)
                    val lastTrackDur = current.tracks.lastOrNull()?.durationMs ?: 0L
                    _state.update {
                        it.copy(
                            status = AudiobookPlaybackStatus.Paused,
                            currentTrackIndex = lastTrackIdx,
                            currentTrackPositionMs = lastTrackDur,
                            bookPositionMs = total
                        )
                    }
                    writer.persistCurrentPosition(_state.value, force = true)
                }
                else -> Unit
            }
            syncFromPlayer(forcePersist = false)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            reconcileTrackDurationFromPlayer()
            syncFromPlayer(forcePersist = true)
            timer.checkSleepTimerChapterBoundary()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            syncFromPlayer(forcePersist = reason == Player.DISCONTINUITY_REASON_SEEK)
            timer.checkSleepTimerChapterBoundary()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            effects.applyLoudnessBoost(exoPlayer?.audioSessionId ?: 0, _state.value.boostDb)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(AUDIOBOOK_CTRL, "ExoPlayer error: ${error.errorCodeName}", error)
            statistics.flush(_state.value)
            stopPolling()
            _state.update {
                it.copy(
                    status = AudiobookPlaybackStatus.Error,
                    errorMessage = error.localizedMessage ?: appContext.getString(R.string.error_something_went_wrong)
                )
            }
        }
    }

    @MainThread
    fun requirePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val created = newAudiobookPlayer(appContext, playlist)
        created.addListener(playerListener)
        exoPlayer = created
        return created
    }

    @MainThread
    suspend fun loadBookById(bookId: Int, autoPlay: Boolean = false): Boolean {
        val generation = ++loadGeneration
        val current = _state.value
        if (current.bookId == bookId && current.tracks.isNotEmpty() && current.status != AudiobookPlaybackStatus.Error) {
            if (autoPlay && !current.isPlaying) {
                play()
            }
            return true
        }

        val book = writer.afterWrites {
            withContext(Dispatchers.IO) { getBookById.execute(bookId) }
        } ?: return false
        if (!book.isAudiobook) return false
        val tracks = audiobookRepository.getTracks(bookId)
        val chapters = audiobookRepository.getChapters(bookId)
        if (generation != loadGeneration) return false
        if (tracks.isEmpty()) {
            resetSession()
            _state.update {
                it.copy(
                    bookId = book.id,
                    bookTitle = book.title,
                    bookAuthor = book.author.asString(appContext),
                    status = AudiobookPlaybackStatus.Error,
                    errorMessage = appContext.getString(R.string.audiobook_error_no_tracks)
                )
            }
            return false
        }
        return loadBook(book, tracks, chapters, autoPlay, generation)
    }

    @MainThread
    private suspend fun loadBook(
        book: Book,
        tracks: List<AudiobookTrack>,
        chapters: List<AudiobookChapter>,
        autoPlay: Boolean,
        generation: Long
    ): Boolean {
        val coverBytes = withContext(Dispatchers.IO) { coverArtLoader.load(book.coverImage) }
        val authorString = book.author.asString(appContext)

        val resolvedChapters = chapters.ifEmpty {
            tracks.mapIndexed { idx, t ->
                AudiobookChapter(
                    chapterIndex = idx,
                    trackIndex = idx,
                    title = t.title,
                    startMs = 0L,
                    endMs = t.durationMs,
                    bookStartMs = t.startOffsetMs,
                    bookEndMs = t.endOffsetMs
                )
            }
        }
        val totalDurationMs = maxOf(
            book.audioDurationMs,
            AudiobookTimeline.totalDurationMs(tracks)
        )

        val mediaItems = withContext(Dispatchers.IO) {
            playlist.items(book, tracks, authorString, coverBytes)
        }

        val startTrack = book.audioTrackIndex.coerceIn(0, tracks.lastIndex)
        val trackDur = tracks[startTrack].durationMs
        val startPos = if (trackDur > 0L) {
            book.audioPositionMs.coerceIn(0L, trackDur)
        } else {
            book.audioPositionMs.coerceAtLeast(0L)
        }
        val startBookPos = AudiobookTimeline.trackToBookPosition(tracks, startTrack, startPos)
        val chapterIdx = AudiobookTimeline.chapterIndexAt(resolvedChapters, startBookPos)
        val chapter = resolvedChapters.getOrNull(chapterIdx)

        val speed = playbackStore.speedFor(book)
        val steps = playbackStore.steps()
        val savedPitch = withContext(Dispatchers.IO) { playbackStore.getPitchSemitones(book.id) }
        val savedLinkPitch = withContext(Dispatchers.IO) { playbackStore.isLinkPitchToSpeed(book.id) }
        val effectivePitch = AudiobookTimeline.effectivePitchFactor(speed, savedPitch, savedLinkPitch)
        val displayedPitchSt = if (savedLinkPitch) AudiobookTimeline.speedToSemitones(speed) else savedPitch
        val skipSilence = book.audioSkipSilence
        val boostDb = book.audioBoostDb.coerceIn(0, 15)

        if (generation != loadGeneration) return false
        val player = requirePlayer()
        if (_state.value.bookId >= 0) {
            player.pause()
            syncFromPlayer(forcePersist = true)
            statistics.flush(_state.value)
            timer.cancelSleepTimer()
        }
        lastPausedElapsedMs = 0L
        val prev = _state.value
        _state.value = AudiobookSessionState(
            bookId = book.id,
            bookTitle = book.title,
            bookAuthor = authorString,
            status = if (autoPlay) AudiobookPlaybackStatus.Loading else AudiobookPlaybackStatus.Paused,
            tracks = tracks,
            chapters = resolvedChapters,
            currentTrackIndex = startTrack,
            currentTrackPositionMs = startPos,
            bookPositionMs = startBookPos,
            totalDurationMs = totalDurationMs,
            currentChapterIndex = chapterIdx,
            currentChapterTitle = chapter?.title.orEmpty(),
            chapterStartMs = chapter?.bookStartMs ?: 0L,
            chapterDurationMs = chapter?.durationMs ?: totalDurationMs,
            speed = speed,
            pitchSemitones = displayedPitchSt,
            linkPitchToSpeed = savedLinkPitch,
            skipSilence = skipSilence,
            boostDb = boostDb,
            sleepTimerMinutes = prev.sleepTimerMinutes,
            sleepTimerFinishChapter = prev.sleepTimerFinishChapter,
            sleepTimerFadeOut = prev.sleepTimerFadeOut,
            sleepTimerShakeToExtend = prev.sleepTimerShakeToExtend,
            errorMessage = null
        )

        setSteps(steps.first, steps.second)
        player.playWhenReady = false
        player.volume = 1.0f
        playlist.bind(tracks)
        player.setMediaItems(mediaItems, startTrack, startPos)
        player.playbackParameters = PlaybackParameters(speed, effectivePitch)
        player.skipSilenceEnabled = skipSilence
        player.prepare()
        effects.applyLoudnessBoost(exoPlayer?.audioSessionId ?: 0, boostDb)

        if (autoPlay) {
            play()
        }
        return true
    }

    @MainThread
    fun play() {
        val current = _state.value
        if (current.bookId < 0 || current.tracks.isEmpty()) return

        // Stop TTS if active so two audio streams never overlap.
        if (ttsController.state.value.status != TtsPlaybackStatus.Idle) {
            ttsController.pause()
            ttsPlaybackStarter.stop(appContext)
        }

        val player = requirePlayer()
        _state.update { it.copy(errorMessage = null) }
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }

        // Progressive smart rewind after a meaningful pause.
        if (lastPausedElapsedMs > 0L) {
            val pausedFor = SystemClock.elapsedRealtime() - lastPausedElapsedMs
            val rewindMs = AudiobookTimeline.smartRewindMs(pausedFor)
            if (rewindMs > 0L) {
                val trackIdx = player.currentMediaItemIndex.coerceIn(0, current.tracks.lastIndex)
                val chapterFloor = current.chapters.getOrNull(current.currentChapterIndex)
                    ?.takeIf { it.trackIndex == trackIdx }
                    ?.startMs
                    ?: 0L
                val targetPos = (player.currentPosition - rewindMs).coerceAtLeast(chapterFloor)
                player.seekTo(trackIdx, targetPos)
            }
            lastPausedElapsedMs = 0L
        }

        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0, 0L)
        }

        player.volume = 1.0f
        playbackStarter.start(appContext)
        player.play()
        syncFromPlayer(forcePersist = false)
    }

    @MainThread
    fun pause() {
        val player = exoPlayer ?: return
        if (player.isPlaying || player.playWhenReady) {
            lastPausedElapsedMs = SystemClock.elapsedRealtime()
            player.pause()
        }
        statistics.flush(_state.value)
        syncFromPlayer(forcePersist = true)
    }

    @MainThread
    fun stop() {
        ++loadGeneration
        resetSession()
        playbackStarter.stop(appContext)
    }

    private fun resetSession() {
        syncFromPlayer(forcePersist = true)
        statistics.flush(_state.value)
        timer.cancelSleepTimer()
        stopPolling()
        effects.releaseLoudnessEnhancer()
        lastPausedElapsedMs = 0L
        val prev = _state.value
        _state.value = AudiobookSessionState(
            sleepTimerMinutes = prev.sleepTimerMinutes,
            sleepTimerFinishChapter = prev.sleepTimerFinishChapter,
            sleepTimerFadeOut = prev.sleepTimerFadeOut,
            sleepTimerShakeToExtend = prev.sleepTimerShakeToExtend
        )
        // The empty playlist emits a transition at position zero. Detach the book first.
        exoPlayer?.apply {
            playWhenReady = false
            stop()
            clearMediaItems()
            playlist.bind(emptyList())
        }
    }

    @MainThread
    fun setSteps(back: Int, forward: Int) {
        backMs = back * 1000L
        forwardMs = forward * 1000L
    }

    var backMs = SEEK_BACK_MS
        private set
    var forwardMs = SEEK_FORWARD_MS
        private set

    fun skipBrokenTrack() {
        val player = exoPlayer ?: return
        val next = player.currentMediaItemIndex + 1
        if (next !in _state.value.tracks.indices) return
        _state.update { it.copy(errorMessage = null, status = AudiobookPlaybackStatus.Loading) }
        player.seekTo(next, 0)
        play()
    }

    suspend fun detachForEdit(bookId: Int) {
        withContext(Dispatchers.Main.immediate) {
            if (_state.value.bookId == bookId) stop()
        }
        writer.afterWrites { /* Wait for the final position before rewriting tracks. */ }
    }

    @MainThread
    fun seekBy(deltaMs: Long) {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        val liveBookPos = computeLiveBookPositionMs()
        val target = (liveBookPos + deltaMs).coerceIn(0L, current.totalDurationMs.coerceAtLeast(0L))
        seekToBookPositionMs(target)
    }

    @MainThread
    fun seekToBookPositionMs(bookPositionMs: Long) {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        val player = requirePlayer()
        val clamped = bookPositionMs.coerceIn(0L, current.totalDurationMs.coerceAtLeast(0L))
        val (trackIdx, posInTrack) = AudiobookTimeline.bookPositionToTrack(current.tracks, clamped)
        val safeTrack = trackIdx.coerceIn(0, current.tracks.lastIndex)
        player.seekTo(safeTrack, posInTrack)
        updatePositionState(safeTrack, posInTrack)
        writer.persistCurrentPosition(_state.value, force = true)
    }

    @MainThread
    fun seekToChapter(chapterIndex: Int) {
        val current = _state.value
        val chapter = current.chapters.getOrNull(chapterIndex) ?: return
        val player = requirePlayer()
        val safeTrack = chapter.trackIndex.coerceIn(0, current.tracks.lastIndex.coerceAtLeast(0))
        player.seekTo(safeTrack, chapter.startMs.coerceAtLeast(0L))
        updatePositionState(safeTrack, chapter.startMs.coerceAtLeast(0L))
        writer.persistCurrentPosition(_state.value, force = true)
    }

    @MainThread
    fun skipChapter(delta: Int) {
        val current = _state.value
        if (current.chapters.isEmpty()) return
        val currentIdx = current.currentChapterIndex
        if (delta < 0) {
            val chapter = current.chapters.getOrNull(currentIdx)
            val livePos = computeLiveBookPositionMs()
            if (chapter != null && livePos - chapter.bookStartMs > PREVIOUS_CHAPTER_RESTART_THRESHOLD_MS) {
                seekToChapter(currentIdx)
                return
            }
        }
        val targetIdx = (currentIdx + delta).coerceIn(0, current.chapters.lastIndex)
        seekToChapter(targetIdx)
    }

    @MainThread
    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        val cur = _state.value
        val nextPitchSt = if (cur.linkPitchToSpeed) {
            AudiobookTimeline.speedToSemitones(clamped)
        } else {
            cur.pitchSemitones
        }
        val pitchFactor = AudiobookTimeline.effectivePitchFactor(clamped, nextPitchSt, cur.linkPitchToSpeed)
        exoPlayer?.playbackParameters = PlaybackParameters(clamped, pitchFactor)
        _state.update { it.copy(speed = clamped, pitchSemitones = nextPitchSt) }
        writer.persistAudioSettings(_state.value, customSpeed = true)
    }

    @MainThread
    fun setPitchSemitones(semitones: Int) {
        val clamped = semitones.coerceIn(-12, 12)
        val cur = _state.value
        val pitchFactor = AudiobookTimeline.semitonesToPitchFactor(clamped)
        exoPlayer?.playbackParameters = PlaybackParameters(cur.speed, pitchFactor)
        _state.update { it.copy(pitchSemitones = clamped, linkPitchToSpeed = false) }
        val bookId = cur.bookId
        if (bookId >= 0) {
            writer.enqueueWrite {
                playbackStore.setPitchSemitones(bookId, clamped)
                playbackStore.setLinkPitchToSpeed(bookId, false)
            }
        }
    }

    @MainThread
    fun setLinkPitchToSpeed(linked: Boolean) {
        val cur = _state.value
        val bookId = cur.bookId
        val nextPitchSt = if (linked) {
            AudiobookTimeline.speedToSemitones(cur.speed)
        } else {
            cur.pitchSemitones
        }
        val pitchFactor = AudiobookTimeline.effectivePitchFactor(cur.speed, nextPitchSt, linked)
        exoPlayer?.playbackParameters = PlaybackParameters(cur.speed, pitchFactor)
        _state.update { it.copy(linkPitchToSpeed = linked, pitchSemitones = nextPitchSt) }
        if (bookId >= 0) {
            writer.enqueueWrite {
                playbackStore.setLinkPitchToSpeed(bookId, linked)
                if (!linked) {
                    playbackStore.setPitchSemitones(bookId, nextPitchSt)
                }
            }
        }
    }

    @MainThread
    fun resetSpeedAndPitch() {
        val cur = _state.value
        exoPlayer?.playbackParameters = PlaybackParameters(1.0f, 1.0f)
        _state.update { it.copy(speed = 1.0f, pitchSemitones = 0, linkPitchToSpeed = false) }
        writer.persistAudioSettings(_state.value, customSpeed = true)
        if (cur.bookId >= 0) {
            writer.enqueueWrite {
                playbackStore.setPitchSemitones(cur.bookId, 0)
                playbackStore.setLinkPitchToSpeed(cur.bookId, false)
            }
        }
    }

    @MainThread
    fun setSkipSilence(enabled: Boolean) {
        exoPlayer?.skipSilenceEnabled = enabled
        _state.update { it.copy(skipSilence = enabled) }
        writer.persistAudioSettings(_state.value)
    }

    @MainThread
    fun setBoostDb(boostDb: Int) {
        val clamped = boostDb.coerceIn(0, 15)
        _state.update { it.copy(boostDb = clamped) }
        effects.applyLoudnessBoost(exoPlayer?.audioSessionId ?: 0, clamped)
        writer.persistAudioSettings(_state.value)
    }

    @MainThread
    fun addBookmarkAtCurrentPosition(note: String? = null) {
        val current = _state.value
        if (current.bookId < 0 || current.tracks.isEmpty()) return
        val player = exoPlayer
        val trackIdx = (player?.currentMediaItemIndex ?: current.currentTrackIndex)
            .coerceIn(0, current.tracks.lastIndex)
        val posInTrack = (player?.currentPosition ?: current.currentTrackPositionMs).coerceAtLeast(0L)
        val bookPos = AudiobookTimeline.trackToBookPosition(current.tracks, trackIdx, posInTrack)
        val chapterIdx = AudiobookTimeline.chapterIndexAt(current.chapters, bookPos)
        val chapterTitle = current.chapters.getOrNull(chapterIdx)?.title ?: current.currentChapterTitle

        writer.enqueueWrite {
            audiobookRepository.upsertBookmark(
                AudiobookBookmark(
                    bookId = current.bookId,
                    trackIndex = trackIdx,
                    positionMs = posInTrack,
                    bookPositionMs = bookPos,
                    chapterTitle = chapterTitle,
                    note = note?.trim()?.takeIf { it.isNotBlank() },
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    @MainThread
    fun jumpToBookmark(bookmark: AudiobookBookmark) {
        seekToBookPositionMs(bookmark.bookPositionMs)
    }

    @MainThread
    fun deleteBookmark(bookmarkId: Int) {
        writer.enqueueWrite {
            audiobookRepository.deleteBookmark(bookmarkId)
        }
    }

    @MainThread
    fun updateBookmarkNote(bookmark: AudiobookBookmark, note: String?) {
        writer.enqueueWrite {
            audiobookRepository.upsertBookmark(
                bookmark.copy(note = note?.trim()?.takeIf { it.isNotBlank() })
            )
        }
    }

    @MainThread
    fun cycleSpeedPreset(): Float {
        val presets = floatArrayOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        val cur = _state.value.speed
        val next = presets.firstOrNull { it > cur + 0.04f } ?: presets.first()
        setSpeed(next)
        return next
    }

    @MainThread
    fun onBookDeleted(bookId: Int) {
        if (_state.value.bookId == bookId) {
            stop()
        }
    }

    @MainThread
    fun releasePlayerIfIdle() {
        if (!_state.value.isSessionActive) {
            effects.releaseLoudnessEnhancer()
            exoPlayer?.removeListener(playerListener)
            exoPlayer?.release()
            exoPlayer = null
        }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                syncFromPlayer(forcePersist = false)
                timer.checkSleepTimerChapterBoundary()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun syncFromPlayer(forcePersist: Boolean) {
        val player = exoPlayer ?: return
        val current = _state.value
        if (current.bookId < 0 || current.tracks.isEmpty() || player.mediaItemCount == 0) return

        val trackIdx = player.currentMediaItemIndex.coerceIn(0, current.tracks.lastIndex)
        val posInTrack = player.currentPosition.coerceAtLeast(0L)
        val nextStatus = when {
            player.playerError != null -> AudiobookPlaybackStatus.Error
            player.playbackState == Player.STATE_BUFFERING && player.playWhenReady -> AudiobookPlaybackStatus.Loading
            !player.playWhenReady -> AudiobookPlaybackStatus.Paused
            player.isPlaying -> AudiobookPlaybackStatus.Playing
            player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED ->
                AudiobookPlaybackStatus.Paused
            else -> current.status
        }

        val bookPos = AudiobookTimeline.trackToBookPosition(current.tracks, trackIdx, posInTrack)
        val chapterIdx = AudiobookTimeline.chapterIndexAt(current.chapters, bookPos)
        val chapter = current.chapters.getOrNull(chapterIdx)

        _state.update {
            it.copy(
                status = nextStatus,
                currentTrackIndex = trackIdx,
                currentTrackPositionMs = posInTrack,
                bookPositionMs = bookPos,
                currentChapterIndex = chapterIdx,
                currentChapterTitle = chapter?.title ?: it.currentChapterTitle,
                chapterStartMs = chapter?.bookStartMs ?: 0L,
                chapterDurationMs = chapter?.durationMs ?: it.totalDurationMs
            )
        }

        writer.persistCurrentPosition(_state.value, forcePersist)
    }

    private fun updatePositionState(trackIndex: Int, posInTrackMs: Long) {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        val bookPos = AudiobookTimeline.trackToBookPosition(current.tracks, trackIndex, posInTrackMs)
        val chapterIdx = AudiobookTimeline.chapterIndexAt(current.chapters, bookPos)
        val chapter = current.chapters.getOrNull(chapterIdx)
        _state.update {
            it.copy(
                currentTrackIndex = trackIndex,
                currentTrackPositionMs = posInTrackMs,
                bookPositionMs = bookPos,
                currentChapterIndex = chapterIdx,
                currentChapterTitle = chapter?.title ?: it.currentChapterTitle,
                chapterStartMs = chapter?.bookStartMs ?: 0L,
                chapterDurationMs = chapter?.durationMs ?: it.totalDurationMs
            )
        }
    }

    private fun computeLiveBookPositionMs(): Long {
        val current = _state.value
        val player = exoPlayer ?: return current.bookPositionMs
        if (current.tracks.isEmpty()) return current.bookPositionMs
        val trackIdx = player.currentMediaItemIndex.coerceIn(0, current.tracks.lastIndex)
        val pos = player.currentPosition.coerceAtLeast(0L)
        return AudiobookTimeline.trackToBookPosition(current.tracks, trackIdx, pos)
    }

    private fun reconcileTrackDurationFromPlayer() {
        val player = exoPlayer ?: return
        val current = _state.value
        if (current.tracks.isEmpty()) return
        val trackIdx = player.currentMediaItemIndex
        if (trackIdx !in current.tracks.indices) return
        val duration = player.duration
        if (duration <= 0L || duration == C.TIME_UNSET) return

        val updated = AudiobookTimeline.withKnownDuration(current, trackIdx, duration)
        if (updated === current) return
        _state.value = updated
        writer.enqueueWrite { audiobookRepository.resolveDuration(current.bookId, trackIdx, duration) }
    }


}


@UnstableApi
internal fun newAudiobookPlayer(appContext: Context, playlist: AudiobookPlaylist = AudiobookPlaylist(appContext)): ExoPlayer {
    val attrs = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
        .build()
    return ExoPlayer.Builder(appContext, playlist.mediaSourceFactory())
        .setAudioAttributes(attrs, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setSeekBackIncrementMs(SEEK_BACK_MS)
        .setSeekForwardIncrementMs(SEEK_FORWARD_MS)
        .build()
}
