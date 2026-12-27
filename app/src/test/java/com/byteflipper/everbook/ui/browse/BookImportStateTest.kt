/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.browse

import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.domain.ui.UIText
import org.junit.Assert.*
import org.junit.Test

class BookImportStateTest {
    private fun book(title: String): SelectableNullableBook {
        val book =
            Book(
                title = title,
                author = UIText.StringValue("Author"),
                description = null,
                filePath = title,
                coverImage = null,
                scrollIndex = 0,
                scrollOffset = 0,
                progress = 0f,
                lastOpened = null,
            )
        return SelectableNullableBook(NullableBook.NotNull(BookWithCover(book, null)), true)
    }

    private val first = book("one")
    private val second = book("two")
    private val failed = SelectableNullableBook(NullableBook.Null("missing", null), true)

    @Test
    fun failedFilesCannotBeSavedOrToggled() {
        val state = BookImportState(listOf(failed))
        assertFalse(state.canSave)
        assertSame(state, state.toggle(failed))
    }

    @Test
    fun lastValidSelectionIsPreserved() {
        val state = BookImportState(listOf(first, failed, second))
        val updated = state.toggle(first)
        assertEquals(listOf(second), updated.selected)
        assertSame(updated, updated.toggle(second))
        assertSame(updated, updated.toggle(first))
        assertEquals(state, updated.toggle(updated.books.first()))
        assertTrue(updated.canSave)
    }

    @Test
    fun processingDisablesChangesAndDuplicateSaves() {
        for (phase in listOf(ImportPhase.PREPARING, ImportPhase.SAVING)) {
            val state = BookImportState(listOf(first, second), phase)
            assertFalse(state.canSave)
            assertSame(state, state.toggle(second))
        }
    }
}
