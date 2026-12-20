package com.byteflipper.everbook.domain.tts

import com.byteflipper.everbook.domain.reader.ReaderText
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TtsControllerTest {
    private val dispatcher = StandardTestDispatcher()
    private val provider = FakeProvider()
    private val preferences = object : TtsPreferencesRepository {
        override val changes = MutableStateFlow(TtsPreferences())
        override suspend fun get() = changes.value
        override suspend fun update(change: TtsPreferences.() -> TtsPreferences) {
            changes.value = changes.value.change()
        }
    }
    private lateinit var controller: TtsController
    private val text = listOf(
        ReaderText.Chapter(title = "First chapter", nested = false),
        ReaderText.Chapter(title = "Second chapter", nested = false)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        controller = TtsController(
            object : TtsProviderRegistry {
                override fun get(id: TtsProviderId): TtsProvider = provider
            },
            TtsUtterancePlanner(),
            TtsClock { 1_000L },
            preferences
        )
    }

    @After
    fun tearDown() {
        controller.stop()
        Dispatchers.resetMain()
    }

    private suspend fun load(bookId: Int = 1) {
        controller.loadBook(
            bookId = bookId,
            bookTitle = "Book $bookId",
            text = text,
            startReaderTextIndex = 0
        )
    }

    @Test
    fun removingTaskContinuesPlaybackByDefault() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        controller.onTaskRemoved()
        runCurrent()
        assertEquals(TtsPlaybackStatus.Playing, controller.state.value.status)
        assertEquals(false, provider.cancelled)
    }

    @Test
    fun removingTaskHonorsLivePreferenceAndKeepsPosition() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        provider.listeners.single().onRangeStart(provider.requests.single().utterance.id, 6, 13, 0)
        preferences.update { copy(stopOnTaskRemoval = true) }
        runCurrent()
        assertEquals(1, provider.requests.size)
        assertEquals(TtsPlaybackStatus.Playing, controller.state.value.status)
        controller.onTaskRemoved()
        runCurrent()
        assertTrue(provider.cancelled)
        assertEquals(TtsPlaybackStatus.Idle, controller.state.value.status)
        assertEquals(6, controller.snapshot()!!.charOffsetInParagraph)
    }

    @Test
    fun seekingWhilePausedDoesNotResumePlayback() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        controller.pause()
        controller.seekToUnit(1)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(1, controller.state.value.unitIndex)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun loadingAnotherBookCancelsOldSpeechAndIgnoresItsCallbacks() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        val oldListener = provider.listeners.single()
        val oldId = provider.requests.single().utterance.id
        load(bookId = 2)
        runCurrent()
        oldListener.onStart(oldId)
        oldListener.onRangeStart(oldId, 1, 2, 0)
        oldListener.onError(oldId, "Late failure")
        assertEquals(2, controller.state.value.bookId)
        assertEquals(TtsPlaybackStatus.Idle, controller.state.value.status)
        assertEquals(null, controller.state.value.errorMessage)
        assertTrue(provider.cancelled)
    }

    @Test
    fun newBookClearsOldSleepTimer() = runTest(dispatcher) {
        load()
        controller.setSleepTimerMinutes(1)
        load(bookId = 2)
        controller.play()
        runCurrent()
        advanceTimeBy(61_000L)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Playing, controller.state.value.status)
        assertEquals(TtsSleepTimerMode.OFF, controller.state.value.sleepTimerMode)
    }

    @Test
    fun preparationFailureBecomesPlayerError() = runTest(dispatcher) {
        load()
        provider.failPreparation = true
        controller.play()
        runCurrent()
        assertEquals(TtsPlaybackStatus.Error, controller.state.value.status)
        assertEquals("Engine unavailable", controller.state.value.errorMessage)
    }

    @Test
    fun unchangedVoiceDoesNotRestartSpeech() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        preferences.update { copy(voiceId = "") }
        runCurrent()
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun repeatedPauseDoesNotStopAnIndependentPreview() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        controller.pause()
        val stops = provider.stopCount
        controller.pause()
        assertEquals(stops, provider.stopCount)
    }

    @Test
    fun paragraphSkipSkipsEveryChunkAndKeepsPause() = runTest(dispatcher) {
        controller.loadBook(
            bookId = 1,
            bookTitle = "Book",
            text = listOf(
                ReaderText.Text(AnnotatedString("Long paragraph. ".repeat(80))),
                ReaderText.Text(AnnotatedString("Next paragraph."))
            ),
            startReaderTextIndex = 0
        )
        controller.play()
        runCurrent()
        controller.pause()
        controller.skipParagraph(1)
        runCurrent()
        assertEquals(1, controller.state.value.readerTextIndex)
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun chapterBoundsAreContinuousAndRebuiltForNewBook() = runTest(dispatcher) {
        load()
        val first = controller.state.value
        controller.seekToUnit(1)
        val second = controller.state.value
        assertEquals(first.chapterDurationMs, second.chapterStartPositionMs)
        assertEquals(second.totalDurationMs, second.chapterStartPositionMs + second.chapterDurationMs)
        load(bookId = 2)
        assertEquals(0L, controller.state.value.chapterStartPositionMs)
    }

    @Test
    fun changingSpeedWhilePausedKeepsPause() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        controller.pause()
        controller.updateRate(1.5f)
        runCurrent()
        assertEquals(1.5f, controller.state.value.rate, 0f)
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(1, provider.requests.size)
    }

    private val resumeText = listOf(
        ReaderText.Text(AnnotatedString("Это т.е. первый пример и второе слово."))
    )

    private suspend fun loadResumeText(snapshot: TtsPlaybackSnapshot? = null) {
        controller.loadBook(1, "Book", text = resumeText, startReaderTextIndex = 0,
            textSource = TtsTextSource(42L), resumeSnapshot = snapshot)
    }

    private fun restartController() {
        usePlans(DefaultTtsBookPlanFactory(TtsUtterancePlanner()))
    }

    @Test fun restartResumesAtSameWordThroughNormalization() = runTest(dispatcher) {
        loadResumeText()
        controller.play()
        runCurrent()
        val spoken = provider.requests.last().utterance
        val index = spoken.text.indexOf("второе")
        provider.listeners.last().onRangeStart(spoken.id, index, index + 6, 0)
        controller.pause()
        val saved = controller.snapshot()!!
        assertEquals(resumeText.single().let { (it as ReaderText.Text).line.text.indexOf("второе") },
            saved.charOffsetInParagraph)
        restartController()
        loadResumeText(saved)
        controller.play()
        runCurrent()
        assertTrue(provider.requests.last().utterance.text.startsWith("второе"))
        assertEquals(42L, controller.snapshot()!!.textSource.translationId)
    }

    @Test fun cachedAudioRestoresActualFileTimeNotEstimatedBookTime() = runTest(dispatcher) {
        provider.cached = true
        loadResumeText()
        controller.play()
        runCurrent()
        provider.listeners.last().onAudioPosition(4_321L, 10_000L)
        controller.pause()
        val saved = controller.snapshot()!!
        assertEquals(4_321L, saved.audioPositionMs)
        restartController()
        loadResumeText(saved)
        controller.play()
        runCurrent()
        assertEquals(4_321L, provider.requests.last().startPositionMs)
        assertEquals(TtsUtterancePlanner().buildUnits(resumeText).single().text,
            provider.requests.last().utterance.text)
    }

    @Test fun evictedAudioFallsBackToWordRatherThanSeekingNewSynthesis() = runTest(dispatcher) {
        provider.cached = true
        loadResumeText()
        controller.play()
        runCurrent()
        val spoken = provider.requests.last().utterance
        val index = spoken.text.indexOf("второе")
        provider.listeners.last().onAudioPosition(4_321L, 10_000L)
        provider.listeners.last().onRangeStart(spoken.id, index, index + 6, 0)
        controller.pause()
        val saved = controller.snapshot()!!
        restartController()
        provider.cached = false
        loadResumeText(saved)
        controller.play()
        runCurrent()
        assertEquals(0L, provider.requests.last().startPositionMs)
        assertTrue(provider.requests.last().utterance.text.startsWith("второе"))
    }

    @Test fun changedVoiceInvalidatesSavedAudioPositionButKeepsWord() = runTest(dispatcher) {
        provider.cached = true
        loadResumeText()
        controller.play()
        runCurrent()
        val spoken = provider.requests.last().utterance
        val index = spoken.text.indexOf("второе")
        provider.listeners.last().onAudioPosition(4_321L, 10_000L)
        provider.listeners.last().onRangeStart(spoken.id, index, index + 6, 0)
        controller.pause()
        val saved = controller.snapshot()!!
        restartController()
        preferences.update { copy(voiceId = "another-voice") }
        runCurrent()
        loadResumeText(saved)
        controller.play()
        runCurrent()
        assertEquals(0L, provider.requests.last().startPositionMs)
        assertTrue(provider.requests.last().utterance.text.startsWith("второе"))
    }

    @Test fun changedChunkLimitStillResolvesAbsoluteParagraphOffset() = runTest(dispatcher) {
        val longText = listOf(ReaderText.Text(AnnotatedString("word ".repeat(180))))
        controller.loadBook(1, "Book", text = longText, startReaderTextIndex = 0)
        controller.seekToUnit(2)
        controller.play()
        runCurrent()
        val spoken = provider.requests.last().utterance
        provider.listeners.last().onRangeStart(spoken.id, 10, 14, 0)
        controller.pause()
        val saved = controller.snapshot()!!
        restartController()
        provider.maxChars = 120
        controller.loadBook(1, "Book", text = longText, startReaderTextIndex = 0, resumeSnapshot = saved)
        assertEquals(saved.charOffsetInParagraph, controller.snapshot()!!.charOffsetInParagraph)
    }

    @Test fun lateAudioAndQualityCallbacksCannotModifyNewBook() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        val old = provider.listeners.last()
        load(2)
        val before = controller.state.value
        old.onAudioPosition(999L, 1000L)
        old.onTimingQuality(TtsTimingQuality.PROVIDER)
        assertEquals(before, controller.state.value)
    }

    @Test
    fun completedUnitCannotUpdateNextUnitInSamePlaybackJob() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        val old = provider.listeners.single()
        val id = provider.requests.single().utterance.id
        provider.completions.single().complete(TtsAudioChunk.Streaming(id))
        runCurrent()
        val before = controller.state.value
        assertEquals(1, before.unitIndex)
        old.onAudioPosition(900L, 1000L)
        old.onTimingQuality(TtsTimingQuality.PROVIDER)
        old.onError(id, "Late error")
        assertEquals(before, controller.state.value)
        assertEquals(null, controller.snapshot()!!.audioPositionMs)
    }

    @Test
    fun latePreparationFailureCannotOverwriteAnotherBook() = runTest(dispatcher) {
        load()
        val gate = CompletableDeferred<TtsPrepareResult>()
        provider.preparationGate = gate
        controller.play()
        runCurrent()
        load(2)
        val before = controller.state.value
        gate.completeExceptionally(IllegalStateException("Late failure"))
        runCurrent()
        assertEquals(before, controller.state.value)
    }

    @Test
    fun pausingDuringResumePreparationKeepsSavedFilePosition() = runTest(dispatcher) {
        provider.cached = true
        loadResumeText()
        controller.play()
        runCurrent()
        provider.listeners.single().onAudioPosition(4321L, 10000L)
        controller.pause()
        val saved = controller.snapshot()!!
        restartController()
        loadResumeText(saved)
        val gate = CompletableDeferred<TtsPrepareResult>()
        provider.preparationGate = gate
        controller.play()
        runCurrent()
        controller.pause()
        gate.complete(TtsPrepareResult.Ready)
        runCurrent()
        assertEquals(4321L, controller.snapshot()!!.audioPositionMs)
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
    }

    @Test
    fun timerClearedDuringReloadIsNotRestoredFromStaleState() = runTest(dispatcher) {
        val plans = ControlledPlans()
        usePlans(plans)
        val first = launch { load() }
        runCurrent()
        plans.gates.first().complete(plan("First"))
        first.join()
        controller.setSleepTimerMinutes(1)
        val reload = launch { load() }
        runCurrent()
        controller.setSleepTimerMinutes(0)
        plans.gates.last().complete(plan("Reloaded"))
        reload.join()
        assertEquals(TtsSleepTimerMode.OFF, controller.state.value.sleepTimerMode)
        assertEquals(0, controller.state.value.sleepTimerRemainingSeconds)
    }

    @Test
    fun restoreBecomesObsoleteEvenWhenANewerLoadIsStopped() = runTest(dispatcher) {
        val plans = ControlledPlans()
        usePlans(plans)
        val restore = checkNotNull(controller.restorationGeneration())
        val pending = launch { load(2) }
        runCurrent()
        assertEquals(null, controller.restorationGeneration())
        controller.stop()
        plans.gates.single().complete(plan("Cancelled"))
        pending.join()
        assertTrue(checkNotNull(controller.restorationGeneration()) != restore)
    }

    private class ControlledPlans : TtsBookPlanFactory {
        val gates = mutableListOf<CompletableDeferred<TtsBookPlan>>()
        override suspend fun build(text: List<ReaderText>, skipTitles: Boolean, maxChars: Int): TtsBookPlan {
            val gate = CompletableDeferred<TtsBookPlan>()
            gates += gate
            // Simulates a platform call that ignores cancellation and returns late.
            return withContext(NonCancellable) { gate.await() }
        }
    }

    private fun usePlans(factory: TtsBookPlanFactory) {
        controller.stop()
        controller = TtsController(
            object : TtsProviderRegistry {
                override fun get(id: TtsProviderId): TtsProvider = provider
            },
            TtsUtterancePlanner(), TtsClock { 1_000L }, preferences, factory
        )
    }

    private fun plan(label: String) = TtsBookPlan(
        listOf(TtsUtterance("unit", 0, TtsUtteranceKind.TEXT, label)),
        emptyList(), LongArray(0), intArrayOf(0), intArrayOf(0), 1_000L
    )

    @Test
    fun supersededPlanCannotPublishEvenIfWorkerIgnoresCancellation() = runTest(dispatcher) {
        val plans = ControlledPlans()
        usePlans(plans)
        val old = async { load(1) }
        runCurrent()
        val latest = async { load(2) }
        runCurrent()
        plans.gates[1].complete(plan("New"))
        runCurrent()
        latest.await()
        plans.gates[0].complete(plan("Old"))
        runCurrent()
        assertTrue(old.isCancelled)
        assertEquals(2, controller.state.value.bookId)
        assertEquals("New", controller.state.value.currentTextPreview)
    }

    @Test
    fun stopDuringPlanningPreventsLatePublication() = runTest(dispatcher) {
        val plans = ControlledPlans()
        usePlans(plans)
        val pending = launch { load() }
        runCurrent()
        controller.stop()
        plans.gates.single().complete(plan("Late"))
        runCurrent()
        assertTrue(pending.isCancelled)
        assertEquals(TtsPlaybackStatus.Idle, controller.state.value.status)
        assertEquals(0, controller.state.value.totalUnits)
    }

    @Test
    fun callerCancellationDiscardsPlan() = runTest(dispatcher) {
        val plans = ControlledPlans()
        usePlans(plans)
        val pending = launch { load() }
        runCurrent()
        pending.cancel()
        runCurrent()
        plans.gates.single().complete(plan("Late"))
        runCurrent()
        assertEquals(TtsPlaybackStatus.Idle, controller.state.value.status)
        assertEquals(0, controller.state.value.totalUnits)
    }

    @Test
    fun settingsChangedDuringPlanningAreNotOverwrittenByOldSnapshot() = runTest(dispatcher) {
        val plans = ControlledPlans()
        usePlans(plans)
        val pending = launch { load() }
        runCurrent()
        preferences.update { copy(rate = 1.5f) }
        runCurrent()
        plans.gates.single().complete(plan("Ready"))
        runCurrent()
        pending.join()
        assertEquals(1.5f, controller.state.value.rate, 0f)
    }

    @Test
    fun sleepTimerFinishChapterDefersPauseUntilChapterBoundary() = runTest(dispatcher) {
        load()
        controller.play()
        runCurrent()
        controller.startSleepTimer(
            minutes = 1,
            finishCurrentChapter = true,
            fadeOut = true,
            shakeToExtend = false
        )
        advanceTimeBy(61_000L)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Playing, controller.state.value.status)
        assertEquals(TtsSleepTimerMode.END_OF_CHAPTER, controller.state.value.sleepTimerMode)

        val id = provider.requests.single().utterance.id
        provider.completions.single().complete(TtsAudioChunk.Streaming(id))
        runCurrent()
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(TtsSleepTimerMode.OFF, controller.state.value.sleepTimerMode)
        assertEquals(1, controller.state.value.chapterIndex)
    }

    @Test
    fun sleepTimerSupportsTwoHoursAndShakeExtendsTimer() = runTest(dispatcher) {
        var registeredShake: (() -> Unit)? = null
        var vibratedCount = 0
        val fakeFeedback = object : TtsSleepTimerFeedback {
            override fun startShakeDetection(onShake: () -> Unit) {
                registeredShake = onShake
            }

            override fun stopShakeDetection() {
                registeredShake = null
            }

            override fun vibrateExtendConfirmation() {
                vibratedCount++
            }
        }
        controller.stop()
        controller = TtsController(
            object : TtsProviderRegistry {
                override fun get(id: TtsProviderId): TtsProvider = provider
            },
            TtsUtterancePlanner(),
            TtsClock { 1_000L },
            preferences,
            sleepTimerFeedback = fakeFeedback
        )
        load()
        controller.play()
        runCurrent()
        controller.startSleepTimer(
            minutes = 90,
            finishCurrentChapter = false,
            fadeOut = true,
            shakeToExtend = true
        )
        assertEquals(90, controller.state.value.sleepTimerMinutes)
        assertEquals(5400, controller.state.value.sleepTimerRemainingSeconds)
        checkNotNull(registeredShake).invoke()
        runCurrent()
        assertEquals(1, vibratedCount)
        assertEquals(100, controller.state.value.sleepTimerMinutes)
        assertEquals(6000, controller.state.value.sleepTimerRemainingSeconds)
    }

    @Test
    fun pitchSemitonesAndVinylLinkUpdateConfigAndResetCleanly() = runTest(dispatcher) {
        load()
        controller.updatePitchSemitones(12)
        runCurrent()
        assertEquals(2.0f, controller.state.value.pitch, 0.001f)
        assertEquals(false, controller.state.value.linkPitchToSpeed)

        controller.updateLinkPitchToSpeed(true)
        controller.updateRate(1.5f)
        runCurrent()
        assertEquals(1.5f, controller.state.value.rate, 0.001f)
        assertEquals(1.5f, controller.state.value.pitch, 0.001f)
        assertEquals(true, controller.state.value.linkPitchToSpeed)

        controller.resetRateAndPitch()
        runCurrent()
        assertEquals(1.0f, controller.state.value.rate, 0.001f)
        assertEquals(1.0f, controller.state.value.pitch, 0.001f)
        assertEquals(false, controller.state.value.linkPitchToSpeed)
    }

    @Test
    fun chapterIndexAndCountTrackActiveChapter() = runTest(dispatcher) {
        load()
        assertEquals(2, controller.state.value.chapterCount)
        assertEquals(0, controller.state.value.chapterIndex)
        controller.seekToUnit(1)
        assertEquals(1, controller.state.value.chapterIndex)
        assertEquals("Second chapter", controller.state.value.chapterTitle)
    }

    @Test
    fun seekByDeltaMsSeeksForwardAndBackwardWithinAndAcrossUnits() = runTest(dispatcher) {
        val longBook = List(6) { idx ->
            ReaderText.Text(
                AnnotatedString("Paragraph $idx alpha beta gamma delta epsilon zeta. ".repeat(6))
            )
        }
        controller.loadBook(1, "Long Book", text = longBook, startReaderTextIndex = 0)
        controller.play()
        runCurrent()

        controller.seekByDeltaMs(30_000L)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Playing, controller.state.value.status)
        assertTrue(controller.state.value.currentPositionMs in 28_000L..32_000L)
        assertTrue(controller.state.value.unitIndex > 0)

        controller.seekByDeltaMs(-10_000L)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Playing, controller.state.value.status)
        assertTrue(controller.state.value.currentPositionMs in 18_000L..22_000L)
    }

    @Test
    fun seekByDeltaMsWhilePausedUpdatesPositionAndKeepsPause() = runTest(dispatcher) {
        val longBook = List(6) { idx ->
            ReaderText.Text(
                AnnotatedString("Paragraph $idx alpha beta gamma delta epsilon zeta. ".repeat(6))
            )
        }
        controller.loadBook(1, "Long Book", text = longBook, startReaderTextIndex = 0)
        controller.play()
        runCurrent()
        controller.pause()
        val requestsBefore = provider.requests.size

        controller.seekByDeltaMs(30_000L)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(requestsBefore, provider.requests.size)
        assertTrue(controller.state.value.currentPositionMs in 28_000L..32_000L)

        controller.seekByDeltaMs(-10_000L)
        runCurrent()
        assertEquals(TtsPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(requestsBefore, provider.requests.size)
        assertTrue(controller.state.value.currentPositionMs in 18_000L..22_000L)
    }

    @Test
    fun midUnitSeekDoesNotJumpClockBetweenAudioPositionAndRangeCallbacks() = runTest(dispatcher) {
        val longBook = List(6) { idx ->
            ReaderText.Text(
                AnnotatedString("Paragraph $idx alpha beta gamma delta epsilon zeta. ".repeat(6))
            )
        }
        controller.loadBook(1, "Long Book", text = longBook, startReaderTextIndex = 0)
        controller.play()
        runCurrent()

        controller.seekByDeltaMs(30_000L)
        runCurrent()
        val afterSeekPos = controller.state.value.currentPositionMs
        val spoken = provider.requests.last().utterance
        val listener = provider.listeners.last()

        listener.onAudioPosition(800L, 4_000L)
        val posAfterFirstAudioTick = controller.state.value.currentPositionMs
        assertTrue(posAfterFirstAudioTick >= afterSeekPos)

        // Word range callbacks arriving right after onAudioPosition must never overwrite the clock backwards.
        listener.onRangeStart(spoken.id, 0, 5, 0)
        assertEquals(posAfterFirstAudioTick, controller.state.value.currentPositionMs)

        listener.onAudioPosition(2_000L, 4_000L)
        val posAfterSecondAudioTick = controller.state.value.currentPositionMs
        assertTrue(posAfterSecondAudioTick >= posAfterFirstAudioTick)

        listener.onRangeStart(spoken.id, 6, 12, 0)
        assertEquals(posAfterSecondAudioTick, controller.state.value.currentPositionMs)
    }

    @Test
    fun completingUnitsAtVaryingDurationsKeepsTimelineMonotonicWithoutJumping() = runTest(dispatcher) {
        val longBook = List(8) { idx ->
            ReaderText.Text(
                AnnotatedString("Paragraph $idx alpha beta gamma delta epsilon zeta. ".repeat(5))
            )
        }
        controller.loadBook(1, "Long Book", text = longBook, startReaderTextIndex = 0)
        val initialTotalMs = controller.state.value.totalDurationMs
        controller.play()
        runCurrent()

        controller.seekByDeltaMs(45_000L)
        runCurrent()
        var previousPosMs = controller.state.value.currentPositionMs

        // Complete several units with wildly differing measured durations; the clock must never jump backwards
        // or rescale totalDurationMs.
        val simulatedDurations = listOf(1_200L, 14_000L, 900L, 11_500L)
        for (dur in simulatedDurations) {
            val req = provider.requests.last()
            val comp = provider.completions.last()
            comp.complete(TtsAudioChunk.File(path = "/tmp/${req.utterance.id}.mp3", durationMs = dur))
            runCurrent()
            val nowPosMs = controller.state.value.currentPositionMs
            assertTrue("Expected monotonic position: $nowPosMs >= $previousPosMs", nowPosMs >= previousPosMs)
            assertEquals(initialTotalMs, controller.state.value.totalDurationMs)
            previousPosMs = nowPosMs
        }
    }

    @Test
    fun updateSeekStepsPersistsAndUpdatesSessionState() = runTest(dispatcher) {
        load()
        assertEquals(10, controller.state.value.seekBackSeconds)
        assertEquals(30, controller.state.value.seekForwardSeconds)

        controller.updateSeekSteps(backSeconds = 5, forwardSeconds = 15)
        runCurrent()
        assertEquals(5, controller.state.value.seekBackSeconds)
        assertEquals(15, controller.state.value.seekForwardSeconds)
        assertEquals(5, preferences.get().seekBackSeconds)
        assertEquals(15, preferences.get().seekForwardSeconds)
    }

    private class FakeProvider : TtsProvider {
        override val id = TtsProviderId.SYSTEM
        var maxChars = 360
        var cached = false
        override val capabilities get() = TtsCapabilities(true, false, true, true, maxChars)
        override fun isCached(request: TtsSynthesizeRequest) = cached
        val requests = mutableListOf<TtsSynthesizeRequest>()
        val listeners = mutableListOf<TtsSpeakListener>()
        var cancelled = false
        var failPreparation = false
        var preparationGate: CompletableDeferred<TtsPrepareResult>? = null
        val completions = mutableListOf<CompletableDeferred<TtsAudioChunk>>()
        var stopCount = 0

        override suspend fun prepare(config: TtsEngineConfig): TtsPrepareResult {
            preparationGate?.let { return withContext(NonCancellable) { it.await() } }
            if (failPreparation) error("Engine unavailable")
            return TtsPrepareResult.Ready
        }

        override fun listVoices(): List<TtsVoice> = emptyList()

        override suspend fun speak(
            request: TtsSynthesizeRequest,
            listener: TtsSpeakListener
        ): TtsAudioChunk {
            requests += request
            listeners += listener
            listener.onStart(request.utterance.id)
            try {
                return CompletableDeferred<TtsAudioChunk>().also { completions += it }.await()
            } finally {
                cancelled = true
            }
        }

        override fun stop() { stopCount++ }
        override fun shutdown() = stop()
        override fun applyConfig(config: TtsEngineConfig) = Unit
    }
}
