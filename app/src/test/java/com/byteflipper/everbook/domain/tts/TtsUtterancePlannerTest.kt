package com.byteflipper.everbook.domain.tts

import androidx.compose.ui.text.AnnotatedString
import com.byteflipper.everbook.domain.reader.ReaderText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsUtterancePlannerTest {
    private val planner = TtsUtterancePlanner()

    @Test
    fun readerIndexSearchReturnsFirstChunkOfParagraph() {
        val units = listOf(unit(2), unit(2), unit(2), unit(5), unit(8))
        assertEquals(0, planner.findUnitIndexAtOrAfter(units, 2))
        assertEquals(3, planner.findUnitIndexAtOrAfter(units, 3))
        assertEquals(4, planner.findUnitIndexAtOrAfter(units, 100))
        assertEquals(0, planner.findUnitIndexAtOrAfter(emptyList(), 1))
    }

    @Test
    fun timingSearchHandlesBoundaries() {
        val units = listOf(
            unit(0).copy(baseStartMs = 0L, baseDurationMs = 500L),
            unit(1).copy(baseStartMs = 500L, baseDurationMs = 1_000L)
        )
        assertEquals(0, planner.findUnitIndexAtPositionMs(units, -1L))
        assertEquals(1, planner.findUnitIndexAtPositionMs(units, 500L))
        assertEquals(1, planner.findUnitIndexAtPositionMs(units, 99_000L))
    }

    @Test
    fun planningSkipsImagesAndOptionalChapterTitles() {
        val units = planner.buildUnits(
            listOf(
                ReaderText.Chapter(title = "Chapter", nested = false),
                ReaderText.Image(),
                ReaderText.Text(AnnotatedString("  Some text.  ")),
                ReaderText.Separator
            ),
            skipChapterTitles = true
        )
        assertEquals(1, units.size)
        assertEquals(2, units.single().readerTextIndex)
        assertEquals(2, units.single().charOffsetInParagraph)
        assertEquals("Some text.", units.single().text)
    }

    @Test
    fun splitParagraphRetainsRawOffsetsAndContiguousTimeline() {
        val units = planner.buildUnits(
            listOf(ReaderText.Text(AnnotatedString("Sentence. ".repeat(120)))),
            maxChars = 100
        )
        assertTrue(units.size > 1)
        assertEquals(units.size, units.map { it.id }.distinct().size)
        units.zipWithNext().forEach { (first, next) ->
            assertTrue(next.charOffsetInParagraph > first.charOffsetInParagraph)
            assertEquals(first.baseStartMs + first.baseDurationMs, next.baseStartMs)
        }
    }

    private fun unit(index: Int) = TtsUtterance(
        id = "unit_$index",
        readerTextIndex = index,
        kind = TtsUtteranceKind.TEXT,
        text = "Text."
    )
}
