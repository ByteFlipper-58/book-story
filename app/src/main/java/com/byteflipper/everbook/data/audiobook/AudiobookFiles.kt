package com.byteflipper.everbook.data.audiobook

import android.app.Application
import android.net.Uri
import androidx.room.withTransaction
import com.byteflipper.everbook.data.repository.BookCoverFiles
import com.byteflipper.everbook.data.local.room.BookDatabase
import com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser
import com.byteflipper.everbook.domain.audiobook.*
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

class AudiobookFiles @Inject constructor(
    private val app: Application,
    private val db: BookDatabase,
    private val repo: AudiobookRepository,
    private val parser: AudiobookFileParser,
    private val prefs: AudiobookPlaybackStore
) {
    suspend fun applyLayout(
        id: Int,
        source: Uri?,
        order: List<Int>?,
        preview: BookWithCover? = null
    ) = withContext(Dispatchers.IO) {
        val book = db.dao.findBookById(id)
        val old = repo.getTracks(id)
        val layout: AudioLayout
        val path: String
        if (order != null) {
            require(order.sorted() == old.indices.toList())
            layout = AudioLayout(old, order.map { old[it] }, repo.getChapters(id))
            path = book.filePath
        } else if (preview != null) {
            layout = AudioLayout(old, preview.audiobookTracks, preview.audiobookChapters)
            path = book.filePath
        } else {
            val root = if (source != null) CachedFileCompat.fromUri(app, source)
                else CachedFileCompat.fromFullPath(app, prefs.root(id) ?: book.filePath)
                    ?: old.singleOrNull()?.let { CachedFileCompat.fromUri(app, Uri.parse(it.uri)) }
            val result = if (source == null && old.size > 1 && root?.isDirectory == false) {
                // A manual merge may span directories. Its saved track list is the source of truth.
                val files = old.map { track ->
                    CachedFileCompat.fromFullPath(app, track.filePath)
                        ?: CachedFileCompat.fromUri(app, Uri.parse(track.uri),
                            CachedFileCompat.build(name = track.filePath.substringAfterLast('/'), path = track.filePath))
                }
                requireNotNull(parser.parse(AudiobookCandidate(root, files, book.title)))
            } else requireNotNull(parser.parse(requireNotNull(root)))
            val scanned = result.audiobookTracks
            val byPath = scanned.associateBy { it.filePath }
            val retained = old.mapNotNull { byPath[it.filePath] }
            val known = retained.toSet()
            val ordered = if (retained.size == old.size && scanned.filter { it in known } != retained)
                retained + scanned.filterNot { it in known } else scanned
            val previousChapters = repo.getChapters(id).groupBy { it.trackIndex }
            val scannedChapters = result.audiobookChapters.groupBy { it.trackIndex }
            val oldByPath = old.associateBy { it.filePath }
            // A standalone file may have received its chapter sheet from the parent folder.
            val chapters = ordered.flatMap { track ->
                val prior = oldByPath[track.filePath]
                val saved = previousChapters[prior?.trackIndex].orEmpty()
                val fresh = scannedChapters[track.trackIndex].orEmpty()
                if (saved.size > 1 && fresh.size <= 1 && prior?.durationMs == track.durationMs)
                    saved.map { it.copy(trackIndex = track.trackIndex) }
                else fresh
            }
            layout = AudioLayout(old, ordered, chapters)
            path = result.book.filePath
        }
        layout.requireComplete(allowMoved = source != null)
        val marks = repo.observeBookmarks(id).first()
        val (index, position) = layout.locate(book.audioTrackIndex, book.audioPositionMs)
        val covers = BookCoverFiles(app)
        val cover = preview?.coverImage?.let(covers::write)
        try {
            db.withTransaction {
                repo.saveTracksAndChapters(id, layout.tracks, layout.chapters)
                cover?.let { db.dao.updateCover(id, it.toString()) }
                preview?.book?.description?.let { description ->
                    val latest = db.dao.findBookById(id)
                    db.dao.updateBookDetails(
                        id,
                        latest.title,
                        latest.author,
                        description,
                        latest.filePath,
                        latest.series,
                        latest.seriesNumber
                    )
                }
                db.audiobookDao.updateSource(id, path, layout.duration)
                val progress = AudiobookTimeline.progress(layout.tracks[index].startOffsetMs + position, layout.duration)
                db.dao.updateAudioPlaybackPosition(id, index, position, progress)
                marks.forEach { repo.upsertBookmark(layout.remap(it)) }
            }
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) covers.discard(cover?.toString())
            throw e
        }
        if (cover != null) covers.discard(book.image)
        if (source != null) prefs.saveRoot(id, source.toString())
    }

    // Hash only on explicit backup/restore. Do not write local paths or content URIs to the archive.
    private suspend fun archiveKeys(tracks: List<AudiobookTrack>): List<String> {
        val buffer = ByteArray(128 * 1024)
        return tracks.map { track ->
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val input = requireNotNull(app.contentResolver.openInputStream(Uri.parse(track.uri)))
            input.use {
                var total = 0L
                while (true) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val n = it.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                    total += n
                }
                require(total > 0)
            }
            android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
        }
    }

    // Only portable data. Never load a file path or a content URI supplied by an archive.
    suspend fun export(id: Int, uri: Uri) = withContext(Dispatchers.IO) {
        val book = db.dao.findBookById(id)
        val tracks = repo.getTracks(id)
        val data = JsonObject().apply {
            addProperty("version", 2)
            addProperty("title", book.title)
            addProperty("track", book.audioTrackIndex)
            addProperty("ms", book.audioPositionMs)
            addProperty("speed", book.audioPlaybackSpeed)
            addProperty("boost", book.audioBoostDb)
            addProperty("silence", book.audioSkipSilence)
            addProperty("pitch", prefs.getPitchSemitones(id))
            addProperty("linkedPitch", prefs.isLinkPitchToSpeed(id))
            add("tracks", JsonArray().apply {
                archiveKeys(tracks).forEach { add(it) }
            })
            add("bookmarks", JsonArray().apply {
                repo.observeBookmarks(id).first().forEach { mark ->
                    add(JsonObject().apply {
                        addProperty("track", mark.trackIndex)
                        addProperty("ms", mark.positionMs)
                        addProperty("created", mark.createdAt)
                        addProperty("note", mark.note.orEmpty())
                    })
                }
            })
        }
        val bytes = data.toString().toByteArray()
        require(bytes.size <= MAX_BYTES)
        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
    }

    suspend fun restore(id: Int, uri: Uri) = withContext(Dispatchers.IO) {
        val bytes = requireNotNull(app.contentResolver.openInputStream(uri)).use { input ->
            val buf = ByteArray(MAX_BYTES + 1)
            var n = 0
            while (n < buf.size) {
                val count = input.read(buf, n, buf.size - n)
                if (count < 0) break
                n += count
            }
            require(n <= MAX_BYTES)
            buf.decodeToString(0, n)
        }
        val data = JsonParser.parseString(bytes).asJsonObject
        require(data["version"].asInt == 2)
        val tracks = repo.getTracks(id)
        val names = data["tracks"].asJsonArray.map { it.asString }
        val current = archiveKeys(tracks)
        require(names.sorted() == current.sorted() && names.isNotEmpty())
        val byContent = current.zip(tracks).groupBy({ it.first }, { it.second }).mapValues { ArrayDeque(it.value) }
        val ordered = names.map { byContent.getValue(it).removeFirst() }
        val layout = AudioLayout(ordered, ordered, repo.getChapters(id))
        val i = data["track"].asInt
        require(i in tracks.indices)
        val (_, pos) = layout.locate(i, data["ms"].asLong)
        val speed = data["speed"].asFloat
        require(speed in .25f..3f)
        val pitch = data["pitch"].asInt
        val linked = data["linkedPitch"].asBoolean
        val marks = data["bookmarks"].asJsonArray.map {
            val m = it.asJsonObject
            val index = m["track"].asInt
            require(index in tracks.indices)
            layout.remap(AudiobookBookmark(
                bookId = id, trackIndex = index, positionMs = m["ms"].asLong,
                bookPositionMs = 0, chapterTitle = "", createdAt = m["created"].asLong,
                note = m["note"].asString.ifBlank { null }
            ))
        }
        db.withTransaction {
            repo.saveTracksAndChapters(id, layout.tracks, layout.chapters)
            val progress = AudiobookTimeline.progress(layout.tracks[i].startOffsetMs + pos, layout.duration)
            db.dao.updateAudioPlaybackPosition(id, i, pos, progress)
            repo.updateAudioSettings(id, speed, data["silence"].asBoolean, data["boost"].asInt)
            db.audiobookDao.deleteBookmarksForBook(id)
            marks.forEach { repo.upsertBookmark(it) }
        }
        prefs.setPitchSemitones(id, pitch)
        prefs.setLinkPitchToSpeed(id, linked)
        prefs.markCustomSpeed(id)
    }

    private companion object { const val MAX_BYTES = 4 * 1024 * 1024 }
}
