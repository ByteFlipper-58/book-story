/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.browse

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook

enum class ImportPhase {
    PREPARING,
    READY,
    SAVING,
}

@Immutable
data class BookImportState(
    val books: List<SelectableNullableBook> = emptyList(),
    val phase: ImportPhase = ImportPhase.READY,
) {
    val selected = books.filter { it.selected && it.data is NullableBook.NotNull }
    val mergeable = selected.filter { it.audio != null && it.audio.updateId == null }
    val canSave: Boolean
        get() = phase == ImportPhase.READY && selected.isNotEmpty()

    fun toggle(book: SelectableNullableBook): BookImportState {
        if (phase != ImportPhase.READY || book.data !is NullableBook.NotNull) return this
        if (book.selected && selected.size == 1) return this
        val index = books.indexOf(book)
        if (index < 0) return this
        return copy(
            books =
                books.toMutableList().apply { this[index] = book.copy(selected = !book.selected) }
        )
    }
}
