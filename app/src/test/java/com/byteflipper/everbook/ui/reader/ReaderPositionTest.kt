package com.byteflipper.everbook.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderPositionTest {
    @Test fun percentageWaitsForFinalSizeEvenWhenRowCountStaysTheSame() {
        assertNull(readerRestoreIndex(101, true, 0.6f, 20))
        assertEquals(60, readerRestoreIndex(101, false, 0.6f, 20))
    }

    @Test fun savedIndexWaitsUntilAvailable() {
        assertNull(readerRestoreIndex(5, true, 0f, 5))
        assertEquals(5, readerRestoreIndex(6, true, 0f, 5))
        assertEquals(4, readerRestoreIndex(5, false, 0f, 5))
    }

    @Test fun emptyAndSingleRowBooksStayInBounds() {
        assertNull(readerRestoreIndex(0, false, 0f, 0))
        assertEquals(0, readerRestoreIndex(1, false, 1f, 10))
    }

    @Test fun jumpFromEndUsesDestination() {
        assertEquals(1f, readerProgress(95, 100, reachedEnd = true))
        assertEquals(0.25f, readerProgress(25, 100, reachedEnd = false))
        assertEquals(0f, readerProgress(0, 100, reachedEnd = false))
    }

    @Test fun longLastParagraphHasToBeScrolledToTheBottom() {
        val progress = readerProgress(100, 100, reachedEnd = false)
        assertEquals(0.9999f, progress)
        assertEquals(100, readerRestoreIndex(101, false, progress, 100))
        assertEquals(1f, readerProgress(100, 100, reachedEnd = true))
    }

    @Test fun singleParagraphCanBeCompleted() {
        assertEquals(0f, readerProgress(0, 0, reachedEnd = false))
        assertEquals(1f, readerProgress(0, 0, reachedEnd = true))
    }

    @Test fun cappedPercentagePreservesExactRowInLargeBooks() {
        for (index in 99995..100000) {
            val progress = readerProgress(index, 100000, reachedEnd = false)
            assertEquals(index, readerRestoreIndex(100001, false, progress, index))
        }
    }
}
