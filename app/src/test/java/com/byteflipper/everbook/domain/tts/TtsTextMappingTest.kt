package com.byteflipper.everbook.domain.tts

import androidx.compose.ui.text.AnnotatedString
import com.byteflipper.everbook.domain.reader.ReaderText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsTextMappingTest {
    private val planner = TtsUtterancePlanner()
    private fun units(raw: String, max: Int = 360) =
        planner.buildUnits(listOf(ReaderText.Text(AnnotatedString(raw))), maxChars = max)

    @Test fun wordAfterDeletedUrlKeepsExactSourceOffset() {
        val raw = "До https://example.com/path после."
        val unit = units(raw).single()
        val spoken = unit.text.indexOf("после")
        assertEquals(TtsTextRange(raw.indexOf("после"), raw.indexOf("после") + 5),
            unit.rawRange(spoken, spoken + 5))
    }

    @Test fun expandedWordsPointAtOriginalAbbreviation() {
        val raw = "Это т.е. пример."
        val unit = units(raw).single()
        assertEquals("Это то есть пример.", unit.text)
        val start = unit.text.indexOf("то есть")
        assertEquals(TtsTextRange(raw.indexOf("т.е."), raw.indexOf("т.е.") + 4),
            unit.rawRange(start, start + 2))
        assertEquals(TtsTextRange(raw.indexOf("пример"), raw.indexOf("пример") + 6),
            unit.rawRange(unit.text.indexOf("пример"), unit.text.indexOf("пример") + 6))
    }

    @Test fun removedFootnoteAndWhitespaceDoNotShiftFollowingWord() {
        val raw = "  Первое[12]    второе."
        val unit = units(raw).single()
        val start = unit.text.indexOf("второе")
        assertEquals(raw.indexOf("второе"), unit.rawRange(start, start + 6).start)
        assertEquals(start, unit.spokenOffset(raw.indexOf("второе")))
    }

    @Test fun expandedTextIsSplitAfterNormalizationAndNeverExceedsProviderLimit() {
        val raw = "и т.п. ".repeat(80)
        val result = units(raw, 40)
        assertTrue(result.size > 1)
        assertTrue(result.all { it.text.length <= 40 })
        assertTrue(result.all { it.sourceMapping != null })
    }

    @Test fun chunkCoordinatesStayAbsoluteWithinParagraph() {
        val raw = "  ${"Слово. ".repeat(100)}последнее."
        val result = units(raw, 50)
        val last = result.last()
        val start = last.text.indexOf("последнее")
        assertEquals(raw.indexOf("последнее"), last.rawRange(start, start + 9).start)
    }

    @Test fun allAbbreviationsRetainTheirWholeSourceRange() {
        for ((abbreviation, expanded) in listOf(
            "и т.д." to "и так далее", "и т.п." to "и тому подобное",
            "т.е." to "то есть", "т.к." to "так как"
        )) {
            val raw = "Начало $abbreviation конец."
            val unit = units(raw).single()
            val spoken = unit.text.indexOf(expanded)
            assertTrue("Missing expansion: ${unit.text}", spoken >= 0)
            assertEquals(
                TtsTextRange(raw.indexOf(abbreviation), raw.indexOf(abbreviation) + abbreviation.length),
                unit.rawRange(spoken, spoken + expanded.length)
            )
        }
    }

    @Test fun ordinaryWordsAreNotMistakenForAbbreviations() {
        assertEquals("Те книги, это те вещи.", units("Те книги, это те вещи.").single().text)
    }
}
