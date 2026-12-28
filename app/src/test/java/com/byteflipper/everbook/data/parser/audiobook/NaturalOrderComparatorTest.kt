package com.byteflipper.everbook.data.parser.audiobook

import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalOrderComparatorTest {

    @Test
    fun sortsChapterNumbersNaturallyInsteadOfLexicographically() {
        val input = listOf(
            "Chapter 10.mp3",
            "Chapter 2.mp3",
            "Chapter 1.mp3",
            "Chapter 20.mp3",
            "Chapter 3.mp3"
        )
        val sorted = input.sortedWith(NaturalOrderComparator)
        assertEquals(
            listOf(
                "Chapter 1.mp3",
                "Chapter 2.mp3",
                "Chapter 3.mp3",
                "Chapter 10.mp3",
                "Chapter 20.mp3"
            ),
            sorted
        )
    }

    @Test
    fun sortsMultiDiscPathsAndLeadingZerosDeterministically() {
        val input = listOf(
            "CD2/01.mp3",
            "CD10/01.mp3",
            "CD1/10.mp3",
            "CD1/02.mp3",
            "CD1/2.mp3"
        )
        val sorted = input.sortedWith(NaturalOrderComparator)
        assertEquals(
            listOf(
                "CD1/2.mp3",
                "CD1/02.mp3",
                "CD1/10.mp3",
                "CD2/01.mp3",
                "CD10/01.mp3"
            ),
            sorted
        )
    }
}
