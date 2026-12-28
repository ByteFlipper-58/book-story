package com.byteflipper.everbook.domain.use_case.translation

import com.byteflipper.everbook.domain.translation.BookTranslationEntryType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookLanguageDetectionTest {
    private fun paragraphs(vararg codes: String) = codes.mapIndexed { index, code ->
        BookTranslationUnit(index, BookTranslationEntryType.TEXT, code.repeat(50))
    }

    @Test fun ignoresForeignIntroduction() = runTest {
        val units = paragraphs("ru", "en", "en", "en", "en")
        assertEquals("en", detectBookLanguage(units) { it.take(2) })
    }

    @Test fun ambiguousAndUnknownSamplesDoNotLockInFirstLanguage() = runTest {
        val units = paragraphs("ru", "en", "xx")
        assertNull(detectBookLanguage(units) { it.take(2).takeUnless { code -> code == "xx" } })
        assertNull(detectBookLanguage(units) { null })
    }

    @Test fun boundedSamplingCoversWholeBook() = runTest {
        val samples = mutableListOf<String>()
        val units = List(100) { BookTranslationUnit(it, BookTranslationEntryType.TEXT, "$it " + "a".repeat(900)) }
        detectBookLanguage(units) { samples.add(it); "en" }
        assertEquals(listOf("10", "30", "50", "70", "90"), samples.map { it.substringBefore(" ") })
        assertEquals(500, samples.maxOf { it.length })
    }

    @Test fun shortLinesAreCombined() = runTest {
        val units = listOf("Hello", "world").mapIndexed { i, text ->
            BookTranslationUnit(i, BookTranslationEntryType.TEXT, text)
        }
        assertEquals("en", detectBookLanguage(units) { if (it == "Hello world") "en" else null })
    }
}
