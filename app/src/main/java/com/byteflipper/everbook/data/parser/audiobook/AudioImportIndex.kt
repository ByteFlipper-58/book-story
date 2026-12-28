package com.byteflipper.everbook.data.parser.audiobook

import android.net.Uri
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.data.local.dto.AudiobookTrackEntity
import com.byteflipper.everbook.domain.audiobook.AudiobookCandidate

/** Resolve membership before adding cards, including tracks hidden inside previously imported books. */
internal class AudioImportIndex(
    private val books: Map<String, Int>,
    tracks: List<AudiobookTrackEntity>
) {
    private val byBook = tracks.groupBy { it.bookId }
    private val paths = tracks.mapTo(hashSetOf()) { it.filePath.lowercase() }
    private val uris = tracks.mapTo(hashSetOf()) { CachedFileCompat.identity(Uri.parse(it.uri)) }

    fun pending(plan: AudiobookCandidate): List<AudiobookCandidate> {
        val available = plan.tracks.filterNot {
            it.path.lowercase() in paths || CachedFileCompat.identity(it.uri) in uris || it.path.lowercase() in books
        }
        if (available.isEmpty()) return emptyList()
        val id = books[plan.root.path.lowercase()]
        val companion = plan.companionBook?.takeUnless { it.path.lowercase() in books }
        if (id == null && available.size == plan.tracks.size) {
            return listOf(plan.copy(companionBook = companion))
        }

        // Only offer an update if every previous track is present and no other book overlaps.
        val old = id?.let { byBook[it] }.orEmpty()
        if (old.isNotEmpty() && old.size + available.size == plan.tracks.size) {
            val byPath = plan.tracks.associateBy { it.path.lowercase() }
            val retained = old.sortedBy { it.trackIndex }.mapNotNull { byPath[it.filePath.lowercase()] }
            if (retained.size == old.size) {
                val known = retained.toSet()
                val order = if (plan.tracks.filter { it in known } == retained) plan.tracks else retained + available
                return listOf(plan.copy(updateId = id, tracks = order, companionBook = companion))
            }
        }
        return plan.copy(tracks = available).split()
    }
}
