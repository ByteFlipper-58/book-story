package com.byteflipper.everbook.domain.distribution

import org.junit.Assert.*
import org.junit.Test

class ReaderInlineSessionTest {
    private val text = ReaderInlineContentMode.TEXT
    private val pdf = ReaderInlineContentMode.PDF
    private val session = ReaderInlineSession()

    @Test fun reservationDoesNotCountAndImpressionCountsOnce() {
        session.reserve(ReaderInlineContentPlacement(1, text, 10))
        assertEquals(0, session.count(text))
        assertFalse(session.confirm(pdf, 1))
        assertTrue(session.confirm(text, 1))
        assertFalse(session.confirm(text, 1))
        assertEquals(1, session.count(text))
        assertEquals(0, session.count(pdf))
        assertNull(session.pending(text))
    }

    @Test fun skippedAndOldCallbacksCannotConsumeNewSlot() {
        session.reserve(ReaderInlineContentPlacement(1, pdf, 10))
        session.discard(pdf)
        session.reserve(ReaderInlineContentPlacement(2, pdf, 30))
        assertFalse(session.confirm(pdf, 1))
        assertTrue(session.confirm(pdf, 2))
        session.reserve(ReaderInlineContentPlacement(3, pdf, 45))
        session.reset()
        assertFalse(session.confirm(pdf, 3))
        assertEquals(0, session.count(pdf))
    }

    @Test fun disablingAdsKeepsConfirmedCounts() {
        session.reserve(ReaderInlineContentPlacement(1, pdf, 10))
        session.confirm(pdf, 1)
        session.reserve(ReaderInlineContentPlacement(2, text, 20))
        session.clearPending()
        assertFalse(session.confirm(text, 2))
        assertEquals(1, session.count(pdf))
    }

    @Test fun configuredGuardCanExceedTwoPages() {
        assertEquals(90, nextInlinePosition(89, 100, 1, 10))
        assertNull(nextInlinePosition(90, 100, 1, 10))
        assertNull(nextInlinePosition(1, 4, 1, 8))
        assertEquals(100, nextInlinePosition(99, 100, 1, 0))
        assertNull(nextInlinePosition(Int.MAX_VALUE, Int.MAX_VALUE, 1, 0))
    }

    @Test fun mediaFitsPhoneAndTablet() {
        val style = ReaderInlineStyle(0, 0, 360, 800)
        assertEquals(171, style.mediaHeightDp(pdf))
        assertEquals(120, style.copy(screenHeightDp = 360).mediaHeightDp(pdf))
        val tablet = style.copy(widthDp = 800, screenHeightDp = 1024)
        assertEquals(280, tablet.mediaHeightDp(pdf))
        assertEquals(180, tablet.mediaHeightDp(text))
    }
}
