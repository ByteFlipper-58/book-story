package com.byteflipper.everbook.presentation.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderAnnotationTest {
    @Test fun emptyLayoutHasNoBoundingBox() {
        assertNull(annotationOffset(0, 0))
    }

    @Test fun staleAnnotationUsesNearestCharacter() {
        assertEquals(0, annotationOffset(-1, 5))
        assertEquals(3, annotationOffset(3, 5))
        assertEquals(4, annotationOffset(5, 5))
        assertEquals(4, annotationOffset(80, 5))
    }
}
