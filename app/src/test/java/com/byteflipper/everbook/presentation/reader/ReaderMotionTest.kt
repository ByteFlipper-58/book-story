package com.byteflipper.everbook.presentation.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderMotionTest {
    @Test fun speedRampsUpAndStaysStable() {
        assertEquals(0f, autoScrollDistance(100f, 16, 0), 0.001f)
        assertEquals(0.8f, autoScrollDistance(100f, 16, 500), 0.001f)
        assertEquals(1.6f, autoScrollDistance(100f, 16, 5000), 0.001f)
    }

    @Test fun stalledFrameDoesNotSkipText() {
        assertEquals(5f, autoScrollDistance(100f, 2000, 4000), 0.001f)
        assertEquals(0f, autoScrollDistance(100f, -10, 4000), 0.001f)
    }

    @Test fun sameDistanceAtDifferentFrameRates() {
        for (fps in listOf(60, 90, 120)) {
            var distance = 0f
            for (frame in 1..fps) {
                val dt = frame * 1000L / fps - (frame - 1) * 1000L / fps
                distance += autoScrollDistance(100f, dt, 2000)
            }
            assertEquals(100f, distance, 0.001f)
        }
    }

    @Test fun shortParagraphDoesNotMoveWithEachLine() {
        assertEquals(76f, spokenFocusOffset(200, 1000f, 180f, 0.9f), 0.001f)
    }

    @Test fun measuredLineWinsOverCharacterEstimate() {
        assertEquals(2200f, spokenFocusOffset(3000, 1000f, 2200f, 0.3f), 0.001f)
    }

    @Test fun fallbackReachesLastLineWithoutOvershoot() {
        assertEquals(3000f, spokenFocusOffset(3000, 1000f, null, 1f), 0.001f)
        assertEquals(1000f, spokenFocusOffset(3000, 1000f, null, 0.3f), 0.001f)
    }
}
