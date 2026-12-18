package com.byteflipper.everbook.domain.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlin.math.abs
import org.junit.Test

class TtsTimelineTest {
    @Test fun sourceDurationDoesNotChangeWhenRateChanges() {
        assertEquals(120_000L, TtsTimeline.toMediaTime(60_000L, 2f))
        assertEquals(120_000L, TtsTimeline.toMediaTime(240_000L, 0.5f))
    }

    @Test fun media3AdvancementMatchesOneSecondOfListeningTime() {
        for (rate in listOf(0.5f, 1f, 1.5f, 2f, 2.5f)) {
            val start = TtsTimeline.toMediaTime(10_000L, rate)
            val end = start + (1_000L * rate).toLong()
            assertEquals(11_000L, TtsTimeline.toListeningTime(end, rate))
        }
    }

    @Test fun seeksRoundTripAcrossMedia3Boundary() {
        for (rate in listOf(0.5f, 1f, 1.5f, 2.5f)) {
            // Both APIs use integer milliseconds. At 0.5x one media ms represents
            // two listening ms, so exact round trips of odd values are impossible.
            val restored = TtsTimeline.toListeningTime(TtsTimeline.toMediaTime(12_345L, rate), rate)
            assertTrue(abs(restored - 12_345L) <= 1L)
        }
    }
}
