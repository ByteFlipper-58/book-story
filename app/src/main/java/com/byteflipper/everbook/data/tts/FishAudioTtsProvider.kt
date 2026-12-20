/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.byteflipper.everbook.domain.tts.TtsAudioChunk
import com.byteflipper.everbook.domain.tts.TtsCapabilities
import com.byteflipper.everbook.domain.tts.TtsEngineConfig
import com.byteflipper.everbook.domain.tts.TtsPrepareResult
import com.byteflipper.everbook.domain.tts.TtsProvider
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsSpeakListener
import com.byteflipper.everbook.domain.tts.TtsSynthesizeRequest
import com.byteflipper.everbook.domain.tts.TtsUtterance
import com.byteflipper.everbook.domain.tts.TtsUtteranceKind
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.domain.tts.TtsVoiceFilters
import com.byteflipper.everbook.domain.tts.TtsVoicePage
import com.byteflipper.everbook.domain.tts.TtsVoiceVisibility
import com.byteflipper.everbook.domain.tts.TtsPreferencesRepository
import com.byteflipper.everbook.domain.tts.TtsTimingQuality
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class FishAudioTtsProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: TtsPreferencesRepository,
    private val audioCache: TtsAudioCache
) : TtsProvider {

    private val gson = Gson()

    override val id: TtsProviderId = TtsProviderId.FISH_AUDIO

    override val capabilities: TtsCapabilities = TtsCapabilities(
        supportsWordTimings = true,
        requiresNetwork = true,
        supportsOffline = false,
        supportsPitch = true,
        maxCharsPerRequest = MAX_CHARS
    )

    private val voicesCache = AtomicReference<List<TtsVoice>>(emptyList())
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
    private val synthesisMutex = Mutex()
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile
    private var currentVolume: Float = 1f
    @Volatile
    private var pauseRequested: Boolean = false
    @Volatile
    private var pausedUtteranceId: String? = null
    @Volatile
    private var pausedPositionMs: Long = 0L
    private var playbackPlayer: ExoPlayer? = null
    private var previewPlayer: ExoPlayer? = null
    private var queuedConfig: TtsEngineConfig? = null
    private var cancelPreview: (() -> Unit)? = null

    private fun getOrCreatePlaybackPlayer(): ExoPlayer {
        playbackPlayer?.let { return it }
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        return ExoPlayer.Builder(context)
            .build()
            .apply {
                setAudioAttributes(attributes, false)
                volume = currentVolume
            }
            .also { playbackPlayer = it }
    }

    private fun releasePlayerOnMain(player: ExoPlayer?) {
        if (player == null) return
        val releaseBlock = {
            runCatching {
                player.stop()
                player.release()
            }
            Unit
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            releaseBlock()
        } else {
            Handler(Looper.getMainLooper()).post(releaseBlock)
        }
    }

    private suspend fun resolveApiKey(): String = preferences.get().fishApiKey

    override suspend fun prepare(config: TtsEngineConfig): TtsPrepareResult =
        withContext(Dispatchers.IO) {
            val apiKey = resolveApiKey()
            if (apiKey.isBlank()) {
                return@withContext TtsPrepareResult.Error("Fish Audio API key is required")
            }
            TtsPrepareResult.Ready
        }

    override fun listVoices(): List<TtsVoice> = voicesCache.get()

    override suspend fun speak(
        request: TtsSynthesizeRequest,
        listener: TtsSpeakListener
    ): TtsAudioChunk {
        val apiKey = resolveApiKey()
        if (apiKey.isBlank()) {
            val message = "Fish Audio API key is required"
            listener.onError(request.utterance.id, message)
            throw IllegalStateException(message)
        }

        val cacheFile = ensureCachedFile(request, apiKey)
        val timings = withContext(Dispatchers.IO) {
            TtsTimingSidecar.read(cacheFile, request.utterance.text)
        }
        listener.onEnqueued(request.utterance.id)

        return playFile(
            file = cacheFile,
            utterance = request.utterance,
            config = request.config,
            startPositionMs = request.startPositionMs,
            wordTimings = timings,
            listener = listener
        )
    }

    override fun isCached(request: TtsSynthesizeRequest): Boolean {
        val modelId = request.config.modelId.ifBlank { DEFAULT_MODEL }
        val file = audioCache.fileFor(
            provider = id.name,
            modelId = modelId,
            voiceId = request.config.voiceId,
            rate = request.config.rate,
            text = request.utterance.text,
            extension = "mp3"
        )
        return file.exists() && file.length() > 0L
    }

    override suspend fun prefetch(request: TtsSynthesizeRequest) {
        val apiKey = resolveApiKey()
        if (apiKey.isBlank()) return
        val file = try {
            ensureCachedFile(request, apiKey)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        withContext(Dispatchers.Main.immediate) {
            val player = playbackPlayer ?: return@withContext
            if (queuedConfig != request.config) return@withContext
            if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                return@withContext
            }
            val count = player.mediaItemCount
            for (i in 0 until count) {
                if (player.getMediaItemAt(i).mediaId == request.utterance.id) {
                    return@withContext
                }
            }
            val currentIdx = player.currentMediaItemIndex
            if (currentIdx > 2) {
                player.removeMediaItems(0, currentIdx - 1)
            }
            player.addMediaItem(buildUtteranceMediaItem(file, request.utterance.id))
        }
    }

    private fun buildUtteranceMediaItem(file: File, utteranceId: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(utteranceId)
            .setUri(Uri.fromFile(file))
            .build()
    }

    private suspend fun ensureCachedFile(
        request: TtsSynthesizeRequest,
        apiKey: String
    ): File = withContext(Dispatchers.IO) {
        val modelId = request.config.modelId.ifBlank { DEFAULT_MODEL }
        val cacheFile = audioCache.fileFor(
            provider = id.name,
            modelId = modelId,
            voiceId = request.config.voiceId,
            rate = request.config.rate,
            text = request.utterance.text,
            extension = "mp3"
        )
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            audioCache.touch(cacheFile)
            return@withContext cacheFile
        }
        synthesisMutex.withLock {
            if (!cacheFile.exists() || cacheFile.length() == 0L) {
                synthesizeToFile(
                    apiKey = apiKey,
                    modelId = modelId,
                    config = request.config,
                    text = request.utterance.text,
                    outFile = cacheFile
                )
                trimCacheProtectingPlayback(cacheFile)
            }
            audioCache.touch(cacheFile)
        }
        cacheFile
    }

    override fun pause() {
        pauseRequested = true
        activeConnection.getAndSet(null)?.let { conn ->
            mainScope.launch(Dispatchers.IO) { runCatching { conn.disconnect() } }
        }
        val player = playbackPlayer ?: return
        val pauseBlock = {
            runCatching {
                pausedUtteranceId = player.currentMediaItem?.mediaId
                pausedPositionMs = player.currentPosition.coerceAtLeast(0L)
                player.playWhenReady = false
                player.pause()
            }
            Unit
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            pauseBlock()
        } else {
            Handler(Looper.getMainLooper()).post(pauseBlock)
        }
    }

    override fun stop() {
        pauseRequested = false
        pausedUtteranceId = null
        pausedPositionMs = 0L
        queuedConfig = null
        activeConnection.getAndSet(null)?.let { conn ->
            mainScope.launch(Dispatchers.IO) { runCatching { conn.disconnect() } }
        }
        val player = playbackPlayer
        playbackPlayer = null
        releasePlayerOnMain(player)
    }

    override fun shutdown() {
        stop()
        val player = playbackPlayer
        playbackPlayer = null
        releasePlayerOnMain(player)
        stopPreview()
        voicesCache.set(emptyList())
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        currentVolume = clamped
        playbackPlayer?.let { player ->
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runCatching { player.volume = clamped }
            } else {
                Handler(Looper.getMainLooper()).post {
                    runCatching { player.volume = clamped }
                }
            }
        }
    }

    override fun applyConfig(config: TtsEngineConfig) {
        playbackPlayer?.let { player ->
            val pitch = config.pitch.coerceIn(0.5f, 2.0f)
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runCatching { player.playbackParameters = PlaybackParameters(player.playbackParameters.speed, pitch) }
            } else {
                Handler(Looper.getMainLooper()).post {
                    runCatching { player.playbackParameters = PlaybackParameters(player.playbackParameters.speed, pitch) }
                }
            }
        }
    }

    suspend fun fetchVoices(
        query: String = "",
        pageNumber: Int = 1,
        pageSize: Int = 30,
        filters: TtsVoiceFilters = TtsVoiceFilters()
    ): TtsVoicePage = withContext(Dispatchers.IO) {
        listVoicesPage(
            apiKey = requireApiKey(),
            query = query,
            pageNumber = pageNumber,
            pageSize = pageSize,
            owned = filters.selfOnly,
            filters = filters
        )
    }

    suspend fun resolveVoice(voiceId: String): TtsVoice? = withContext(Dispatchers.IO) {
        val trimmed = voiceId.trim()
        if (trimmed.isBlank()) return@withContext null
        voicesCache.get().firstOrNull { it.id == trimmed }?.let { return@withContext it }
        val apiKey = preferences.get().fishApiKey
        if (apiKey.isBlank()) return@withContext null
        fetchVoiceById(apiKey, trimmed)
    }

    suspend fun playPreview(voice: TtsVoice) {
        stopPreview()
        val sampleUrl = voice.previewAudioUrl?.takeIf { it.isNotBlank() }
        if (sampleUrl != null) {
            playPreviewUrl(sampleUrl)
            return
        }
        val apiKey = withContext(Dispatchers.IO) { requireApiKey() }
        val modelId = withContext(Dispatchers.IO) {
            preferences.get().fishModel
        }
        val cacheFile = ensureCachedFile(
            TtsSynthesizeRequest(
                utterance = TtsUtterance(
                    id = "fish_preview_${voice.id}",
                    readerTextIndex = 0,
                    kind = TtsUtteranceKind.TEXT,
                    text = PREVIEW_TEXT
                ),
                config = TtsEngineConfig(
                    localeTag = voice.localeTag,
                    voiceId = voice.id,
                    rate = 1f,
                    pitch = 1f,
                    providerId = TtsProviderId.FISH_AUDIO,
                    modelId = modelId
                )
            ),
            apiKey
        )
        playPreviewUrl(Uri.fromFile(cacheFile).toString())
    }

    fun stopPreview() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { stopPreview() }
            return
        }
        cancelPreview?.invoke()
    }

    private suspend fun playPreviewUrl(url: String) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val player = ExoPlayer.Builder(context).build()
            previewPlayer = player
            var released = false
            fun cleanupPreview() {
                if (released) return
                released = true
                if (previewPlayer === player) {
                    previewPlayer = null
                    cancelPreview = null
                }
                releasePlayerOnMain(player)
            }
            cancelPreview = {
                cleanupPreview()
                cont.cancel(CancellationException("Voice preview stopped"))
            }
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        cleanupPreview()
                        if (cont.isActive) cont.resume(Unit)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    cleanupPreview()
                    if (cont.isActive) cont.resumeWithException(error)
                }
            })
            cont.invokeOnCancellation {
                if (Looper.myLooper() == Looper.getMainLooper()) cleanupPreview()
                else Handler(Looper.getMainLooper()).post { cleanupPreview() }
            }
            if (!cont.isActive) {
                cleanupPreview()
                return@suspendCancellableCoroutine
            }
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
        }
    }

    private suspend fun listVoicesPage(
        apiKey: String,
        query: String,
        pageNumber: Int,
        pageSize: Int,
        owned: Boolean,
        filters: TtsVoiceFilters
    ): TtsVoicePage {
        val url = buildString {
            append(MODEL_LIST_URL)
            append("?page_size=").append(pageSize.coerceIn(1, 100))
            append("&page_number=").append(pageNumber.coerceAtLeast(1))
            append("&sort_by=").append(filters.toApiSort())
            if (owned) {
                append("&self=true")
                when (filters.visibility) {
                    TtsVoiceVisibility.PUBLIC -> append("&visibility=public")
                    TtsVoiceVisibility.UNLIST -> append("&visibility=unlist")
                    TtsVoiceVisibility.PRIVATE -> append("&visibility=private")
                    TtsVoiceVisibility.ANY -> Unit
                }
            } else if (filters.licensedOnly) {
                append("&licensed=true")
            }
            appendQueryIfPresent(this, "language", filters.language)
            appendQueryIfPresent(this, "title_language", filters.titleLanguage)
            appendQueryIfPresent(this, "tag", filters.tag)
            if (!owned) {
                appendQueryIfPresent(this, "author_id", filters.authorId)
            }
            val trimmedQuery = query.trim()
            if (trimmedQuery.isNotBlank()) {
                append("&title=").append(URLEncoder.encode(trimmedQuery, Charsets.UTF_8.name()))
            }
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        return withCancellableConnection(connection) {
            val code = connection.responseCode
            if (code !in 200..299) {
                val errorBody = (connection.errorStream ?: connection.inputStream)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                throw IllegalStateException(
                    when (code) {
                        401 -> "Invalid Fish Audio API key"
                        429 -> "Fish Audio rate limit — try again later"
                        else -> "Fish Audio error $code: ${errorBody.take(200)}"
                    }
                )
            }
            val json = connection.inputStream.bufferedReader().use { it.readText() }
            val root = gson.fromJson(json, JsonObject::class.java)
            val items = root.getAsJsonArray("items") ?: JsonArray()
            val voices = items.mapNotNull { element ->
                parseVoice(element.asJsonObject, owned = owned)
            }
            mergeIntoCache(voices)
            val total = root.get("total")?.asInt ?: voices.size
            val hasMore = root.get("has_more")?.takeIf { !it.isJsonNull }?.asBoolean
                ?: (pageNumber * pageSize < total)
            TtsVoicePage(
                items = voices,
                total = total,
                pageNumber = pageNumber,
                hasMore = hasMore
            )
        }
    }

    private suspend fun fetchVoiceById(apiKey: String, voiceId: String): TtsVoice? {
        val connection = (URL("$MODEL_LIST_URL/$voiceId").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        return withCancellableConnection(connection) {
            if (connection.responseCode !in 200..299) return@withCancellableConnection null
            val json = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = gson.fromJson(json, JsonObject::class.java) ?: return@withCancellableConnection null
            val voice = parseVoice(obj, owned = false) ?: return@withCancellableConnection null
            mergeIntoCache(listOf(voice))
            voice
        }
    }

    private fun parseVoice(obj: JsonObject, owned: Boolean): TtsVoice? {
        val id = obj.get("_id")?.asString ?: return null
        val title = obj.get("title")?.asString ?: id
        val languages = obj.getAsJsonArray("languages")
            ?.mapNotNull { it.asString }
            .orEmpty()
        val tags = obj.getAsJsonArray("tags")
            ?.mapNotNull { it.asString }
            .orEmpty()
        val sampleUrl = obj.getAsJsonArray("samples")
            ?.mapNotNull { sample ->
                sample.asJsonObject.get("audio")?.asString?.takeIf { it.isNotBlank() }
            }
            ?.firstOrNull()
        val authorName = obj.getAsJsonObject("author")
            ?.get("nickname")
            ?.asString
            .orEmpty()
        return TtsVoice(
            id = id,
            name = title,
            localeTag = languages.firstOrNull().orEmpty(),
            isNetwork = true,
            authorName = authorName,
            description = obj.get("description")?.asString.orEmpty().trim(),
            coverImageUrl = resolveMediaUrl(obj.get("cover_image")?.asString),
            previewAudioUrl = sampleUrl,
            isMarked = obj.get("marked")?.asBoolean == true,
            isLiked = obj.get("liked")?.asBoolean == true,
            isOwned = owned,
            languages = languages,
            tags = tags
        )
    }

    private fun appendQueryIfPresent(builder: StringBuilder, key: String, value: String?) {
        val trimmed = value?.trim()?.takeIf { it.isNotBlank() } ?: return
        builder.append('&')
            .append(key)
            .append('=')
            .append(URLEncoder.encode(trimmed, Charsets.UTF_8.name()))
    }

    /**
     * Fish list API returns relative media paths like `coverimage/{id}` / `avatars/{id}`.
     * The website serves them via Cloudflare image CDN on public-platform.r2.fish.audio.
     */
    private fun resolveMediaUrl(path: String?): String {
        val trimmed = path?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        return "$MEDIA_CDN_BASE/cdn-cgi/image/width=256,format=webp/$trimmed"
    }

    private fun mergeIntoCache(voices: List<TtsVoice>) {
        if (voices.isEmpty()) return
        voicesCache.updateAndGet { cached ->
            val merged = LinkedHashMap<String, TtsVoice>()
            cached.forEach { merged[it.id] = it }
            voices.forEach {
                merged.remove(it.id)
                merged[it.id] = it
            }
            merged.values.toList().takeLast(MAX_CACHED_VOICES)
        }
    }

    private suspend fun requireApiKey(): String {
        val apiKey = preferences.get().fishApiKey
        if (apiKey.isBlank()) throw IllegalStateException("Fish Audio API key is required")
        return apiKey
    }

    private suspend fun playFile(
        file: File,
        utterance: TtsUtterance,
        config: TtsEngineConfig,
        startPositionMs: Long,
        wordTimings: List<com.byteflipper.everbook.domain.tts.TtsWordTiming>,
        listener: TtsSpeakListener
    ): TtsAudioChunk = withContext(Dispatchers.Main.immediate) {
        stopPreview()
        listener.onTimingQuality(if (wordTimings.isEmpty()) TtsTimingQuality.APPROXIMATE
            else TtsTimingQuality.PROVIDER)
        val wordSpans = WORD_REGEX.findAll(utterance.text).map { it.range }.toList()
        val spokenLen = utterance.text.length.coerceAtLeast(1)
        val utteranceId = utterance.id
        val savedPausedId = pausedUtteranceId
        val savedPausedPosMs = pausedPositionMs
        pauseRequested = false
        pausedUtteranceId = null
        pausedPositionMs = 0L
        val effectiveStartPosMs = when {
            startPositionMs > 0L -> startPositionMs
            queuedConfig == config && savedPausedId == utteranceId && savedPausedPosMs > 0L ->
                savedPausedPosMs
            else -> 0L
        }
        val playbackScope = CoroutineScope(currentCoroutineContext())
        suspendCancellableCoroutine { cont ->
            val player = getOrCreatePlaybackPlayer()
            var settled = false
            var startSignaled = false
            var progressJob: Job? = null
            var measuredItemDurationMs: Long? = null
            lateinit var playerListener: Player.Listener

            fun cleanupPlayback() {
                progressJob?.cancel()
                progressJob = null
                player.removeListener(playerListener)
            }

            fun startProgressTicker() {
                if (progressJob != null) return
                progressJob = playbackScope.launch {
                    var lastStart = -1
                    var lastEnd = -1
                    while (isActive && !settled) {
                        if (player.isPlaying && player.currentMediaItem?.mediaId == utteranceId) {
                            val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                                ?: utterance.baseDurationMs.coerceAtLeast(500L)
                            if (player.duration != C.TIME_UNSET && player.duration > 0L) {
                                measuredItemDurationMs = player.duration
                            }
                            val pos = player.currentPosition.coerceIn(0L, dur)
                            listener.onAudioPosition(pos, dur)
                            val timedWord = wordTimings.lastOrNull { it.startMs <= pos }
                                ?.takeIf { pos <= it.endMs }
                            if (wordTimings.isNotEmpty()) {
                                if (timedWord != null &&
                                    (timedWord.charStart != lastStart || timedWord.charEnd != lastEnd)) {
                                    lastStart = timedWord.charStart
                                    lastEnd = timedWord.charEnd
                                    listener.onRangeStart(utteranceId, lastStart, lastEnd, 0)
                                }
                                delay(PROGRESS_TICK_MS)
                                continue
                            }
                            val fraction = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 0.999f)
                            val spokenTarget = (fraction * spokenLen).toInt()
                            val span = wordSpans.firstOrNull { spokenTarget <= it.last + 1 }
                                ?: wordSpans.lastOrNull()
                            val start = span?.first ?: spokenTarget.coerceIn(0, spokenLen - 1)
                            val end = span?.let { (it.last + 1).coerceAtMost(spokenLen) }
                                ?: (start + 24).coerceAtMost(spokenLen)
                            if (start != lastStart || end != lastEnd) {
                                lastStart = start
                                lastEnd = end
                                listener.onRangeStart(utteranceId, start, end, 0)
                            }
                        }
                        delay(PROGRESS_TICK_MS)
                    }
                }
            }

            fun finishUtteranceNormally() {
                if (settled) return
                settled = true
                if (player.currentMediaItem?.mediaId == utteranceId) {
                    val directDur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    if (directDur != null) measuredItemDurationMs = directDur
                }
                cleanupPlayback()
                listener.onDone(utteranceId)
                if (cont.isActive) {
                    cont.resume(
                        TtsAudioChunk.File(
                            path = file.absolutePath,
                            durationMs = measuredItemDurationMs,
                            wordTimings = wordTimings
                        )
                    )
                }
            }

            playerListener = object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    if (settled) return
                    if (mediaItem?.mediaId != utteranceId) {
                        finishUtteranceNormally()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (settled) return
                    when (playbackState) {
                        Player.STATE_READY -> {
                            if (player.currentMediaItem?.mediaId == utteranceId) {
                                val d = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                                if (d != null) measuredItemDurationMs = d
                                if (!startSignaled && player.playWhenReady) {
                                    startSignaled = true
                                    listener.onStart(utteranceId)
                                    startProgressTicker()
                                }
                            }
                        }

                        Player.STATE_ENDED -> {
                            finishUtteranceNormally()
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (settled) return
                    settled = true
                    queuedConfig = null
                    val message = error.message ?: "Fish Audio playback failed"
                    cleanupPlayback()
                    runCatching {
                        player.stop()
                        player.clearMediaItems()
                    }
                    listener.onError(utteranceId, message)
                    if (cont.isActive) cont.resumeWithException(error)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (!settled && isPlaying && player.currentMediaItem?.mediaId == utteranceId) {
                        val d = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                        if (d != null) measuredItemDurationMs = d
                        if (!startSignaled) {
                            startSignaled = true
                            listener.onStart(utteranceId)
                        }
                        startProgressTicker()
                    }
                }
            }

            cont.invokeOnCancellation {
                if (!settled) {
                    settled = true
                    val shouldPauseOnly = pauseRequested
                    val cancelAction = {
                        cleanupPlayback()
                        if (shouldPauseOnly && player.currentMediaItem?.mediaId == utteranceId) {
                            runCatching {
                                pausedUtteranceId = utteranceId
                                pausedPositionMs = player.currentPosition.coerceAtLeast(0L)
                                player.playWhenReady = false
                                player.pause()
                            }
                        } else {
                            queuedConfig = null
                            runCatching {
                                player.stop()
                                player.clearMediaItems()
                            }
                        }
                        Unit
                    }
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        cancelAction()
                    } else {
                        Handler(Looper.getMainLooper()).post(cancelAction)
                    }
                }
            }

            val targetPitch = config.pitch.coerceIn(0.5f, 2.0f)
            if (player.playbackParameters.speed != 1f || abs(player.playbackParameters.pitch - targetPitch) > 0.005f) {
                player.playbackParameters = PlaybackParameters(1f, targetPitch)
            }
            if (player.volume != currentVolume) {
                player.volume = currentVolume
            }

            val alreadyPausedOnItem =
                queuedConfig == config &&
                player.currentMediaItem?.mediaId == utteranceId &&
                    player.playbackState != Player.STATE_IDLE &&
                    player.playbackState != Player.STATE_ENDED

            var prequeuedIndex = -1
            if (
                !alreadyPausedOnItem &&
                queuedConfig == config &&
                player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED
            ) {
                val curIdx = player.currentMediaItemIndex
                for (i in curIdx.coerceAtLeast(0) until player.mediaItemCount) {
                    if (player.getMediaItemAt(i).mediaId == utteranceId) {
                        prequeuedIndex = i
                        break
                    }
                }
            }

            if (alreadyPausedOnItem) {
                if (effectiveStartPosMs > 0L && abs(player.currentPosition - effectiveStartPosMs) > 1_200L) {
                    player.seekTo(effectiveStartPosMs)
                }
                player.addListener(playerListener)
                player.playWhenReady = true
                player.play()
                if (player.playbackState == Player.STATE_READY) {
                    val d = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    if (d != null) measuredItemDurationMs = d
                    startSignaled = true
                    listener.onStart(utteranceId)
                    startProgressTicker()
                }
            } else if (prequeuedIndex >= 0) {
                if (prequeuedIndex != player.currentMediaItemIndex || effectiveStartPosMs > 0L) {
                    player.seekTo(prequeuedIndex, effectiveStartPosMs)
                }
                player.addListener(playerListener)
                if (!player.playWhenReady) {
                    player.playWhenReady = true
                }
                if (player.isPlaying || (player.playbackState == Player.STATE_READY && player.playWhenReady)) {
                    val d = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    if (d != null) measuredItemDurationMs = d
                    startSignaled = true
                    listener.onStart(utteranceId)
                    startProgressTicker()
                }
            } else {
                queuedConfig = config
                player.setMediaItem(buildUtteranceMediaItem(file, utteranceId))
                if (effectiveStartPosMs > 0L) {
                    player.seekTo(effectiveStartPosMs)
                }
                player.addListener(playerListener)
                player.prepare()
                player.playWhenReady = true
            }
        }
    }

    private suspend fun synthesizeToFile(
        apiKey: String,
        modelId: String,
        config: TtsEngineConfig,
        text: String,
        outFile: File,
        withTimestamps: Boolean = true
    ) {
        val body = JsonObject().apply {
            addProperty("text", text)
            addProperty("format", "mp3")
            addProperty("mp3_bitrate", 128)
            // Keep existing speech quality; unalignable provider rewrites use approximate ranges.
            addProperty("normalize", true)
            if (config.voiceId.isNotBlank()) {
                addProperty("reference_id", config.voiceId.trim())
            }
            add(
                "prosody",
                JsonObject().apply {
                    addProperty("speed", config.rate.coerceIn(0.5f, 2.0f))
                    addProperty("volume", 0)
                    addProperty("normalize_loudness", true)
                }
            )
        }

        val connection = (URL(if (withTimestamps) TTS_URL else LEGACY_TTS_URL)
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 120_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
            if (withTimestamps) setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("model", modelId)
        }

        val requestContext = currentCoroutineContext()
        val temp = File(outFile.absolutePath + ".tmp")
        activeConnection.set(connection)
        try {
            withCancellableConnection(connection) {
                requestContext.ensureActive()
                connection.outputStream.use { os ->
                    os.write(gson.toJson(body).toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                if (withTimestamps && code in listOf(404, 405, 501)) {
                    throw TimestampEndpointUnavailable()
                }
                if (code !in 200..299) {
                    val errorBody = (connection.errorStream ?: connection.inputStream)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()
                    val message = when (code) {
                        401 -> {
                            "Invalid Fish Audio API key"
                        }
                        402 -> "Fish Audio: no credit for model $modelId"
                        429 -> "Fish Audio rate limit — try again later"
                        else -> "Fish Audio error $code: ${errorBody.take(200)}"
                    }
                    throw IllegalStateException(message)
                }

                val timings = if (withTimestamps) {
                    check(connection.contentType.orEmpty().startsWith("text/event-stream")) {
                        "Fish Audio returned an unexpected timestamp response"
                    }
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { input ->
                        FileOutputStream(temp).use { output ->
                            FishTimestampStream().read(input, output, text) { requestContext.ensureActive() }
                        }
                    }
                } else {
                    BufferedInputStream(connection.inputStream).use { input ->
                        FileOutputStream(temp).use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                requestContext.ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    emptyList()
                }
                requestContext.ensureActive()
                check(temp.length() > 0L) { "Fish Audio returned empty audio" }
                if (!temp.renameTo(outFile)) {
                    error("Cannot commit synthesized audio to cache")
                }
                // Metadata is optional; do not throw away already-paid audio if its write fails.
                runCatching { TtsTimingSidecar.write(outFile, text, timings) }
            }
        } catch (error: TimestampEndpointUnavailable) {
            requestContext.ensureActive()
            // Only an explicitly absent endpoint can retry: no double billing on timeouts/5xx.
            synthesizeToFile(apiKey, modelId, config, text, outFile, withTimestamps = false)
        } finally {
            activeConnection.compareAndSet(connection, null)
            temp.delete()
        }
    }

    /**
     * HttpURLConnection is blocking: cancelling its caller must also close the socket.
     * The worker owns the connection until its finally block, even after cancellation.
     */
    private suspend fun <T> withCancellableConnection(
        connection: HttpURLConnection,
        block: () -> T
    ): T = coroutineScope {
        suspendCancellableCoroutine { cont ->
            val worker = launch(Dispatchers.IO) {
                try {
                    val result = block()
                    if (cont.isActive) cont.resume(result)
                } catch (e: Exception) {
                    if (cont.isActive) cont.resumeWithException(e)
                } finally {
                    connection.disconnect()
                }
            }
            cont.invokeOnCancellation {
                worker.cancel()
                mainScope.launch(Dispatchers.IO) { runCatching { connection.disconnect() } }
            }
        }
    }

    private suspend fun trimCacheProtectingPlayback(newFile: File) {
        val protected = withContext(Dispatchers.Main.immediate) {
            buildSet {
                add(newFile)
                listOfNotNull(playbackPlayer, previewPlayer).forEach { player ->
                    repeat(player.mediaItemCount) { index ->
                        val uri = player.getMediaItemAt(index).localConfiguration?.uri
                        if (uri?.scheme == "file") uri.path?.let { add(File(it)) }
                    }
                }
            }
        }
        audioCache.trimToMaxBytes(protectedFiles = protected)
    }

    companion object {
        const val DEFAULT_MODEL = "s2.1-pro-free"
        private const val TTS_URL = "https://api.fish.audio/v1/tts/stream/with-timestamp"
        private const val LEGACY_TTS_URL = "https://api.fish.audio/v1/tts"
        private const val MODEL_LIST_URL = "https://api.fish.audio/model"
        private const val MEDIA_CDN_BASE = "https://public-platform.r2.fish.audio"
        private const val MAX_CHARS = 500
        private const val PREVIEW_TEXT = "Hello. This is a voice preview."
        private const val PROGRESS_TICK_MS = 90L
        private const val MAX_CACHED_VOICES = 300
        private val WORD_REGEX = Regex("\\S+")
    }

    private class TimestampEndpointUnavailable : Exception()
}
