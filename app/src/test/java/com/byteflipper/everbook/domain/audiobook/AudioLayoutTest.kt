package com.byteflipper.everbook.domain.audiobook

import org.junit.Assert.*
import org.junit.Test

class AudioLayoutTest {
    private fun track(i: Int, name: String, path: String = "book") = AudiobookTrack(
        trackIndex = i, title = name, uri = "file:///$path/$name", filePath = "/$path/$name",
        durationMs = 1000, startOffsetMs = i * 1000L
    )
    private val tracks = listOf(track(0, "a"), track(1, "b"))
    private val chapters = tracks.map {
        AudiobookChapter(chapterIndex = it.trackIndex, trackIndex = it.trackIndex, title = it.title,
            startMs = 0, endMs = 1000, bookStartMs = it.startOffsetMs, bookEndMs = it.endOffsetMs)
    }

    @Test fun reorderKeepsBookmarkedTrackAndLocalPosition() {
        val reordered = AudioLayout(tracks, tracks.reversed(), chapters)
        val mark = AudiobookBookmark(bookId = 4, trackIndex = 1, positionMs = 750, bookPositionMs = 1750, chapterTitle = "b")
        assertEquals(750L, reordered.remap(mark).bookPositionMs)
        assertEquals(listOf("b", "a"), reordered.chapters.map { it.title })
        assertEquals(1 to 25L, reordered.locate(0, 25))
    }

    @Test fun movedDirectoryAndNewFirstTrackPreserveContext() {
        val layout = AudioLayout(tracks, listOf(track(0,"intro","new"), track(1,"a","new"), track(2,"b","new")), emptyList())
        assertEquals(2 to 901L, layout.locate(1, 901))
        assertEquals(3000L, layout.duration)
    }

    @Test fun removedTrackRejectsUpdateInsteadOfMovingBookmarks() {
        val layout = AudioLayout(tracks, tracks.take(1), chapters)
        assertThrows(IllegalArgumentException::class.java) { layout.requireComplete() }
        assertThrows(IllegalArgumentException::class.java) { layout.locate(1, 1500) }
    }

    @Test fun sameNameInDifferentDiscCannotReplaceMissingTrack() {
        val layout = AudioLayout(tracks, listOf(tracks[0], track(1, "b", "CD2")), chapters)
        assertThrows(IllegalArgumentException::class.java) { layout.requireComplete() }
        layout.requireComplete(allowMoved = true)
    }

    @Test fun uniqueTitleBeatsOrdinalAndDuplicateUsesOrdinal() {
        assertEquals(1, ChapterMatch.find("Part 1", 0, listOf("Intro", "PART – 1")))
        assertEquals(0, ChapterMatch.find("Part", 0, listOf("Part", "Part")))
        assertNull(ChapterMatch.find("Part", 3, listOf("Intro")))
    }

    @Test fun largeImportKeepsAllTrackOffsets() {
        val bulk = List(1000) { track(it, "part-$it") }
        val layout = AudioLayout(bulk, bulk.reversed(), emptyList())
        bulk.indices.forEach { assertEquals(999 - it to 500L, layout.locate(it, 500)) }
        assertEquals(1_000_000L, layout.duration)
    }
}
