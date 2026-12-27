/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.browse

import org.junit.Assert.*
import org.junit.Test

class AudioTrackLayoutTest {
    @Test
    fun singleAndGroupedCorners() {
        val single = audioTrackLayout(null, listOf("book.m4b"))
        assertEquals(TrackEdges(true, true), single.single().edges)
        val rows = audioTrackLayout("/book", listOf("/book/a.mp3", "/book/b.mp3", "/book/c.mp3"))
        assertEquals(
            listOf(TrackEdges(true, false), TrackEdges(false, false), TrackEdges(false, true)),
            rows.map { it.edges },
        )
    }

    @Test
    fun discHeadersOwnTopCornersAndKeepDuplicateNamesDistinct() {
        val rows =
            audioTrackLayout(
                "/book",
                listOf("/book/CD1/01.mp3", "/book/CD1/02.mp3", "/book/CD2/01.mp3"),
            )
        assertEquals(listOf(2, 0, 1), rows.map { it.discSize })
        assertEquals(3, rows.distinctBy { it.key }.size)
        assertTrue(rows.none { it.edges.top })
        assertEquals(listOf(false, true, true), rows.map { it.edges.bottom })
    }

    @Test
    fun manualOrderWinsOverGrouping() {
        val paths = listOf("/a/CD1/1", "/a/CD1/2", "/a/CD2/1")
        val moved = paths.moveTrack(2, 1)
        val rows = audioTrackLayout("/a", moved)
        assertEquals(listOf("CD1", "CD2", "CD1"), rows.map { it.disc })
        assertEquals(listOf(1, 1, 1), rows.map { it.discSize })
        assertEquals(paths, moved.moveTrack(1, 2))
    }

    @Test
    fun invalidMoveIsIgnored() {
        val paths = listOf("a", "b")
        assertSame(paths, paths.moveTrack(-1, 0))
        assertSame(paths, paths.moveTrack(1, 2))
        assertSame(paths, paths.moveTrack(0, 0))
    }

    @Test
    fun externalFilesAndSimilarlyNamedDirectoriesAreNotDiscs() {
        val paths = listOf("/books/CD1/1", "/book/1984/1")
        assertTrue(audioTrackLayout("/book", paths).all { it.disc == null })
        assertNull(audioTrackLayout(null, listOf("CD1/1")).single().disc)
    }
}
