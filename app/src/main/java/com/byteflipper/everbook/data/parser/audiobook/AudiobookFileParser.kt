/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.parser.audiobook

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.Log
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.parser.FileParser
import com.byteflipper.everbook.domain.audiobook.AudiobookCandidate
import com.byteflipper.everbook.domain.audiobook.AudiobookChapter
import com.byteflipper.everbook.domain.audiobook.AudiobookTrack
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.library.book.BookMediaType
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.domain.library.category.CategoryDefaults
import com.byteflipper.everbook.domain.ui.UIText
import com.byteflipper.everbook.presentation.core.constants.isAudioFileName
import com.byteflipper.everbook.presentation.core.constants.isMp4AudioFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject

private const val AUDIOBOOK_PARSER = "Audiobook Parser"
private const val MAX_COVER_DIMENSION = 1024

@javax.inject.Singleton
class AudiobookFileParser @Inject constructor(
    private val application: Application
) : FileParser {

    internal data class TrackMetadata(
        val title: String?,
        val album: String?,
        val artist: String?,
        val durationMs: Long,
        val coverBytes: ByteArray?,
        val track: Int? = null,
        val disc: Int? = null
    )

    override suspend fun parse(cachedFile: CachedFile): BookWithCover? = withContext(Dispatchers.IO) {
        if (!cachedFile.canAccess()) {
            Log.e(AUDIOBOOK_PARSER, "Audiobook path is not accessible: ${cachedFile.path}")
            return@withContext null
        }

        if (cachedFile.isDirectory) {
            parseDirectoryAudiobook(cachedFile)
        } else if (cachedFile.name.isAudioFileName()) {
            parseTracks(AudiobookCandidate(cachedFile, listOf(cachedFile),
                cachedFile.name.substringBeforeLast('.').ifBlank { cachedFile.name }))
        } else {
            null
        }
    }

    suspend fun coverOnly(source: CachedFile, tracks: List<AudiobookTrack>): Bitmap? =
        withContext(Dispatchers.IO) {
            if (source.isDirectory) {
                val image = AudioSidecars.covers(source.listFiles().filterNot { it.isDirectory }).firstOrNull()
                image?.let(AudioSidecars::cover)?.let { return@withContext it }
            }
            for (track in tracks) {
                currentCoroutineContext().ensureActive()
                val picture = runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(application, android.net.Uri.parse(track.uri))
                        retriever.embeddedPicture
                    } finally {
                        retriever.release()
                    }
                }.getOrNull()
                picture?.let(::decodeSampledBitmap)?.let { return@withContext it }
            }
            null
        }

    internal val discovery = AudiobookDiscovery { readMetadata(it, false) }

    suspend fun parse(plan: AudiobookCandidate): BookWithCover? = withContext(Dispatchers.IO) {
        if (plan.tracks.any { !it.canAccess() }) return@withContext null
        parseTracks(plan)
    }

    private suspend fun parseDirectoryAudiobook(dir: CachedFile): BookWithCover? {
        val plans = mutableListOf<AudiobookCandidate>()
        discovery.scan(dir) { it.audio?.let(plans::add) }
        val plan = plans.singleOrNull() ?: return null
        return discovery.resolve(plan).singleOrNull()?.let { parseTracks(it) }
    }

    private suspend fun parseTracks(plan: AudiobookCandidate): BookWithCover? {
        val dir = plan.root
        val audioFiles = plan.tracks
        val sheets = plan.sheets.mapNotNull { file -> AudioSidecars.read(file)?.let { file to it } }

        if (audioFiles.isEmpty()) {
            Log.w(AUDIOBOOK_PARSER, "No audio files found inside folder: ${dir.path}")
            return null
        }

        val selectedCover = plan.covers.firstOrNull()?.let(AudioSidecars::cover)
        val tracks = ArrayList<AudiobookTrack>(audioFiles.size)
        val chapters = ArrayList<AudiobookChapter>(audioFiles.size)
        var offsetMs = 0L
        var detectedAlbum: String? = null
        var detectedArtist: String? = null
        var coverBytes: ByteArray? = null

        audioFiles.forEachIndexed { idx, audioFile ->
            currentCoroutineContext().ensureActive()
            val meta = readMetadata(audioFile, includeCover = selectedCover == null && coverBytes == null)
            if (detectedAlbum == null && !meta.album.isNullOrBlank()) {
                detectedAlbum = meta.album
            }
            if (detectedArtist == null && !meta.artist.isNullOrBlank()) {
                detectedArtist = meta.artist
            }
            if (coverBytes == null && meta.coverBytes != null) {
                coverBytes = meta.coverBytes
            }

            val duration = meta.durationMs.coerceAtLeast(0L)
            val embedded = if (audioFile.name.isMp4AudioFileName()) {
                extractMp4Chapters(audioFile, duration)
            } else emptyList()
            val trackDuration = maxOf(duration, embedded.lastOrNull()?.endMs ?: 0L)
            val fallbackName = audioFile.name.substringBeforeLast('.').trim().ifBlank { audioFile.name }
            val trackTitle = meta.title?.takeIf { it.isNotBlank() } ?: fallbackName

            tracks += AudiobookTrack(
                trackIndex = idx,
                title = trackTitle,
                uri = audioFile.uri.toString(),
                filePath = audioFile.path,
                durationMs = trackDuration,
                startOffsetMs = offsetMs
            )

            val subChapters = embedded.ifEmpty {
                sheets.firstNotNullOfOrNull { (file, text) ->
                    val cue = file.name.endsWith(".cue", true)
                    if (!cue && audioFiles.size > 1) return@firstNotNullOfOrNull null
                    val path = audioFile.path.removePrefix(file.path.substringBeforeLast('/') + "/")
                    AudioSidecars.parse(text, cue, path.takeIf { audioFiles.size > 1 }, trackDuration)
                        .takeIf { it.isNotEmpty() }
                }.orEmpty()
            }
            if (subChapters.isNotEmpty()) {
                subChapters.forEach { raw ->
                    val endMs = (raw.endMs ?: trackDuration).coerceAtLeast(raw.startMs)
                    chapters += AudiobookChapter(
                        chapterIndex = chapters.size,
                        trackIndex = idx,
                        title = raw.title,
                        startMs = raw.startMs,
                        endMs = endMs,
                        bookStartMs = offsetMs + raw.startMs,
                        bookEndMs = offsetMs + endMs
                    )
                }
            } else {
                chapters += AudiobookChapter(
                    chapterIndex = chapters.size,
                    trackIndex = idx,
                    title = trackTitle,
                    startMs = 0L,
                    endMs = trackDuration,
                    bookStartMs = offsetMs,
                    bookEndMs = offsetMs + trackDuration
                )
            }

            offsetMs += trackDuration
        }

        val coverBitmap = selectedCover ?: coverBytes?.let(::decodeSampledBitmap)
        val mp4 = audioFiles.firstOrNull { it.name.isMp4AudioFileName() }?.let(::extractMp4Metadata)
        val title = if (plan.separate) plan.title else detectedAlbum ?: mp4?.album
            ?: tracks.singleOrNull()?.title?.takeIf { it != audioFiles.first().name.substringBeforeLast('.') }
            ?: mp4?.title?.takeIf { audioFiles.size == 1 } ?: plan.title
        val authorText = detectedArtist ?: mp4?.author ?: mp4?.narrator
        val author = authorText?.let { UIText.StringValue(it) } ?: UIText.StringResource(R.string.unknown_author)
        val folderDescription = plan.descriptions.firstOrNull()?.let(AudioSidecars::description)
            ?: buildAudiobookDescription(mp4?.description, mp4?.narrator, authorText)

        return BookWithCover(
            book = Book(
                title = title,
                author = author,
                description = folderDescription,
                scrollIndex = 0,
                scrollOffset = 0,
                progress = 0f,
                filePath = dir.path,
                lastOpened = null,
                categoryId = CategoryDefaults.PLANNING,
                coverImage = null,
                mediaType = BookMediaType.AUDIOBOOK,
                audioTrackIndex = 0,
                audioPositionMs = 0L,
                audioDurationMs = offsetMs
            ),
            coverImage = coverBitmap,
            audiobookTracks = tracks,
            audiobookChapters = chapters
        )
    }

    // Bound the cache by bytes, including embedded pictures. Unknown timestamps cannot validate a hit.
    private val cache = object : android.util.LruCache<String, TrackMetadata>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: TrackMetadata) = 1024 + (value.coverBytes?.size ?: 0)
    }

    private fun readMetadata(file: CachedFile, includeCover: Boolean): TrackMetadata {
        if (file.lastModified <= 0 || file.size <= 0) return readUncached(file, includeCover)
        val key = "${file.uri}:${file.size}:${file.lastModified}:$includeCover"
        cache.get(key)?.let { return it }
        return readUncached(file, includeCover).also {
            if (it.durationMs > 0) cache.put(key, it)
        }
    }

    private fun readUncached(file: CachedFile, includeCover: Boolean): TrackMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            if (file.uri.scheme == "file") {
                retriever.setDataSource(file.uri.path)
            } else {
                application.contentResolver.openFileDescriptor(file.uri, "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                } ?: retriever.setDataSource(application, file.uri)
            }

            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()
                    ?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)?.trim()
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val cover = if (includeCover) {
                try {
                    retriever.embeddedPicture
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }

            TrackMetadata(
                title = title,
                album = album,
                artist = artist,
                durationMs = durationMs,
                coverBytes = cover,
                track = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    ?.substringBefore('/')?.toIntOrNull(),
                disc = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                    ?.substringBefore('/')?.toIntOrNull()
            )
        } catch (e: Exception) {
            Log.w(AUDIOBOOK_PARSER, "Failed reading metadata for ${file.name}: ${e.message}")
            TrackMetadata(null, null, null, 0L, null)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun extractMp4Chapters(file: CachedFile, durationMs: Long): List<RawMp4Chapter> {
        return try {
            if (file.uri.scheme == "file") {
                FileInputStream(File(file.uri.path.orEmpty())).use { fis ->
                    Mp4ChapterParser.parse(fis.channel, durationMs)
                }
            } else {
                application.contentResolver.openFileDescriptor(file.uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { fis ->
                        Mp4ChapterParser.parse(fis.channel, durationMs)
                    }
                } ?: emptyList()
            }
        } catch (e: Exception) {
            Log.w(AUDIOBOOK_PARSER, "Failed parsing MP4 chapters for ${file.name}: ${e.message}")
            emptyList()
        }
    }

    private fun extractMp4Metadata(file: CachedFile): RawMp4Metadata {
        return try {
            if (file.uri.scheme == "file") {
                FileInputStream(File(file.uri.path.orEmpty())).use { fis ->
                    Mp4ChapterParser.parseMetadata(fis.channel)
                }
            } else {
                application.contentResolver.openFileDescriptor(file.uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { fis ->
                        Mp4ChapterParser.parseMetadata(fis.channel)
                    }
                } ?: RawMp4Metadata()
            }
        } catch (e: Exception) {
            Log.w(AUDIOBOOK_PARSER, "Failed parsing MP4 metadata for ${file.name}: ${e.message}")
            RawMp4Metadata()
        }
    }

    private fun buildAudiobookDescription(
        rawDescription: String?,
        narrator: String?,
        author: String?
    ): String? {
        val parts = mutableListOf<String>()
        val cleanNarrator = narrator?.trim()?.takeIf {
            it.isNotBlank() && !it.equals(author?.trim(), ignoreCase = true)
        }
        if (cleanNarrator != null) {
            parts += application.getString(R.string.audiobook_narrator_format, cleanNarrator)
        }
        val cleanDesc = rawDescription?.trim()?.takeIf { it.isNotBlank() }
        if (cleanDesc != null) {
            parts += cleanDesc
        }
        return parts.joinToString("\n\n").takeIf { it.isNotBlank() }
    }

    private fun decodeSampledBitmap(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_COVER_DIMENSION ||
                bounds.outHeight / sampleSize > MAX_COVER_DIMENSION
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (_: Exception) {
            null
        }
    }
}
