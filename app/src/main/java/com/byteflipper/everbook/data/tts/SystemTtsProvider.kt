/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.byteflipper.everbook.domain.tts.TtsAudioChunk
import com.byteflipper.everbook.domain.tts.TtsCapabilities
import com.byteflipper.everbook.domain.tts.TtsEngineConfig
import com.byteflipper.everbook.domain.tts.TtsPrepareResult
import com.byteflipper.everbook.domain.tts.TtsProvider
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsSpeakListener
import com.byteflipper.everbook.domain.tts.TtsSynthesizeRequest
import com.byteflipper.everbook.domain.tts.TtsUtterancePlanner
import com.byteflipper.everbook.domain.tts.TtsVoice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class SystemTtsProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : TtsProvider {

    override val id: TtsProviderId = TtsProviderId.SYSTEM

    override val capabilities: TtsCapabilities = TtsCapabilities(
        supportsWordTimings = true,
        requiresNetwork = false,
        supportsOffline = true,
        supportsPitch = true,
        maxCharsPerRequest = TtsUtterancePlanner.MAX_UTTERANCE_CHARS
    )

    private class UtteranceSlot(
        val slotId: String,
        val utteranceId: String,
        val config: TtsEngineConfig,
        var speakListener: TtsSpeakListener? = null,
        var onComplete: ((Throwable?) -> Unit)? = null,
        var started: Boolean = false,
        var completed: Boolean = false,
        var error: Throwable? = null,
        var hasRange: Boolean = false,
        var lastRangeStart: Int = 0,
        var lastRangeEnd: Int = 0,
        var lastRangeFrame: Int = 0
    )

    private val initMutex = Mutex()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var initialized = false
    private var appliedConfig: TtsEngineConfig? = null
    @Volatile
    private var currentVolume: Float = 1f
    private val slotsByEngineId = ConcurrentHashMap<String, UtteranceSlot>()
    private val prefetchedEngineIdByUtteranceId = ConcurrentHashMap<String, String>()
    private val utteranceSeq = AtomicLong(0L)
    private val previewCounter = AtomicInteger(0)

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = onMain {
            val engineId = utteranceId ?: return@onMain
            val slot = slotsByEngineId[engineId] ?: return@onMain
            val listener = synchronized(slot) {
                if (slot.completed) return@onMain
                slot.started = true
                slot.speakListener
            }
            listener?.onStart(slot.utteranceId)
        }

        override fun onDone(utteranceId: String?) = onMain {
            val engineId = utteranceId ?: return@onMain
            val slot = slotsByEngineId[engineId] ?: return@onMain
            var listener: TtsSpeakListener? = null
            var callback: ((Throwable?) -> Unit)? = null
            synchronized(slot) {
                if (slot.completed) return@onMain
                slot.completed = true
                listener = slot.speakListener
                callback = slot.onComplete
                if (callback != null) {
                    slot.onComplete = null
                    slot.speakListener = null
                }
            }
            if (callback != null) {
                slotsByEngineId.remove(engineId, slot)
                prefetchedEngineIdByUtteranceId.remove(slot.utteranceId, engineId)
                listener?.onDone(slot.utteranceId)
                callback(null)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            onMain { handleSlotError(utteranceId, "TTS utterance error") }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            onMain { handleSlotError(utteranceId, "TTS error code $errorCode") }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            onMain {
                val engineId = utteranceId ?: return@onMain
                val slot = slotsByEngineId.remove(engineId) ?: return@onMain
                prefetchedEngineIdByUtteranceId.remove(slot.utteranceId, engineId)
                cancelSlot(slot)
            }
        }

        override fun onRangeStart(
            utteranceId: String?,
            start: Int,
            end: Int,
            frame: Int
        ) = onMain {
            val engineId = utteranceId ?: return@onMain
            val slot = slotsByEngineId[engineId] ?: return@onMain
            val listener = synchronized(slot) {
                if (slot.completed) return@onMain
                slot.hasRange = true
                slot.lastRangeStart = start
                slot.lastRangeEnd = end
                slot.lastRangeFrame = frame
                slot.speakListener
            }
            listener?.onTimingQuality(com.byteflipper.everbook.domain.tts.TtsTimingQuality.PROVIDER)
            listener?.onRangeStart(slot.utteranceId, start, end, frame)
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post { block() }
    }

    private fun handleSlotError(utteranceId: String?, message: String) {
        val engineId = utteranceId ?: return
        val slot = slotsByEngineId[engineId] ?: return
        val error = IllegalStateException(message)
        var listener: TtsSpeakListener? = null
        var callback: ((Throwable?) -> Unit)? = null
        synchronized(slot) {
            if (slot.completed) return
            slot.completed = true
            slot.error = error
            listener = slot.speakListener
            callback = slot.onComplete
            if (callback != null) {
                slot.onComplete = null
                slot.speakListener = null
            }
        }
        if (callback != null) {
            slotsByEngineId.remove(engineId, slot)
            prefetchedEngineIdByUtteranceId.remove(slot.utteranceId, engineId)
            listener?.onError(slot.utteranceId, message)
            callback(error)
        }
    }

    override suspend fun prepare(config: TtsEngineConfig): TtsPrepareResult =
        withContext(Dispatchers.Main) {
            try {
                ensureInitialized()
                val engine = tts
                    ?: return@withContext TtsPrepareResult.Error("TTS engine unavailable")
                applyConfigLocked(engine, config)
                val locale = resolveLocale(config.localeTag)
                val availability = engine.isLanguageAvailable(locale)
                when {
                    availability >= TextToSpeech.LANG_AVAILABLE -> TtsPrepareResult.Ready
                    availability == TextToSpeech.LANG_MISSING_DATA ->
                        TtsPrepareResult.MissingLanguageData(locale.toLanguageTag())

                    else -> TtsPrepareResult.Error(
                        "Language not supported: ${locale.toLanguageTag()} ($availability)"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TtsPrepareResult.Error(e.message ?: "Failed to prepare TTS")
            }
        }

    override fun listVoices(): List<TtsVoice> {
        val engine = tts ?: return emptyList()
        return try {
            engine.voices
                ?.map { voice ->
                    val locale = voice.locale
                    val languageCode = locale.language.lowercase(Locale.ROOT)
                    val displayName = buildSystemVoiceDisplayName(voice)
                    TtsVoice(
                        id = voice.name,
                        name = displayName,
                        localeTag = locale.toLanguageTag(),
                        quality = voice.quality,
                        isNetwork = voice.isNetworkConnectionRequired,
                        description = voice.name,
                        languages = listOfNotNull(languageCode.takeIf { it.isNotBlank() })
                    )
                }
                ?.sortedWith(compareBy({ it.localeTag }, { it.name }))
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchVoices(): List<TtsVoice> = withContext(Dispatchers.Main) {
        ensureInitialized()
        listVoices()
    }

    suspend fun resolveVoice(voiceId: String): TtsVoice? {
        val trimmed = voiceId.trim()
        if (trimmed.isBlank()) return null
        listVoices().firstOrNull { it.id == trimmed }?.let { return it }
        return try {
            fetchVoices().firstOrNull { it.id == trimmed }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun playPreview(voice: TtsVoice) = withContext(Dispatchers.Main) {
        ensureInitialized()
        val engine = tts ?: error("TTS engine unavailable")
        clearQueuedSlots()
        appliedConfig = null
        engine.stop()

        val previewLocale = resolveLocale(voice.localeTag)
        val previewText = previewSampleFor(previewLocale.language)

        suspendCancellableCoroutine { cont ->
            val previewLogicalId = "${SYSTEM_PREVIEW_UTTERANCE_ID}_${previewCounter.incrementAndGet()}"
            val engineId = nextEngineId(previewLogicalId)
            val targetVoice = engine.voices?.firstOrNull { it.name == voice.id }
            engine.language = previewLocale
            engine.setSpeechRate(1f)
            engine.setPitch(1f)
            if (targetVoice != null) {
                engine.voice = targetVoice
            }

            val slot = UtteranceSlot(
                slotId = engineId,
                utteranceId = previewLogicalId,
                config = TtsEngineConfig(
                    localeTag = voice.localeTag,
                    voiceId = voice.id,
                    rate = 1f,
                    pitch = 1f
                ),
                onComplete = { error ->
                    if (cont.isActive) {
                        if (error == null) cont.resume(Unit) else cont.resumeWithException(error)
                    }
                }
            )
            slotsByEngineId[engineId] = slot

            cont.invokeOnCancellation {
                onMain {
                    if (slotsByEngineId.remove(engineId, slot)) engine.stop()
                }
            }

            val result = engine.speak(
                previewText,
                TextToSpeech.QUEUE_FLUSH,
                Bundle(),
                engineId
            )
            if (result == TextToSpeech.ERROR) {
                slotsByEngineId.remove(engineId, slot)
                if (cont.isActive) {
                    cont.resumeWithException(IllegalStateException("Failed to play voice preview"))
                }
            }
        }
    }

    fun stopPreview() {
        onMain {
            // Closing a voice picker without a preview must not stop narration.
            if (slotsByEngineId.values.none {
                    it.utteranceId.startsWith("${SYSTEM_PREVIEW_UTTERANCE_ID}_")
                }) return@onMain
            clearQueuedSlots()
            appliedConfig = null
            tts?.stop()
        }
    }

    override fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
    }

    private fun speakParamsBundle(): Bundle = Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume)
    }

    override suspend fun prefetch(request: TtsSynthesizeRequest) {
        withContext(Dispatchers.Main.immediate) {
            val engine = tts
            if (!initialized || engine == null) return@withContext
            val logicalId = request.utterance.id
            val existingEngineId = prefetchedEngineIdByUtteranceId[logicalId]
            val existingSlot = existingEngineId?.let { slotsByEngineId[it] }
            if (existingSlot != null && existingSlot.config == request.config) {
                return@withContext
            }

            applyConfigLocked(engine, request.config)
            val engineId = nextEngineId(logicalId)
            val slot = UtteranceSlot(
                slotId = engineId,
                utteranceId = logicalId,
                config = request.config
            )
            slotsByEngineId[engineId] = slot
            prefetchedEngineIdByUtteranceId[logicalId] = engineId

            val result = engine.speak(
                request.utterance.text,
                TextToSpeech.QUEUE_ADD,
                speakParamsBundle(),
                engineId
            )
            if (result == TextToSpeech.ERROR) {
                slotsByEngineId.remove(engineId, slot)
                prefetchedEngineIdByUtteranceId.remove(logicalId, engineId)
            }
        }
    }

    override suspend fun speak(
        request: TtsSynthesizeRequest,
        listener: TtsSpeakListener
    ): TtsAudioChunk = withContext(Dispatchers.Main.immediate) {
        ensureInitialized()
        val engine = tts ?: error("TTS engine unavailable")

        val logicalId = request.utterance.id
        val prefetchedEngineId = prefetchedEngineIdByUtteranceId.remove(logicalId)
        val prefetchedSlot = prefetchedEngineId?.let { slotsByEngineId[it] }
            ?.takeIf { it.config == request.config }

        if (prefetchedSlot != null) {
            return@withContext awaitPrefetchedSlot(
                engine = engine,
                slot = prefetchedSlot,
                logicalId = logicalId,
                listener = listener
            )
        }

        clearQueuedSlots()
        applyConfigLocked(engine, request.config)

        suspendCancellableCoroutine { cont ->
            val engineId = nextEngineId(logicalId)
            val slot = UtteranceSlot(
                slotId = engineId,
                utteranceId = logicalId,
                config = request.config,
                speakListener = listener,
                onComplete = { error ->
                    if (cont.isActive) {
                        if (error == null) {
                            cont.resume(TtsAudioChunk.Streaming(logicalId))
                        } else {
                            cont.resumeWithException(error)
                        }
                    }
                }
            )
            slotsByEngineId[engineId] = slot

            cont.invokeOnCancellation {
                onMain {
                    if (slotsByEngineId.remove(engineId, slot)) {
                        clearQueuedSlots()
                        engine.stop()
                    }
                }
            }

            val result = engine.speak(
                request.utterance.text,
                TextToSpeech.QUEUE_FLUSH,
                speakParamsBundle(),
                engineId
            )
            if (result == TextToSpeech.ERROR) {
                slotsByEngineId.remove(engineId, slot)
                val message = "Failed to enqueue utterance"
                listener.onError(logicalId, message)
                if (cont.isActive) cont.resumeWithException(IllegalStateException(message))
            } else {
                listener.onEnqueued(logicalId)
            }
        }
    }

    private suspend fun awaitPrefetchedSlot(
        engine: TextToSpeech,
        slot: UtteranceSlot,
        logicalId: String,
        listener: TtsSpeakListener
    ): TtsAudioChunk = suspendCancellableCoroutine { cont ->
        var alreadyStarted = false
        var alreadyCompleted = false
        var completedError: Throwable? = null
        var hasRange = false
        var rangeStart = 0
        var rangeEnd = 0
        var rangeFrame = 0

        synchronized(slot) {
            slot.speakListener = listener
            alreadyStarted = slot.started
            alreadyCompleted = slot.completed
            completedError = slot.error
            hasRange = slot.hasRange
            rangeStart = slot.lastRangeStart
            rangeEnd = slot.lastRangeEnd
            rangeFrame = slot.lastRangeFrame
            if (!alreadyCompleted) {
                slot.onComplete = { error ->
                    if (cont.isActive) {
                        if (error == null) {
                            cont.resume(TtsAudioChunk.Streaming(logicalId))
                        } else {
                            cont.resumeWithException(error)
                        }
                    }
                }
            }
        }

        cont.invokeOnCancellation {
            onMain {
                synchronized(slot) {
                    slot.onComplete = null
                    slot.speakListener = null
                }
                if (slotsByEngineId.remove(slot.slotId, slot)) {
                    clearQueuedSlots()
                    engine.stop()
                }
            }
        }

        listener.onEnqueued(logicalId)
        if (alreadyStarted) {
            listener.onStart(logicalId)
        }
        if (hasRange) {
            listener.onTimingQuality(com.byteflipper.everbook.domain.tts.TtsTimingQuality.PROVIDER)
            listener.onRangeStart(logicalId, rangeStart, rangeEnd, rangeFrame)
        }
        if (alreadyCompleted) {
            slotsByEngineId.remove(slot.slotId, slot)
            val err = completedError
            if (err == null) {
                listener.onDone(logicalId)
                if (cont.isActive) cont.resume(TtsAudioChunk.Streaming(logicalId))
            } else {
                listener.onError(logicalId, err.message ?: "TTS error")
                if (cont.isActive) cont.resumeWithException(err)
            }
        }
    }

    override fun stop() {
        clearQueuedSlots()
        tts?.stop()
    }

    override fun shutdown() {
        stop()
        appliedConfig = null
        tts?.setOnUtteranceProgressListener(null)
        tts?.shutdown()
        tts = null
        initialized = false
    }

    override fun applyConfig(config: TtsEngineConfig) {
        val engine = tts ?: return
        applyConfigLocked(engine, config)
    }

    private fun clearQueuedSlots() {
        prefetchedEngineIdByUtteranceId.clear()
        slotsByEngineId.entries.toList().forEach { (id, slot) ->
            if (slotsByEngineId.remove(id, slot)) cancelSlot(slot)
        }
    }

    override fun releasePlaybackResources() {
        if (slotsByEngineId.values.none {
                it.utteranceId.startsWith("${SYSTEM_PREVIEW_UTTERANCE_ID}_")
            }) shutdown()
    }

    private fun cancelSlot(slot: UtteranceSlot) {
        val error = CancellationException("TTS utterance stopped")
        val callback = synchronized(slot) {
            slot.completed = true
            slot.error = error
            slot.speakListener = null
            slot.onComplete.also { slot.onComplete = null }
        }
        callback?.invoke(error)
    }

    private fun nextEngineId(logicalId: String): String =
        "${logicalId}#${utteranceSeq.incrementAndGet()}"

    private suspend fun ensureInitialized() {
        if (initialized && tts != null) return
        initMutex.withLock {
            if (initialized && tts != null) return
            val engine = suspendCancellableCoroutine { cont ->
                lateinit var created: TextToSpeech
                created = TextToSpeech(context) { status ->
                    // Some engines report initialization before the constructor returns.
                    mainHandler.post {
                        if (!cont.isActive) {
                            created.shutdown()
                        } else if (status == TextToSpeech.SUCCESS) {
                            cont.resume(created)
                        } else {
                            created.shutdown()
                            cont.resumeWithException(
                                IllegalStateException("TextToSpeech init failed: $status")
                            )
                        }
                    }
                }
                cont.invokeOnCancellation { mainHandler.post { created.shutdown() } }
            }
            engine.setOnUtteranceProgressListener(progressListener)
            tts = engine
            initialized = true
        }
    }

    private fun applyConfigLocked(engine: TextToSpeech, config: TtsEngineConfig) {
        val previous = appliedConfig
        if (previous == config) return

        val resetVoice = config.voiceId.isBlank() && previous?.voiceId?.isNotBlank() == true
        if (previous == null || previous.localeTag != config.localeTag || resetVoice) {
            engine.language = resolveLocale(config.localeTag)
        }
        if (previous == null || previous.rate != config.rate) {
            engine.setSpeechRate(config.rate.coerceIn(0.5f, 2.5f))
        }
        if (previous == null || previous.pitch != config.pitch) {
            engine.setPitch(config.pitch.coerceIn(0.5f, 2.0f))
        }
        if (config.voiceId.isNotBlank() && (previous == null || previous.voiceId != config.voiceId)) {
            val voice = engine.voices?.firstOrNull { it.name == config.voiceId }
            if (voice != null) {
                engine.voice = voice
            }
        }
        appliedConfig = config
    }

    private fun resolveLocale(tag: String): Locale {
        if (tag.isBlank()) return Locale.getDefault()
        return try {
            Locale.forLanguageTag(tag)
        } catch (_: Exception) {
            Locale.getDefault()
        }
    }

    private fun buildSystemVoiceDisplayName(voice: android.speech.tts.Voice): String {
        val locale = voice.locale
        val localeName = locale.getDisplayName(Locale.getDefault())
            .replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
            .ifBlank { locale.toLanguageTag() }
        val shortCode = voice.name
            .removePrefix("${locale.toLanguageTag()}-")
            .removePrefix("${locale.language}-${locale.country}-".lowercase(Locale.ROOT))
            .removePrefix("${locale.language}_".lowercase(Locale.ROOT))
            .takeIf { it.isNotBlank() && it != voice.name }
            ?: voice.name.substringAfterLast('-', voice.name)
        return "$localeName · $shortCode"
    }

    private fun previewSampleFor(languageCode: String): String = when (languageCode.lowercase(Locale.ROOT)) {
        "ru" -> "Привет. Это пример голоса для чтения книг."
        "uk" -> "Привіт. Це приклад голосу для читання книг."
        "es" -> "Hola. Esta es una vista previa de la voz."
        "de" -> "Hallo. Dies ist eine Sprachvorschau."
        "fr" -> "Bonjour. Ceci est un aperçu de la voix."
        "it" -> "Ciao. Questa è un'anteprima della voce."
        "pl" -> "Cześć. To jest podgląd głosu."
        "pt" -> "Olá. Esta é uma prévia da voz."
        "tr" -> "Merhaba. Bu bir ses önizlemesidir."
        "ar" -> "مرحبًا. هذه معاينة للصوت."
        "hi" -> "नमस्ते। यह आवाज़ का पूर्वावलोकन है।"
        "zh" -> "你好，这是一段语音预览。"
        else -> "Hello. This is a voice preview."
    }

    private companion object {
        const val SYSTEM_PREVIEW_UTTERANCE_ID = "system_preview"
    }
}
