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
import kotlin.math.abs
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
    private val planFactory: TtsBookPlanFactory = DefaultTtsBookPlanFactory(planner)
) {
    private var loadGeneration = 0L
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
    private var paceFactor: Float = 1f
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
                applyPreferences(it.engineConfig())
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
            speakJob?.cancel()
            prefetchJob?.cancel()
            sleepTimerJob?.cancel()
            speakJob = null
            prefetchJob = null
            sleepTimerJob = null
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
            paceFactor = 1f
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
        val engineConfig = settings.engineConfig()
        val current = _state.value
        val sameBook = current.bookId == bookId
        speakJob?.cancel()
        prefetchJob?.cancel()
        speakJob = null
        prefetchJob = null
        activeProvider.stop()
        if (_state.value.bookId != bookId) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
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
            sleepTimerMode = if (sameBook) current.sleepTimerMode else TtsSleepTimerMode.OFF,
            sleepTimerMinutes = if (sameBook) current.sleepTimerMinutes else 0,
            sleepTimerRemainingSeconds = if (sameBook) current.sleepTimerRemainingSeconds else 0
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
        if (!sameBook) {
            paceFactor = 1f
        }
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
                currentTextPreview = unit?.text.orEmpty().take(120),
                sleepTimerMode = it.sleepTimerMode,
                sleepTimerMinutes = it.sleepTimerMinutes,
                sleepTimerRemainingSeconds = it.sleepTimerRemainingSeconds
            )
        }
        true
    }

    private fun updateConfig(engineConfig: TtsEngineConfig) {
        if (engineConfig.providerId != config.providerId) activeProvider.releasePlaybackResources()
        if (engineConfig.copy(rate = config.rate) != config) paceFactor = 1f
        if (engineConfig != config) pausedAudioPositionMs = null
        config = engineConfig
        activeProvider = registry.get(engineConfig.providerId)
        activeProvider.applyConfig(engineConfig)
        _state.update { current ->
            val unit = units.getOrNull(current.unitIndex)
            val basePosMs = currentBasePositionMs(unit, current.charStart)
            current.copy(
                rate = engineConfig.rate,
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
        controllerScope.launch { preferences.update { copy(rate = rate) } }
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
        val basePosMs = scaleEffectiveMsToBaseMs(clampedEffective)
        val targetUnitIndex = planner.findUnitIndexAtPositionMs(units, basePosMs)
        seekToUnit(targetUnitIndex)
    }

    fun seekByDeltaMs(deltaMs: Long) {
        seekToPositionMs(_state.value.currentPositionMs + deltaMs)
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 60)
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        if (clamped == 0) {
            _state.update {
                it.copy(
                    sleepTimerMode = TtsSleepTimerMode.OFF,
                    sleepTimerMinutes = 0,
                    sleepTimerRemainingSeconds = 0
                )
            }
            return
        }

        val totalSeconds = clamped * 60
        _state.update {
            it.copy(
                sleepTimerMode = TtsSleepTimerMode.MINUTES,
                sleepTimerMinutes = clamped,
                sleepTimerRemainingSeconds = totalSeconds
            )
        }
        sleepTimerJob = controllerScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                val currentStatus = _state.value.status
                val isActive = currentStatus == TtsPlaybackStatus.Playing ||
                    currentStatus == TtsPlaybackStatus.Preparing ||
                    currentStatus == TtsPlaybackStatus.Buffering
                if (isActive) {
                    remaining -= 1
                    _state.update { it.copy(sleepTimerRemainingSeconds = remaining) }
                    if (remaining in 1..10) {
                        activeProvider.setVolume((remaining / 10f).coerceIn(0.08f, 1f))
                    }
                }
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
            }
        }
    }

    fun toggleSleepTimerEndOfChapter() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        val nextMode = if (_state.value.sleepTimerMode == TtsSleepTimerMode.END_OF_CHAPTER) {
            TtsSleepTimerMode.OFF
        } else {
            TtsSleepTimerMode.END_OF_CHAPTER
        }
        _state.update {
            it.copy(
                sleepTimerMode = nextMode,
                sleepTimerMinutes = 0,
                sleepTimerRemainingSeconds = 0
            )
        }
    }

    fun play() {
        if (planJob != null) return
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
                speakLoop()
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
        speakJob?.cancel()
        prefetchJob?.cancel()
        sleepTimerJob?.cancel()
        speakJob = null
        prefetchJob = null
        sleepTimerJob = null
        stopAfterCurrentUtteranceForSleepTimer = false
        activeProvider.setVolume(1f)
        activeProvider.stop()
        _state.update {
            it.copy(
                status = TtsPlaybackStatus.Idle,
                charStart = null,
                charEnd = null,
                errorMessage = null,
                sleepTimerMode = TtsSleepTimerMode.OFF,
                sleepTimerMinutes = 0,
                sleepTimerRemainingSeconds = 0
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

    private suspend fun speakLoop() {
        val playbackContext = currentCoroutineContext()
        while (true) {
            playbackContext.ensureActive()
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
                    text = unit.text.substring(resumeCharOffset)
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
            val listener = object : TtsSpeakListener {
                private val isCurrent get() = acceptingCallbacks && playbackContext.isActive
                private var prefetchedForThisUnit = false
                private var spokenStartedAtMs = 0L
                private var utteranceStartRate = config.rate

                override fun onTimingQuality(quality: TtsTimingQuality) {
                    if (isCurrent) _state.update { it.copy(timingQuality = quality) }
                }

                override fun onAudioPosition(positionMs: Long, durationMs: Long) {
                    if (!isCurrent || durationMs <= 0L) return
                    // File positions are only reusable when the entire original unit was synthesized.
                    activeAudioPositionMs = positionMs.takeIf { resumeCharOffset == 0 }
                    val fraction = positionMs.toDouble() / durationMs
                    val baseOffset = if (resumeCharOffset == 0) {
                        (unit.baseDurationMs * fraction).roundToLong()
                    } else {
                        resumeBaseOffsetMs + ((unit.baseDurationMs - resumeBaseOffsetMs) * fraction).roundToLong()
                    }.coerceIn(0L, unit.baseDurationMs)
                    activeUtteranceStartBaseOffsetMs = baseOffset
                    activeUtteranceStartElapsedMs = clock.elapsedRealtime()
                    val basePos = unit.baseStartMs + baseOffset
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
                    spokenStartedAtMs = clock.elapsedRealtime()
                    utteranceStartRate = config.rate
                    activeUtteranceStartElapsedMs = spokenStartedAtMs
                    activeUtteranceRate = utteranceStartRate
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
                    val fraction = (fullStart.toDouble() / fullUnitLen.toDouble()).coerceIn(0.0, 1.0)
                    val basePosMs = unit.baseStartMs + if (activeAudioPositionMs != null) {
                        activeUtteranceStartBaseOffsetMs
                    } else (unit.baseDurationMs * fraction).roundToLong()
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

                fun calibratePace(chunk: TtsAudioChunk) {
                    if (resumeCharOffset > 0 || resumeAudioStartPosMs > 0L) return
                    if (unit.text.length < 40) return
                    if (abs(config.rate - utteranceStartRate) >= 0.01f) return
                    val measuredMs = when (chunk) {
                        is TtsAudioChunk.File -> chunk.durationMs ?: 0L
                        is TtsAudioChunk.Streaming -> {
                            if (spokenStartedAtMs > 0L) {
                                clock.elapsedRealtime() - spokenStartedAtMs
                            } else {
                                0L
                            }
                        }
                    }
                    if (measuredMs < 350L) return
                    val expectedAtRateMs =
                        (unit.baseDurationMs.toFloat() / utteranceStartRate.coerceIn(0.5f, 2.5f))
                            .coerceAtLeast(250f)
                    val observedRatio = (measuredMs.toFloat() / expectedAtRateMs).coerceIn(0.55f, 1.8f)
                    paceFactor = (0.85f * paceFactor + 0.15f * observedRatio).coerceIn(0.65f, 1.55f)
                }
            }

            val spokenChunk = try {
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
            listener.calibratePace(spokenChunk)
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
                return
            }

            if (next > units.lastIndex) {
                prefetchJob?.cancel()
                setSleepTimerMinutes(0)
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
                val crossedChapter = chapterEntries.any { (chapterIdx, _) ->
                    chapterIdx > unit.readerTextIndex && chapterIdx <= nextUnit.readerTextIndex
                }
                if (crossedChapter) {
                    applyUnitIndex(next, emitScroll = true)
                    stop()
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
        val effectiveSpeed = (rate.coerceIn(0.5f, 2.5f) / paceFactor.coerceIn(0.65f, 1.55f))
            .coerceAtLeast(0.25f)
        return (baseMs.toDouble() / effectiveSpeed.toDouble()).roundToLong().coerceAtLeast(0L)
    }

    private fun scaleEffectiveMsToBaseMs(effectiveMs: Long, rate: Float = config.rate): Long {
        if (effectiveMs <= 0L) return 0L
        val effectiveSpeed = (rate.coerceIn(0.5f, 2.5f) / paceFactor.coerceIn(0.65f, 1.55f))
            .coerceAtLeast(0.25f)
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
}
