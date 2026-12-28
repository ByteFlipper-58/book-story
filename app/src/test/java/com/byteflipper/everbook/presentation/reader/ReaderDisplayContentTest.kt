package com.byteflipper.everbook.presentation.reader

import com.byteflipper.everbook.domain.distribution.ReaderInlineContentMode
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentPlacement
import com.byteflipper.everbook.domain.reader.ReaderText
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderDisplayContentTest {
    private val entries = List(3) { ReaderText.Separator }

    @Test fun noInsertionsKeepIndicesAndClampEdges() {
        val content = buildReaderDisplayContent(entries, emptyList())
        assertEquals(3, content.textCount)
        for (i in -1..3) {
            assertEquals(i.coerceIn(0, 2), content.textIndexToDisplayIndex(i))
            assertEquals(i.coerceIn(0, 2), content.displayIndexToTextIndex(i))
        }
        assertEquals(0, buildReaderDisplayContent(emptyList(), emptyList()).displayIndexToTextIndex(1))
    }

    @Test fun insertionsRespectOrderAndMapBackToParagraph() {
        val content = buildReaderDisplayContent(entries, listOf(
            ReaderInlineContentPlacement(2, ReaderInlineContentMode.TEXT, 0),
            ReaderInlineContentPlacement(1, ReaderInlineContentMode.TEXT, 0),
            ReaderInlineContentPlacement(3, ReaderInlineContentMode.PDF, 1),
            ReaderInlineContentPlacement(4, ReaderInlineContentMode.TEXT, 3),
            ReaderInlineContentPlacement(5, ReaderInlineContentMode.TEXT, 2)
        ))
        assertEquals(listOf(0, 3, 4), entries.indices.map(content::textIndexToDisplayIndex))
        assertEquals(listOf(0, 0, 0, 1, 2, 2), content.rows.indices.map(content::displayIndexToTextIndex))
        assertEquals(listOf(1L, 2L, 5L), content.rows.filterIsInstance<ReaderDisplayRow.InlineContent>()
            .map { it.placement.id })
    }
}
