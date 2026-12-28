/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.tts

import androidx.annotation.MainThread
import com.byteflipper.everbook.domain.reader.ReaderText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlin.math.roundToLong

sealed class TtsControllerEvent {
    data class ScrollToReaderText(val bookId: Int, val readerTextIndex: Int) : TtsControllerEvent()
    data object NotifyPlayerSeeked : TtsControllerEvent()
    data object RequestStopService : TtsControllerEvent()
}

/**
 * Single-session TTS orchestrator shared by the playback service and reader UI.
 */
@Singleton
@MainThread
class TtsController @Inject constructor(
    private val registry: TtsProviderRegistry,
    private val planner: TtsUtterancePlanner,
    private val clock: TtsClock,
    private val preferences: TtsPreferencesRepository,
    private val planFactory: TtsBookPlanFactory = DefaultTtsBookPlanFactory(planner),
    private val sleepTimerFeedback: TtsSleepTimerFeedback = TtsSleepTimerFeedback.NoOp
) {
    private var loadGeneration = 0L
    private var playbackGeneration = 0L
    private var readingPreferences = false
    private data class PreparedBook(
        val plan: TtsBookPlan, val fingerprint: String, val lyrics: List<ReaderText>
    )
    private var planJob: Deferred<PreparedBook>? = null

    // A restore reads the book off-thread. Reject it if a load or stop intervenes.
    internal fun restorationGeneration(): Long? =
        loadGeneration.takeIf { !readingPreferences && planJob == null && state.value.totalUnits == 0 }

    private fun cancelPlan() {
        loadGeneration++
        readingPreferences = false
        planJob?.cancel()
        planJob = null
    }

    private val _state = MutableStateFlow(TtsSessionState())
    val state: StateFlow<TtsSessionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<TtsControllerEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<TtsControllerEvent> = _events.asSharedFlow()

    private var units: List<TtsUtterance> = emptyList()
    private var sourceText: List<ReaderText> = emptyList()
    private var chapterEntries: List<Pair<Int, String>> = emptyList()
    private var chapterStartBaseMs = LongArray(0)
    private var paragraphReaderIndices = IntArray(0)
    private var paragraphUnitIndices = IntArray(0)
    private var coverArtBytes: ByteArray? = null
    private var lastLoadedReaderTextSize: Int = 0
    private var totalBaseDurationMs: Long = 0L
    private var config: TtsEngineConfig = TtsEngineConfig(
        localeTag = "",
        voiceId = "",
        rate = 1f,
        pitch = 1f
    )
    private var activeProvider: TtsProvider = registry.get(TtsProviderId.SYSTEM)
    private var speakJob: Job? = null
    private var prefetchJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepTimerGraceJob: Job? = null
    private var sleepTimerTargetChapterIndex: Int? = null
    private var lastSleepTimerMinutes: Int = 30
    private var linkPitchToSpeed: Boolean = false
    private var seekBackSeconds: Int = 10
    private var seekForwardSeconds: Int = 30
    @Volatile
    private var stopAfterCurrentUtteranceForSleepTimer = false
    private var pausedUnitIndex: Int = -1
    private var pausedCharOffsetInUnit: Int = 0
    private var pausedElapsedBaseInUnitMs: Long = 0L
    private var pausedAudioPositionMs: Long? = null
    private var activeAudioPositionMs: Long? = null
    private var activeUtteranceUnitIndex: Int = -1
    private var activeUtteranceCharOffset: Int = 0
    private var activeUtteranceStartElapsedMs: Long = 0L
    private var activeUtteranceStartBaseOffsetMs: Long = 0L
    private var activeUtteranceRate: Float = 1f
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stopOnTaskRemoval = false

    init {
        controllerScope.launch {
            preferences.changes.collect {
                stopOnTaskRemoval = it.stopOnTaskRemoval
                linkPitchToSpeed = it.linkPitchToSpeed
                seekBackSeconds = it.seekBackSeconds.coerceIn(3, 60)
                seekForwardSeconds = it.seekForwardSeconds.coerceIn(3, 60)
                val nextConfig = it.engineConfig()
                _state.update { current ->
                    current.copy(
                        pitch = nextConfig.pitch,
                        linkPitchToSpeed = it.linkPitchToSpeed,
                        seekBackSeconds = seekBackSeconds,
                        seekForwardSeconds = seekForwardSeconds,
                        providerId = nextConfig.providerId
                    )
                }
                applyPreferences(nextConfig)
            }
        }
    }

    private fun applyPreferences(next: TtsEngineConfig) {
        if (next == config) return
        if (planJob != null) {
            updateConfig(next)
            return
        }
        val wasPlaying = _state.value.status.let {
            it == TtsPlaybackStatus.Playing || it == TtsPlaybackStatus.Preparing ||
                it == TtsPlaybackStatus.Buffering
        }
        if (wasPlaying) pause()
        updateConfig(next)
        if (wasPlaying) play()
    }

    private fun clearPausedPosition() {
        pausedUnitIndex = -1
        pausedCharOffsetInUnit = 0
        pausedElapsedBaseInUnitMs = 0L
        pausedAudioPositionMs = null
        activeAudioPositionMs = null
        activeUtteranceUnitIndex = -1
        activeUtteranceCharOffset = 0
        activeUtteranceStartElapsedMs = 0L
        activeUtteranceStartBaseOffsetMs = 0L
    }

    private fun wordAlignedOffsetIn(text: String, rawOffset: Int): Int {
        if (text.isEmpty()) return 0
        val idx = rawOffset.coerceIn(0, text.length)
        if (idx == 0 || idx >= text.length) return idx
        if (text[idx].isWhitespace()) {
            var next = idx
            while (next < text.length && text[next].isWhitespace()) next++
            return next
        }
        var start = idx
        while (start > 0 && !text[start - 1].isWhitespace()) {
            start--
        }
        return start
    }

    fun currentCoverArt(): ByteArray? = coverArtBytes

    fun totalReaderTextCount(): Int = lastLoadedReaderTextSize
    fun currentSourceText(): List<ReaderText> = sourceText

    fun clearSessionIfIdle(bookId: Int) {
        if (_state.value.status == TtsPlaybackStatus.Idle && (_state.value.bookId == bookId || bookId < 0)) {
            cancelPlan()
            playbackGeneration++
            speakJob?.cancel()
            prefetchJob?.cancel()
            sleepTimerJob?.cancel()
            sleepTimerGraceJob?.cancel()
            speakJob = null
            prefetchJob = null
            sleepTimerJob = null
            sleepTimerGraceJob = null
            sleepTimerTargetChapterIndex = null
            sleepTimerFeedback.stopShakeDetection()
            stopAfterCurrentUtteranceForSleepTimer = false
            clearPausedPosition()
            activeProvider.setVolume(1f)
            units = emptyList()
            sourceText = emptyList()
            chapterEntries = emptyList()
            chapterStartBaseMs = LongArray(0)
            paragraphReaderIndices = IntArray(0)
            paragraphUnitIndices = IntArray(0)
            coverArtBytes = null
            lastLoadedReaderTextSize = 0
            totalBaseDurationMs = 0L
            _state.value = TtsSessionState()
        }
    }

    suspend fun loadBook(
        bookId: Int,
        bookTitle: String,
        bookAuthor: String = "",
        coverArtBytes: ByteArray? = null,
        text: List<ReaderText>,
        startReaderTextIndex: Int,
        textSource: TtsTextSource = TtsTextSource(),
        resumeSnapshot: TtsPlaybackSnapshot? = null
    ): Boolean = withContext(Dispatchers.Main.immediate) {
        cancelPlan()
        val generation = loadGeneration
        readingPreferences = true
        val settings = try {
            preferences.get()
        } finally {
            if (generation == loadGeneration) readingPreferences = false
        }
        currentCoroutineContext().ensureActive()
        if (generation != loadGeneration) return@withContext false
        stopOnTaskRemoval = settings.stopOnTaskRemoval
        linkPitchToSpeed = settings.linkPitchToSpeed
        seekBackSeconds = settings.seekBackSeconds.coerceIn(3, 60)
        seekForwardSeconds = settings.seekForwardSeconds.coerceIn(3, 60)
        val engineConfig = settings.engineConfig()
        val current = _state.value
        val sameBook = current.bookId == bookId
        playbackGeneration++
        speakJob?.cancel()
        prefetchJob?.cancel()
        speakJob = null
        prefetchJob = null
        activeProvider.stop()
        if (_state.value.bookId != bookId) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            sleepTimerGraceJob?.cancel()
            sleepTimerGraceJob = null
            sleepTimerTargetChapterIndex = null
            sleepTimerFeedback.stopShakeDetection()
        }
        this@TtsController.config = engineConfig
        this@TtsController.coverArtBytes = coverArtBytes
        this@TtsController.lastLoadedReaderTextSize = text.size
        activeProvider = registry.get(engineConfig.providerId)
        activeProvider.setVolume(1f)
        stopAfterCurrentUtteranceForSleepTimer = false
        clearPausedPosition()
        units = emptyList()
        sourceText = emptyList()
        chapterEntries = emptyList()
        chapterStartBaseMs = LongArray(0)
        paragraphUnitIndices = IntArray(0)
        paragraphReaderIndices = IntArray(0)
        totalBaseDurationMs = 0L
        _state.value = TtsSessionState(
            status = TtsPlaybackStatus.Preparing, bookId = bookId,
            bookTitle = bookTitle, bookAuthor = bookAuthor, rate = engineConfig.rate,
            pitch = engineConfig.pitch, linkPitchToSpeed = settings.linkPitchToSpeed,
            seekBackSeconds = seekBackSeconds, seekForwardSeconds = seekForwardSeconds,
            providerId = engineConfig.providerId,
            sleepTimerMode = if (sameBook) current.sleepTimerMode else TtsSleepTimerMode.OFF,
            sleepTimerMinutes = if (sameBook) current.sleepTimerMinutes else 0,
            sleepTimerRemainingSeconds = if (sameBook) current.sleepTimerRemainingSeconds else 0,
            sleepTimerFinishChapter = if (sameBook) current.sleepTimerFinishChapter else false,
            sleepTimerFadeOut = if (sameBook) current.sleepTimerFadeOut else true,
            sleepTimerShakeToExtend = if (sameBook) current.sleepTimerShakeToExtend else true
        )
        val task = controllerScope.async {
            val plan = planFactory.build(text, settings.skipChapterTitles,
                minOf(activeProvider.capabilities.maxCharsPerRequest, TtsUtterancePlanner.MAX_UTTERANCE_CHARS))
            withContext(Dispatchers.Default) {
                val context = currentCoroutineContext()
                val fingerprint = ttsSourceFingerprint(text) { context.ensureActive() }
                val lyrics = text.map {
                    context.ensureActive()
                    // Keep source indices, but never retain reader bitmaps in the playback singleton.
                    when (it) {
                        is ReaderText.Text, is ReaderText.Chapter -> it
                        else -> ReaderText.Separator
                    }
                }
                PreparedBook(plan, fingerprint, lyrics)
            }
        }
        planJob = task
        val prepared = try {
            task.await()
        } catch (error: CancellationException) {
            task.cancel()
            if (generation == loadGeneration) {
                _state.update { it.copy(status = TtsPlaybackStatus.Idle) }
            }
            throw error
        } catch (error: Exception) {
            if (generation == loadGeneration) {
                _state.update { it.copy(status = TtsPlaybackStatus.Error, errorMessage = error.message) }
            }
            return@withContext false
        } finally {
            if (generation == loadGeneration) planJob = null
        }
        currentCoroutineContext().ensureActive()
        if (generation != loadGeneration) return@withContext false
        val plan = prepared.plan
        val source = textSource.copy(fingerprint = prepared.fingerprint)
        val resume = resumeSnapshot?.takeIf {
            it.bookId == bookId && it.textSource.translationId == source.translationId &&
                (it.textSource.fingerprint.isEmpty() || it.textSource.fingerprint == source.fingerprint)
        }
        units = plan.units
        sourceText = prepared.lyrics
        chapterEntries = plan.chapters
        chapterStartBaseMs = plan.chapterStarts
        paragraphReaderIndices = plan.paragraphReaders
        paragraphUnitIndices = plan.paragraphUnits
        totalBaseDurationMs = plan.totalBaseDurationMs
        val startIndex = resume?.readerTextIndex ?: startReaderTextIndex
        val unitIndex = resume?.let { saved ->
            units.indexOfLast { it.readerTextIndex == startIndex &&
                it.charOffsetInParagraph <= saved.charOffsetInParagraph }.takeIf { it >= 0 }
        } ?: planner.findUnitIndexAtOrAfter(units, startIndex)
        val unit = units.getOrNull(unitIndex)
        val readerIndex = unit?.readerTextIndex ?: startReaderTextIndex
        if (resume != null && unit != null) {
            pausedUnitIndex = unitIndex
            pausedCharOffsetInUnit = wordAlignedOffsetIn(unit.text,
                unit.spokenOffset(resume.charOffsetInParagraph))
            val sameUnit = resume.unitTextKey == ttsTextKey(unit.text)
            pausedAudioPositionMs = resume.audioPositionMs?.takeIf {
                sameUnit && resume.audioConfigKey == config.audioKey()
            }
            pausedElapsedBaseInUnitMs = if (sameUnit) {
                resume.elapsedBaseInUnitMs.coerceIn(0L, unit.baseDurationMs)
            } else {
                (unit.baseDurationMs * pausedCharOffsetInUnit.toDouble() /
                    unit.text.length.coerceAtLeast(1)).roundToLong()
            }
        }
        val basePosMs = (unit?.baseStartMs ?: 0L) + pausedElapsedBaseInUnitMs
        _state.update {
            TtsSessionState(
                status = TtsPlaybackStatus.Idle,
                bookId = bookId,
                bookTitle = bookTitle,
                bookAuthor = bookAuthor,
                chapterTitle = resolveChapterTitle(readerIndex),
                chapterIndex = resolveChapterIndex(readerIndex),
                chapterCount = chapterEntries.size,
                unitIndex = unitIndex,
                totalUnits = units.size,
                readerTextIndex = readerIndex,
                textSource = source,
                charStart = unit?.rawRange(pausedCharOffsetInUnit, pausedCharOffsetInUnit)?.start,
                progress = timeProgressFor(basePosMs, unitIndex),
                currentPositionMs = scaleBaseMsToEffectiveMs(basePosMs, config.rate),
                totalDurationMs = scaleBaseMsToEffectiveMs(totalBaseDurationMs, config.rate),
                chapterStartPositionMs = computeChapterStartPositionMs(readerIndex, config.rate),
                chapterDurationMs = computeChapterDurationMs(readerIndex, config.rate),
                chapterRemainingMs = computeChapterRemainingMs(basePosMs, readerIndex, config.rate),
                rate = config.rate,
                pitch = config.pitch,
                linkPitchToSpeed = linkPitchToSpeed,
                seekBackSeconds = seekBackSeconds,
                seekForwardSeconds = seekForwardSeconds,
                providerId = config.providerId,
                currentTextPreview = unit?.text.orEmpty().take(120),
                sleepTimerMode = it.sleepTimerMode,
                sleepTimerMinutes = it.sleepTimerMinutes,
                sleepTimerRemainingSeconds = it.sleepTimerRemainingSeconds,
                sleepTimerFinishChapter = it.sleepTimerFinishChapter,
                sleepTimerFadeOut = it.sleepTimerFadeOut,
                sleepTimerShakeToExtend = it.sleepTimerShakeToExtend
            )
        }
        true
    }

    private fun updateConfig(engineConfig: TtsEngineConfig) {
        if (engineConfig.providerId != config.providerId) activeProvider.releasePlaybackResources()
        if (engineConfig != config) pausedAudioPositionMs = null
        config = engineConfig
        activeProvider = registry.get(engineConfig.providerId)
        activeProvider.applyConfig(engineConfig)
        _state.update { current ->
            val unit = units.getOrNull(current.unitIndex)
            val basePosMs = currentBasePositionMs(unit, current.charStart)
            current.copy(
                rate = engineConfig.rate,
                pitch = engineConfig.pitch,
                linkPitchToSpeed = linkPitchToSpeed,
                providerId = engineConfig.providerId,
                currentPositionMs = scaleBaseMsToEffectiveMs(basePosMs, engineConfig.rate),
                totalDurationMs = scaleBaseMsToEffectiveMs(totalBaseDurationMs, engineConfig.rate),
                chapterStartPositionMs = computeChapterStartPositionMs(
                    readerTextIndex = current.readerTextIndex,
                    rate = engineConfig.rate
                ),
                chapterDurationMs = computeChapterDurationMs(
                    readerTextIndex = current.readerTextIndex,
                    rate = engineConfig.rate
                ),
                chapterRemainingMs = computeChapterRemainingMs(
                    basePosMs = basePosMs,
                    readerTextIndex = current.readerTextIndex,
                    rate = engineConfig.rate
                ),
                progress = timeProgressFor(basePosMs, current.unitIndex)
            )
        }
    }

    fun updateRate(rate: Float) {
        controllerScope.launch {
            preferences.update {
                val maxRate = if (provider == TtsProviderId.FISH_AUDIO) 2f else 2.5f
                val clampedRate = rate.coerceIn(0.5f, maxRate)
                copy(
                    rate = clampedRate,
                    pitch = if (linkPitchToSpeed) clampedRate.coerceIn(0.5f, 2f) else pitch
                )
            }
        }
    }

    fun updatePitchSemitones(semitones: Int) {
        val pitchFactor = com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
            .semitonesToPitchFactor(semitones)
            .coerceIn(0.5f, 2.0f)
        controllerScope.launch {
            preferences.update {
                copy(pitch = pitchFactor, linkPitchToSpeed = false)
            }
        }
    }

    fun updateLinkPitchToSpeed(linked: Boolean) {
        controllerScope.launch {
            preferences.update {
                val nextPitch = if (linked) rate.coerceIn(0.5f, 2.0f) else pitch
                copy(linkPitchToSpeed = linked, pitch = nextPitch)
            }
        }
    }

    fun resetRateAndPitch() {
        controllerScope.launch {
            preferences.update { copy(rate = 1f, pitch = 1f, linkPitchToSpeed = false) }
        }
    }

    fun updateSeekSteps(backSeconds: Int, forwardSeconds: Int) {
        val safeBack = backSeconds.coerceIn(3, 60)
        val safeForward = forwardSeconds.coerceIn(3, 60)
        seekBackSeconds = safeBack
        seekForwardSeconds = safeForward
        _state.update { it.copy(seekBackSeconds = safeBack, seekForwardSeconds = safeForward) }
        controllerScope.launch {
            preferences.update {
                copy(seekBackSeconds = safeBack, seekForwardSeconds = safeForward)
            }
        }
    }

    fun seekToReaderTextIndex(readerTextIndex: Int) {
        if (units.isEmpty()) return
        val targetUnitIndex = planner.findUnitIndexAtOrAfter(units, readerTextIndex)
        seekToUnit(targetUnitIndex)
    }

    fun seekToPositionMs(positionMs: Long) {
        if (units.isEmpty() || totalBaseDurationMs <= 0L) return
        val effectiveTotal = scaleBaseMsToEffectiveMs(totalBaseDurationMs)
        val clampedEffective = positionMs.coerceIn(0L, effectiveTotal)
        val targetBasePosMs = scaleEffectiveMsToBaseMs(clampedEffective).coerceIn(0L, totalBaseDurationMs)
        val targetUnitIndex = planner.findUnitIndexAtPositionMs(units, targetBasePosMs)
        val unit = units[targetUnitIndex]
        val offsetInUnitBaseMs = (targetBasePosMs - unit.baseStartMs)
            .coerceIn(0L, unit.baseDurationMs.coerceAtLeast(0L))

        if (offsetInUnitBaseMs < 600L || unit.baseDurationMs < 1_500L || unit.text.length <= 16) {
            seekToUnit(targetUnitIndex)
            return
        }

        val frac = (offsetInUnitBaseMs.toDouble() / unit.baseDurationMs.toDouble()).coerceIn(0.0, 0.94)
        val charOffset = wordAlignedOffsetIn(unit.text, (frac * unit.text.length).roundToInt())
        if (charOffset <= 0 || charOffset >= unit.text.length) {
            seekToUnit(targetUnitIndex)
            return
        }

        val wasActive = _state.value.status.let {
            it == TtsPlaybackStatus.Playing ||
                it == TtsPlaybackStatus.Preparing ||
                it == TtsPlaybackStatus.Buffering
        }
        playbackGeneration++
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        speakJob?.cancel()
        prefetchJob?.cancel()
        clearPausedPosition()
        activeProvider.stop()

        val alignedBaseOffsetMs = (
            unit.baseDurationMs.toDouble() *
                (charOffset.toDouble() / unit.text.length.coerceAtLeast(1).toDouble())
            ).roundToLong().coerceIn(0L, unit.baseDurationMs.coerceAtLeast(0L))
        val alignedBasePosMs = unit.baseStartMs + alignedBaseOffsetMs

        pausedUnitIndex = targetUnitIndex
        pausedCharOffsetInUnit = charOffset
        pausedElapsedBaseInUnitMs = alignedBaseOffsetMs
        pausedAudioPositionMs = null

        val rawStart = unit.rawRange(charOffset, charOffset).start
        _state.update {
            it.copy(
                chapterTitle = resolveChapterTitle(unit.readerTextIndex),
                chapterIndex = resolveChapterIndex(unit.readerTextIndex),
                chapterCount = chapterEntries.size,
                unitIndex = targetUnitIndex,
                totalUnits = units.size,
                readerTextIndex = unit.readerTextIndex,
                progress = timeProgressFor(alignedBasePosMs, targetUnitIndex),
                currentPositionMs = scaleBaseMsToEffectiveMs(alignedBasePosMs),
                totalDurationMs = scaleBaseMsToEffectiveMs(totalBaseDurationMs),
                chapterStartPositionMs = computeChapterStartPositionMs(unit.readerTextIndex),
                chapterDurationMs = computeChapterDurationMs(unit.readerTextIndex),
                chapterRemainingMs = computeChapterRemainingMs(
                    basePosMs = alignedBasePosMs,
                    readerTextIndex = unit.readerTextIndex
                ),
                currentTextPreview = unit.text.take(120),
                charStart = rawStart,
                charEnd = null,
                timingQuality = TtsTimingQuality.UNAVAILABLE
            )
        }
        _events.tryEmit(TtsControllerEvent.ScrollToReaderText(_state.value.bookId, unit.readerTextIndex))
        _events.tryEmit(TtsControllerEvent.NotifyPlayerSeeked)
        if (wasActive) {
            play()
        }
    }

    fun seekByDeltaMs(deltaMs: Long) {
        if (deltaMs == 0L || units.isEmpty() || totalBaseDurationMs <= 0L) return
        seekToPositionMs(liveCurrentPositionMs() + deltaMs)
    }

    private fun liveCurrentPositionMs(): Long {
        val current = _state.value
        val isSpeaking = current.status == TtsPlaybackStatus.Playing ||
            current.status == TtsPlaybackStatus.Buffering
        val unit = units.getOrNull(current.unitIndex)
        if (isSpeaking && unit != null &&
            activeUtteranceUnitIndex == current.unitIndex &&
            activeUtteranceStartElapsedMs > 0L
        ) {
            val wallElapsedMs = (clock.elapsedRealtime() - activeUtteranceStartElapsedMs).coerceAtLeast(0L)
            val elapsedBaseInUnit = (activeUtteranceStartBaseOffsetMs +
                scaleEffectiveMsToBaseMs(wallElapsedMs, activeUtteranceRate))
                .coerceIn(0L, unit.baseDurationMs.coerceAtLeast(0L))
            val liveEffective = scaleBaseMsToEffectiveMs(unit.baseStartMs + elapsedBaseInUnit)
            return maxOf(current.currentPositionMs, liveEffective)
        }
        return current.currentPositionMs
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, MAX_SLEEP_TIMER_MINUTES)
        if (clamped == 0) {
            clearSleepTimer()
            return
        }
        val cur = _state.value
        startSleepTimer(
            minutes = clamped,
            finishCurrentChapter = false,
            fadeOut = cur.sleepTimerFadeOut,
            shakeToExtend = cur.sleepTimerShakeToExtend
        )
    }

    fun startSleepTimer(
        minutes: Int,
        finishCurrentChapter: Boolean,
        fadeOut: Boolean,
        shakeToExtend: Boolean
    ) {
        val clamped = minutes.coerceIn(0, MAX_SLEEP_TIMER_MINUTES)
        cancelSleepTimerJobsOnly()
        if (clamped > 0) {
            lastSleepTimerMinutes = clamped
        }

        if (clamped == 0 && !finishCurrentChapter) {
            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.OFF,
                    sleepTimerMinutes = 0,
                    sleepTimerRemainingSeconds = 0,
                    sleepTimerFinishChapter = false,
                    sleepTimerFadeOut = fadeOut,
                    sleepTimerShakeToExtend = shakeToExtend
                )
            }
            return
        }

        if (clamped == 0 && finishCurrentChapter) {
            sleepTimerTargetChapterIndex = resolveChapterIndex(_state.value.readerTextIndex)
            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.END_OF_CHAPTER,
                    sleepTimerMinutes = 0,
                    sleepTimerRemainingSeconds = 0,
                    sleepTimerFinishChapter = true,
                    sleepTimerFadeOut = fadeOut,
                    sleepTimerShakeToExtend = shakeToExtend
                )
            }
            if (shakeToExtend) attachSleepTimerShakeDetector()
            return
        }

        val totalSeconds = clamped * 60
        _state.update {
            it.copy(
                sleepTimerMode = TtsSleepTimerMode.MINUTES,
                sleepTimerMinutes = clamped,
                sleepTimerRemainingSeconds = totalSeconds,
                sleepTimerFinishChapter = finishCurrentChapter,
                sleepTimerFadeOut = fadeOut,
                sleepTimerShakeToExtend = shakeToExtend
            )
        }
        if (shakeToExtend) attachSleepTimerShakeDetector()

        sleepTimerJob = controllerScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                val cur = _state.value
                val currentStatus = cur.status
                val isActive = currentStatus == TtsPlaybackStatus.Playing ||
                    currentStatus == TtsPlaybackStatus.Preparing ||
                    currentStatus == TtsPlaybackStatus.Buffering
                if (isActive) {
                    remaining -= 1
                    _state.update { it.copy(sleepTimerRemainingSeconds = remaining) }
                    val shouldFade = cur.sleepTimerFadeOut &&
                        !(cur.sleepTimerFinishChapter && chapterEntries.size > 1) &&
                        remaining in 1..10
                    if (shouldFade) {
                        activeProvider.setVolume((remaining / 10f).coerceIn(0.08f, 1f))
                    } else {
                        activeProvider.setVolume(1f)
                    }
                }
            }
            val endState = _state.value
            if (endState.sleepTimerFinishChapter && chapterEntries.size > 1) {
                activeProvider.setVolume(1f)
                sleepTimerTargetChapterIndex = resolveChapterIndex(endState.readerTextIndex)
                _state.update {
                    it.copy(
                        sleepTimerMode = TtsSleepTimerMode.END_OF_CHAPTER,
                        sleepTimerRemainingSeconds = 0
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.OFF,
                    sleepTimerMinutes = 0,
                    sleepTimerRemainingSeconds = 0
                )
            }
            val currentStatus = _state.value.status
            if (currentStatus == TtsPlaybackStatus.Playing || currentStatus == TtsPlaybackStatus.Buffering) {
                stopAfterCurrentUtteranceForSleepTimer = true
            } else {
                pause()
                activeProvider.setVolume(1f)
                startSleepTimerGraceWindow()
            }
        }
    }

    fun clearSleepTimer() {
        cancelSleepTimerJobsOnly()
        _state.update {
            it.copy(
                sleepTimerMode = TtsSleepTimerMode.OFF,
                sleepTimerMinutes = 0,
                sleepTimerRemainingSeconds = 0,
                sleepTimerFinishChapter = false
            )
        }
    }

    fun toggleSleepTimerEndOfChapter() {
        val cur = _state.value
        if (cur.sleepTimerMode == TtsSleepTimerMode.END_OF_CHAPTER) {
            clearSleepTimer()
        } else {
            startSleepTimer(
                minutes = 0,
                finishCurrentChapter = true,
                fadeOut = cur.sleepTimerFadeOut,
                shakeToExtend = cur.sleepTimerShakeToExtend
            )
        }
    }

    private fun cancelSleepTimerJobsOnly() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerGraceJob?.cancel()
        sleepTimerGraceJob = null
        sleepTimerTargetChapterIndex = null
        stopAfterCurrentUtteranceForSleepTimer = false
        sleepTimerFeedback.stopShakeDetection()
        activeProvider.setVolume(1f)
    }

    private fun attachSleepTimerShakeDetector() {
        sleepTimerFeedback.startShakeDetection {
            controllerScope.launch {
                onSleepTimerShakeDetected()
            }
        }
    }

    private fun startSleepTimerGraceWindow() {
        if (!_state.value.sleepTimerShakeToExtend) {
            sleepTimerFeedback.stopShakeDetection()
            return
        }
        sleepTimerGraceJob?.cancel()
        attachSleepTimerShakeDetector()
        sleepTimerGraceJob = controllerScope.launch {
            delay(SLEEP_SHAKE_GRACE_WINDOW_MS)
            if (_state.value.sleepTimerMode == TtsSleepTimerMode.OFF) {
                sleepTimerFeedback.stopShakeDetection()
            }
        }
    }

    private fun onSleepTimerShakeDetected() {
        val current = _state.value
        if (!current.sleepTimerShakeToExtend || current.bookId < 0) return
        when (current.sleepTimerMode) {
            TtsSleepTimerMode.MINUTES -> {
                val remainingMin = ((current.sleepTimerRemainingSeconds + 59) / 60).coerceAtLeast(0)
                val nextMin = (remainingMin + SLEEP_SHAKE_EXTEND_MINUTES)
                    .coerceIn(SLEEP_SHAKE_EXTEND_MINUTES, MAX_SLEEP_TIMER_MINUTES)
                sleepTimerFeedback.vibrateExtendConfirmation()
                startSleepTimer(
                    minutes = nextMin,
                    finishCurrentChapter = current.sleepTimerFinishChapter,
                    fadeOut = current.sleepTimerFadeOut,
                    shakeToExtend = current.sleepTimerShakeToExtend
                )
            }

            TtsSleepTimerMode.END_OF_CHAPTER -> {
                val baseTarget = sleepTimerTargetChapterIndex ?: resolveChapterIndex(current.readerTextIndex)
                val nextTarget = (baseTarget + 1).coerceAtMost((chapterEntries.lastIndex).coerceAtLeast(0))
                sleepTimerTargetChapterIndex = nextTarget
                sleepTimerFeedback.vibrateExtendConfirmation()
            }

            TtsSleepTimerMode.OFF -> {
                val isPausedOrIdle = current.status == TtsPlaybackStatus.Paused ||
                    current.status == TtsPlaybackStatus.Idle
                if (sleepTimerGraceJob?.isActive == true && isPausedOrIdle) {
                    sleepTimerFeedback.vibrateExtendConfirmation()
                    play()
                    startSleepTimer(
                        minutes = SLEEP_SHAKE_EXTEND_MINUTES,
                        finishCurrentChapter = current.sleepTimerFinishChapter,
                        fadeOut = current.sleepTimerFadeOut,
                        shakeToExtend = current.sleepTimerShakeToExtend
                    )
                }
            }
        }
    }

    fun play() {
        if (planJob != null) return
        val generation = ++playbackGeneration
        speakJob?.cancel()
        prefetchJob?.cancel()
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        speakJob = controllerScope.launch {
            if (units.isEmpty()) {
                _state.update {
                    it.copy(
                        status = TtsPlaybackStatus.Error,
                        errorMessage = "No speakable text"
                    )
                }
                return@launch
            }
            try {
                activeProvider = registry.get(config.providerId)
                _state.update { it.copy(status = TtsPlaybackStatus.Preparing, errorMessage = null) }
                val prepared = activeProvider.prepare(config)
                currentCoroutineContext().ensureActive()
                when (prepared) {
                    is TtsPrepareResult.Ready -> Unit
                    is TtsPrepareResult.MissingLanguageData -> {
                        _state.update {
                            it.copy(
                                status = TtsPlaybackStatus.Error,
                                errorMessage = "Missing language data: ${prepared.localeTag}"
                            )
                        }
                        return@launch
                    }

                    is TtsPrepareResult.Error -> {
                        _state.update {
                            it.copy(
                                status = TtsPlaybackStatus.Error,
                                errorMessage = prepared.message
                            )
                        }
                        return@launch
                    }
                }
                currentCoroutineContext().ensureActive()
                speakLoop(generation)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                _state.update {
                    it.copy(status = TtsPlaybackStatus.Error, errorMessage = e.message ?: "TTS error")
                }
            }
        }
    }

    fun pause() {
        if (planJob != null) {
            cancelPlan()
            _state.update { it.copy(status = TtsPlaybackStatus.Idle) }
            return
        }
        val snapshotState = _state.value
        val canPause = snapshotState.status == TtsPlaybackStatus.Playing ||
            snapshotState.status == TtsPlaybackStatus.Preparing ||
            snapshotState.status == TtsPlaybackStatus.Buffering
        if (!canPause) return
        // During prepare the saved position has not been consumed by speakLoop yet.
        if (pausedUnitIndex != snapshotState.unitIndex) {
            val unitIdx = snapshotState.unitIndex
            val unit = units.getOrNull(unitIdx)
            pausedUnitIndex = unitIdx
            if (unit != null) {
                val rangeCharOffset = if (activeUtteranceUnitIndex == unitIdx && activeUtteranceCharOffset > 0) {
                    activeUtteranceCharOffset
                } else if (snapshotState.charStart != null) {
                    unit.spokenOffset(snapshotState.charStart)
                } else {
                    0
                }
                val wallElapsedMs = if (activeUtteranceUnitIndex == unitIdx && activeUtteranceStartElapsedMs > 0L) {
                    (clock.elapsedRealtime() - activeUtteranceStartElapsedMs).coerceAtLeast(0L)
                } else {
                    0L
                }
                val elapsedBaseMs = activeUtteranceStartBaseOffsetMs +
                    scaleEffectiveMsToBaseMs(wallElapsedMs, activeUtteranceRate)
                val maxUnitBaseMs = unit.baseDurationMs.coerceAtLeast(0L)
                pausedElapsedBaseInUnitMs = elapsedBaseMs.coerceIn(0L, maxUnitBaseMs)

                val estimatedCharFromElapsed = if (
                    rangeCharOffset == 0 &&
                    maxUnitBaseMs > 0L &&
                    pausedElapsedBaseInUnitMs >= 600L &&
                    unit.text.length > 16
                ) {
                    val frac = (pausedElapsedBaseInUnitMs.toDouble() / maxUnitBaseMs.toDouble()).coerceIn(0.0, 0.92)
                    (frac * unit.text.length).roundToInt()
                } else {
                    rangeCharOffset
                }
                pausedCharOffsetInUnit = wordAlignedOffsetIn(unit.text, estimatedCharFromElapsed)
                pausedAudioPositionMs = activeAudioPositionMs
            } else {
                pausedCharOffsetInUnit = 0
                pausedElapsedBaseInUnitMs = 0L
            }
        }

        playbackGeneration++
        activeProvider.pause()
        speakJob?.cancel()
        prefetchJob?.cancel()
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        _state.update {
            if (
                it.status == TtsPlaybackStatus.Playing ||
                it.status == TtsPlaybackStatus.Preparing ||
                it.status == TtsPlaybackStatus.Buffering
            ) {
                it.copy(status = TtsPlaybackStatus.Paused)
            } else it
        }
    }

    fun resume() {
        val status = _state.value.status
        if (status == TtsPlaybackStatus.Paused || status == TtsPlaybackStatus.Idle) {
            play()
        }
    }

    fun onTaskRemoved() {
        if (stopOnTaskRemoval) stop()
    }

    fun stop() {
        val wasActive = _state.value.status != TtsPlaybackStatus.Idle ||
            speakJob?.isActive == true ||
            prefetchJob?.isActive == true ||
            sleepTimerJob?.isActive == true
        pause()
        cancelPlan()
        playbackGeneration++
        speakJob?.cancel()
        prefetchJob?.cancel()
        cancelSleepTimerJobsOnly()
        speakJob = null
        prefetchJob = null
        activeProvider.stop()
        _state.update {
            it.copy(
                status = TtsPlaybackStatus.Idle,
                charStart = null,
                charEnd = null,
                errorMessage = null,
                sleepTimerMode = TtsSleepTimerMode.OFF,
                sleepTimerMinutes = 0,
                sleepTimerRemainingSeconds = 0,
                sleepTimerFinishChapter = false
            )
        }
        if (wasActive) {
            _events.tryEmit(TtsControllerEvent.RequestStopService)
        }
    }

    fun skipParagraph(delta: Int) {
        if (delta == 0 || units.isEmpty()) return
        // A long paragraph can contain several synthesis units. Transport taps must
        // skip the whole paragraph, not just one chunk within the same paragraph.
        if (paragraphReaderIndices.isEmpty()) return
        val current = paragraphReaderIndices.binarySearch(_state.value.readerTextIndex)
        val targetPosition = if (current >= 0) {
            current + delta
        } else {
            val insertion = -current - 1
            insertion + delta - if (delta > 0) 1 else 0
        }
        val targetUnitIndex = paragraphUnitIndices.getOrNull(targetPosition) ?: return
        seekToUnit(targetUnitIndex)
        if (_state.value.status == TtsPlaybackStatus.Idle) {
            _state.update { it.copy(status = TtsPlaybackStatus.Paused) }
        }
    }

    fun skipChapter(delta: Int) {
        if (units.isEmpty() || chapterEntries.isEmpty()) {
            skipParagraph(delta)
            return
        }
        val currentReaderIndex = _state.value.readerTextIndex
        val currentChapterPos = chapterEntries.indexOfLast { (idx, _) -> idx <= currentReaderIndex }
        val targetChapterPos = when {
            currentChapterPos < 0 -> 0
            delta < 0 -> {
                val chapterUnitStart = planner.findUnitIndexAtOrAfter(
                    units,
                    chapterEntries[currentChapterPos].first
                )
                if (_state.value.unitIndex > chapterUnitStart + 1) {
                    currentChapterPos
                } else {
                    (currentChapterPos + delta).coerceIn(0, chapterEntries.lastIndex)
                }
            }
            else -> (currentChapterPos + delta).coerceIn(0, chapterEntries.lastIndex)
        }
        val targetUnitIndex = planner.findUnitIndexAtOrAfter(
            units,
            chapterEntries[targetChapterPos].first
        )
        seekToUnit(targetUnitIndex)
    }

    fun seekToUnit(unitIndex: Int) {
        if (units.isEmpty()) return
        val wasActive = _state.value.status.let {
            it == TtsPlaybackStatus.Playing ||
                it == TtsPlaybackStatus.Preparing ||
                it == TtsPlaybackStatus.Buffering
        }
        playbackGeneration++
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        speakJob?.cancel()
        prefetchJob?.cancel()
        clearPausedPosition()
        activeProvider.stop()
        applyUnitIndex(unitIndex.coerceIn(0, units.lastIndex), emitScroll = true)
        _events.tryEmit(TtsControllerEvent.NotifyPlayerSeeked)
        if (wasActive) {
            play()
        }
    }

    fun dismissError() {
        _state.update {
            it.copy(status = TtsPlaybackStatus.Idle, errorMessage = null)
        }
    }

    fun snapshot(): TtsPlaybackSnapshot? {
        val current = _state.value
        if (current.bookId < 0 || current.totalUnits == 0) return null
        val unit = units.getOrNull(current.unitIndex) ?: return null
        val paused = pausedUnitIndex == current.unitIndex
        val spokenOffset = if (paused) pausedCharOffsetInUnit else activeUtteranceCharOffset
        val elapsedBaseMs = if (paused) pausedElapsedBaseInUnitMs else {
            (scaleEffectiveMsToBaseMs(current.currentPositionMs) - unit.baseStartMs)
                .coerceIn(0L, unit.baseDurationMs)
        }
        return TtsPlaybackSnapshot(
            bookId = current.bookId,
            bookTitle = current.bookTitle,
            readerTextIndex = current.readerTextIndex,
            unitIndex = current.unitIndex,
            wasPlaying = current.status == TtsPlaybackStatus.Playing ||
                current.status == TtsPlaybackStatus.Preparing ||
                current.status == TtsPlaybackStatus.Buffering,
            textSource = current.textSource,
            charOffsetInParagraph = unit.rawRange(spokenOffset, spokenOffset).start,
            elapsedBaseInUnitMs = elapsedBaseMs,
            audioPositionMs = if (paused) pausedAudioPositionMs else activeAudioPositionMs,
            audioConfigKey = config.audioKey(),
            unitTextKey = ttsTextKey(unit.text)
        )
    }

    fun releasePlaybackResources() {
        pause()
        speakJob?.cancel()
        prefetchJob?.cancel()
        setSleepTimerMinutes(0)
        activeProvider.releasePlaybackResources()
    }

    private suspend fun speakLoop(generation: Long) {
        val playbackContext = currentCoroutineContext()
        while (true) {
            playbackContext.ensureActive()
            if (generation != playbackGeneration) return
            val unitIndex = _state.value.unitIndex
            val unit = units.getOrNull(unitIndex) ?: run {
                clearPausedPosition()
                _state.update { it.copy(status = TtsPlaybackStatus.Idle) }
                _events.tryEmit(TtsControllerEvent.RequestStopService)
                return
            }

            val isResumingSameUnit = pausedUnitIndex == unitIndex &&
                (pausedCharOffsetInUnit > 0 || pausedElapsedBaseInUnitMs > 0L ||
                    (pausedAudioPositionMs ?: 0L) > 0L)
            val canSeekAudio = pausedAudioPositionMs != null && activeProvider.isCached(
                TtsSynthesizeRequest(unit, config)
            )
            val resumeCharOffset = if (
                isResumingSameUnit &&
                !canSeekAudio &&
                pausedCharOffsetInUnit in 1 until unit.text.length
            ) {
                pausedCharOffsetInUnit
            } else {
                0
            }
            val resumeAudioStartPosMs = if (isResumingSameUnit && canSeekAudio) pausedAudioPositionMs ?: 0L else 0L
            val resumeBaseOffsetMs = if (isResumingSameUnit) pausedElapsedBaseInUnitMs else 0L
            pausedUnitIndex = -1
            pausedCharOffsetInUnit = 0
            pausedElapsedBaseInUnitMs = 0L
            pausedAudioPositionMs = null
            activeAudioPositionMs = resumeAudioStartPosMs.takeIf { it > 0L }

            if (isResumingSameUnit) {
                val fallbackCharOffset = _state.value.charStart?.let { cs ->
                    unit.spokenOffset(cs)
                } ?: 0
                activeUtteranceUnitIndex = unitIndex
                activeUtteranceCharOffset = maxOf(resumeCharOffset, fallbackCharOffset)
                activeUtteranceStartBaseOffsetMs = resumeBaseOffsetMs
                activeUtteranceStartElapsedMs = 0L
                activeUtteranceRate = config.rate
            } else {
                applyUnitIndex(unitIndex, emitScroll = true)
                activeUtteranceUnitIndex = unitIndex
                activeUtteranceCharOffset = 0
                activeUtteranceStartBaseOffsetMs = 0L
                activeUtteranceStartElapsedMs = 0L
                activeUtteranceRate = config.rate
            }

            val spokenUtterance = if (resumeCharOffset > 0) {
                unit.copy(
                    id = "${unit.id}#r$resumeCharOffset",
                    text = unit.text.substring(resumeCharOffset),
                    baseDurationMs = (unit.baseDurationMs - resumeBaseOffsetMs).coerceAtLeast(300L)
                )
            } else {
                unit
            }
            val request = TtsSynthesizeRequest(
                utterance = spokenUtterance,
                config = config,
                startPositionMs = resumeAudioStartPosMs
            )
            val cached = activeProvider.isCached(request)
            var bufferingJob: Job? = null
            when {
                cached -> {
                    _state.update {
                        it.copy(
                            status = TtsPlaybackStatus.Playing,
                            currentTextPreview = unit.text.take(120),
                            errorMessage = null
                        )
                    }
                }

                _state.value.status == TtsPlaybackStatus.Playing -> {
                    _state.update {
                        it.copy(
                            currentTextPreview = unit.text.take(120),
                            errorMessage = null
                        )
                    }
                    bufferingJob = CoroutineScope(playbackContext).launch {
                        delay(280L)
                        _state.update { current ->
                            if (current.status == TtsPlaybackStatus.Playing) {
                                current.copy(status = TtsPlaybackStatus.Buffering)
                            } else {
                                current
                            }
                        }
                    }
                }

                else -> {
                    _state.update {
                        it.copy(
                            status = TtsPlaybackStatus.Buffering,
                            currentTextPreview = unit.text.take(120),
                            errorMessage = null
                        )
                    }
                }
            }

            // The same playback job spans multiple units. Retire each listener separately.
            var acceptingCallbacks = true
            val unitEndBaseMs = unit.baseStartMs + unit.baseDurationMs.coerceAtLeast(0L)
            val listener = object : TtsSpeakListener {
                private val isCurrent get() = acceptingCallbacks && playbackContext.isActive && generation == playbackGeneration
                private var prefetchedForThisUnit = false
                private var hasAudioPosition = false
                private var maxReportedBasePosMs = (unit.baseStartMs + resumeBaseOffsetMs).coerceIn(unit.baseStartMs, unitEndBaseMs)

                override fun onTimingQuality(quality: TtsTimingQuality) {
                    if (isCurrent) _state.update { it.copy(timingQuality = quality) }
                }

                override fun onAudioPosition(positionMs: Long, durationMs: Long) {
                    if (!isCurrent || durationMs <= 0L) return
                    hasAudioPosition = true
                    // File positions are only reusable when the entire original unit was synthesized.
                    activeAudioPositionMs = positionMs.takeIf { resumeCharOffset == 0 }
                    val fraction = (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0)
                    val rawBaseOffset = if (resumeCharOffset == 0) {
                        (unit.baseDurationMs * fraction).roundToLong()
                    } else {
                        resumeBaseOffsetMs + ((unit.baseDurationMs - resumeBaseOffsetMs) * fraction).roundToLong()
                    }.coerceIn(0L, unit.baseDurationMs)
                    val basePos = (unit.baseStartMs + rawBaseOffset).coerceIn(maxReportedBasePosMs, unitEndBaseMs)
                    maxReportedBasePosMs = basePos
                    val monotonicOffset = (basePos - unit.baseStartMs).coerceIn(0L, unit.baseDurationMs)
                    activeUtteranceStartBaseOffsetMs = monotonicOffset
                    activeUtteranceStartElapsedMs = clock.elapsedRealtime()
                    _state.update { it.copy(
                        currentPositionMs = scaleBaseMsToEffectiveMs(basePos),
                        chapterRemainingMs = computeChapterRemainingMs(basePos, unit.readerTextIndex),
                        progress = timeProgressFor(basePos, unitIndex)
                    ) }
                }

                override fun onEnqueued(utteranceId: String) {
                    if (!isCurrent) return
                    if (utteranceId != spokenUtterance.id || prefetchedForThisUnit) return
                    prefetchedForThisUnit = true
                    schedulePrefetch(unitIndex)
                }

                override fun onStart(utteranceId: String) {
                    if (!isCurrent) return
                    if (utteranceId != spokenUtterance.id) return
                    bufferingJob?.cancel()
                    bufferingJob = null
                    activeUtteranceStartElapsedMs = clock.elapsedRealtime()
                    activeUtteranceRate = config.rate
                    _state.update { it.copy(status = TtsPlaybackStatus.Playing) }
                    if (!prefetchedForThisUnit) {
                        prefetchedForThisUnit = true
                        schedulePrefetch(unitIndex)
                    }
                }

                override fun onRangeStart(
                    utteranceId: String,
                    start: Int,
                    end: Int,
                    frame: Int
                ) {
                    if (!isCurrent) return
                    if (utteranceId != spokenUtterance.id) return
                    val fullUnitLen = unit.text.length.coerceAtLeast(1)
                    val spokenLen = spokenUtterance.text.length.coerceAtLeast(1)
                    val localStart = start.coerceIn(0, spokenLen)
                    val localEnd = end.coerceIn(localStart, spokenLen)
                    val fullStart = (resumeCharOffset + localStart).coerceIn(0, fullUnitLen)
                    val fullEnd = (resumeCharOffset + localEnd).coerceIn(fullStart, fullUnitLen)
                    activeUtteranceCharOffset = fullStart
                    val rawRange = unit.rawRange(fullStart, fullEnd)
                    if (hasAudioPosition) {
                        _state.update {
                            it.copy(
                                charStart = rawRange.start,
                                charEnd = rawRange.end
                            )
                        }
                        return
                    }
                    val fraction = (fullStart.toDouble() / fullUnitLen.toDouble()).coerceIn(0.0, 1.0)
                    val rawBasePosMs = unit.baseStartMs + (unit.baseDurationMs * fraction).roundToLong()
                    val basePosMs = rawBasePosMs.coerceIn(maxReportedBasePosMs, unitEndBaseMs)
                    maxReportedBasePosMs = basePosMs
                    activeUtteranceStartBaseOffsetMs = (basePosMs - unit.baseStartMs).coerceIn(0L, unit.baseDurationMs)
                    activeUtteranceStartElapsedMs = clock.elapsedRealtime()
                    _state.update {
                        it.copy(
                            charStart = rawRange.start,
                            charEnd = rawRange.end,
                            currentPositionMs = scaleBaseMsToEffectiveMs(basePosMs),
                            totalDurationMs = scaleBaseMsToEffectiveMs(totalBaseDurationMs),
                            chapterStartPositionMs = computeChapterStartPositionMs(unit.readerTextIndex),
                            chapterDurationMs = computeChapterDurationMs(unit.readerTextIndex),
                            chapterRemainingMs = computeChapterRemainingMs(
                                basePosMs = basePosMs,
                                readerTextIndex = unit.readerTextIndex
                            ),
                            progress = timeProgressFor(basePosMs, unitIndex)
                        )
                    }
                }

                override fun onDone(utteranceId: String) = Unit

                override fun onError(utteranceId: String, message: String) {
                    if (!isCurrent) return
                    if (utteranceId != spokenUtterance.id) return
                    _state.update {
                        it.copy(
                            status = TtsPlaybackStatus.Error,
                            errorMessage = message
                        )
                    }
                }
            }

            try {
                activeProvider.speak(
                    request,
                    listener
                )
            } finally {
                acceptingCallbacks = false
                bufferingJob?.cancel()
            }

            playbackContext.ensureActive()
            if (_state.value.status == TtsPlaybackStatus.Error) return
            activeUtteranceUnitIndex = -1
            activeUtteranceCharOffset = 0
            activeUtteranceStartElapsedMs = 0L
            activeUtteranceStartBaseOffsetMs = 0L
            activeAudioPositionMs = null

            val next = unitIndex + 1
            if (stopAfterCurrentUtteranceForSleepTimer) {
                stopAfterCurrentUtteranceForSleepTimer = false
                activeProvider.stop()
                activeProvider.setVolume(1f)
                if (next <= units.lastIndex) {
                    applyUnitIndex(next, emitScroll = true)
                }
                _state.update {
                    it.copy(
                        status = TtsPlaybackStatus.Paused,
                        charStart = null,
                        charEnd = null
                    )
                }
                startSleepTimerGraceWindow()
                return
            }

            if (next > units.lastIndex) {
                prefetchJob?.cancel()
                clearSleepTimer()
                activeProvider.stop()
                val finalEffectiveTotal = scaleBaseMsToEffectiveMs(totalBaseDurationMs)
                _state.update {
                    it.copy(
                        status = TtsPlaybackStatus.Idle,
                        charStart = null,
                        charEnd = null,
                        progress = 1f,
                        currentPositionMs = finalEffectiveTotal,
                        totalDurationMs = finalEffectiveTotal,
                        chapterStartPositionMs = computeChapterStartPositionMs(unit.readerTextIndex),
                        chapterDurationMs = computeChapterDurationMs(unit.readerTextIndex),
                        chapterRemainingMs = 0L
                    )
                }
                _events.tryEmit(TtsControllerEvent.RequestStopService)
                return
            }
            val nextUnit = units[next]
            if (_state.value.sleepTimerMode == TtsSleepTimerMode.END_OF_CHAPTER) {
                val targetChapter = sleepTimerTargetChapterIndex
                val crossedChapter = if (targetChapter != null) {
                    resolveChapterIndex(nextUnit.readerTextIndex) > targetChapter
                } else {
                    chapterEntries.any { (chapterIdx, _) ->
                        chapterIdx > unit.readerTextIndex && chapterIdx <= nextUnit.readerTextIndex
                    }
                }
                if (crossedChapter) {
                    sleepTimerTargetChapterIndex = null
                    activeProvider.stop()
                    activeProvider.setVolume(1f)
                    applyUnitIndex(next, emitScroll = true)
                    _state.update {
                        it.copy(
                            status = TtsPlaybackStatus.Paused,
                            charStart = null,
                            charEnd = null,
                            sleepTimerMode = TtsSleepTimerMode.OFF,
                            sleepTimerMinutes = 0,
                            sleepTimerRemainingSeconds = 0
                        )
                    }
                    startSleepTimerGraceWindow()
                    return
                }
            }
            applyUnitIndex(next, emitScroll = false)
        }
    }

    private fun schedulePrefetch(currentUnitIndex: Int) {
        prefetchJob?.cancel()
        val provider = activeProvider
        val currentConfig = config
        val currentUnit = units.getOrNull(currentUnitIndex) ?: return
        val lookaheadCount = 3
        val candidates = buildList {
            for (offset in 1..lookaheadCount) {
                val candidate = units.getOrNull(currentUnitIndex + offset) ?: break
                if (_state.value.sleepTimerMode == TtsSleepTimerMode.END_OF_CHAPTER) {
                    val prevUnit = units.getOrNull(currentUnitIndex + offset - 1) ?: currentUnit
                    val crossedChapter = chapterEntries.any { (chapterIdx, _) ->
                        chapterIdx > prevUnit.readerTextIndex && chapterIdx <= candidate.readerTextIndex
                    }
                    if (crossedChapter) break
                }
                add(candidate)
            }
        }
        if (candidates.isEmpty()) return
        prefetchJob = controllerScope.launch {
            for (candidate in candidates) {
                try {
                    provider.prefetch(
                        TtsSynthesizeRequest(utterance = candidate, config = currentConfig)
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Prefetch is opportunistic; foreground synthesis reports failures.
                }
            }
        }
    }

    private fun applyUnitIndex(unitIndex: Int, emitScroll: Boolean) {
        val unit = units.getOrNull(unitIndex) ?: return
        val basePosMs = unit.baseStartMs
        _state.update {
            it.copy(
                chapterTitle = resolveChapterTitle(unit.readerTextIndex),
                chapterIndex = resolveChapterIndex(unit.readerTextIndex),
                chapterCount = chapterEntries.size,
                unitIndex = unitIndex,
                totalUnits = units.size,
                readerTextIndex = unit.readerTextIndex,
                progress = timeProgressFor(basePosMs, unitIndex),
                currentPositionMs = scaleBaseMsToEffectiveMs(basePosMs),
                totalDurationMs = scaleBaseMsToEffectiveMs(totalBaseDurationMs),
                chapterStartPositionMs = computeChapterStartPositionMs(unit.readerTextIndex),
                chapterDurationMs = computeChapterDurationMs(unit.readerTextIndex),
                chapterRemainingMs = computeChapterRemainingMs(
                    basePosMs = basePosMs,
                    readerTextIndex = unit.readerTextIndex
                ),
                currentTextPreview = unit.text.take(120),
                charStart = unit.charOffsetInParagraph,
                charEnd = null,
                timingQuality = TtsTimingQuality.UNAVAILABLE
            )
        }
        if (emitScroll) {
            val bookId = _state.value.bookId
            _events.tryEmit(TtsControllerEvent.ScrollToReaderText(bookId, unit.readerTextIndex))
        }
    }

    private fun resolveChapterTitle(readerTextIndex: Int): String {
        return chapterEntries.lastOrNull { (index, _) -> index <= readerTextIndex }?.second.orEmpty()
    }

    private fun resolveChapterIndex(readerTextIndex: Int): Int {
        if (chapterEntries.isEmpty()) return 0
        return chapterEntries.indexOfLast { (index, _) -> index <= readerTextIndex }.coerceAtLeast(0)
    }

    private fun computeChapterBoundsBaseMs(readerTextIndex: Int): Pair<Long, Long> {
        if (units.isEmpty() || totalBaseDurationMs <= 0L) return 0L to 0L
        // Word callbacks arrive frequently: never scan the whole book for each one.
        var low = 0
        var high = chapterEntries.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (chapterEntries[mid].first <= readerTextIndex) low = mid + 1
            else high = mid
        }
        val start = chapterStartBaseMs.getOrNull(low - 1) ?: 0L
        val end = chapterStartBaseMs.getOrNull(low) ?: totalBaseDurationMs
        return start to end.coerceAtLeast(start)
    }

    private fun computeChapterStartPositionMs(
        readerTextIndex: Int,
        rate: Float = config.rate
    ): Long {
        val (chapterStartBaseMs, _) = computeChapterBoundsBaseMs(readerTextIndex)
        return scaleBaseMsToEffectiveMs(chapterStartBaseMs, rate)
    }

    private fun computeChapterDurationMs(
        readerTextIndex: Int,
        rate: Float = config.rate
    ): Long {
        val (chapterStartBaseMs, chapterEndBaseMs) = computeChapterBoundsBaseMs(readerTextIndex)
        return scaleBaseMsToEffectiveMs((chapterEndBaseMs - chapterStartBaseMs).coerceAtLeast(0L), rate)
    }

    private fun computeChapterRemainingMs(
        basePosMs: Long,
        readerTextIndex: Int,
        rate: Float = config.rate
    ): Long {
        if (units.isEmpty() || totalBaseDurationMs <= 0L) return 0L
        val (_, chapterEndBaseMs) = computeChapterBoundsBaseMs(readerTextIndex)
        val remainingBaseMs = (chapterEndBaseMs - basePosMs).coerceAtLeast(0L)
        return scaleBaseMsToEffectiveMs(remainingBaseMs, rate)
    }

    private fun currentBasePositionMs(unit: TtsUtterance?, charStartInParagraph: Int?): Long {
        unit ?: return 0L
        val localChar = when {
            units.getOrNull(pausedUnitIndex) === unit -> pausedCharOffsetInUnit
            units.getOrNull(activeUtteranceUnitIndex) === unit -> activeUtteranceCharOffset
            else -> charStartInParagraph?.let { unit.spokenOffset(it) } ?: 0
        }
        val fraction = localChar.toDouble() / unit.text.length.coerceAtLeast(1)
        return unit.baseStartMs + (unit.baseDurationMs * fraction).toLong()
    }

    private fun scaleBaseMsToEffectiveMs(baseMs: Long, rate: Float = config.rate): Long {
        if (baseMs <= 0L) return 0L
        val effectiveSpeed = rate.coerceIn(0.5f, 2.5f)
        return (baseMs.toDouble() / effectiveSpeed.toDouble()).roundToLong().coerceAtLeast(0L)
    }

    private fun scaleEffectiveMsToBaseMs(effectiveMs: Long, rate: Float = config.rate): Long {
        if (effectiveMs <= 0L) return 0L
        val effectiveSpeed = rate.coerceIn(0.5f, 2.5f)
        return (effectiveMs.toDouble() * effectiveSpeed.toDouble()).roundToLong().coerceAtLeast(0L)
    }

    private fun timeProgressFor(basePosMs: Long, unitIndex: Int): Float {
        if (totalBaseDurationMs <= 0L) return progressFor(unitIndex)
        return (basePosMs.toFloat() / totalBaseDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    private fun progressFor(unitIndex: Int): Float {
        if (units.isEmpty()) return 0f
        if (units.size == 1) return if (unitIndex > 0) 1f else 0f
        return (unitIndex.toFloat() / units.lastIndex.toFloat()).coerceIn(0f, 1f)
    }

    private companion object {
        const val MAX_SLEEP_TIMER_MINUTES = 120
        const val SLEEP_SHAKE_EXTEND_MINUTES = 10
        const val SLEEP_SHAKE_GRACE_WINDOW_MS = 60_000L
    }
}
