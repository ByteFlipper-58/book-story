/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.library.book

enum class BookMediaType {
    EBOOK,
    AUDIOBOOK
}

fun String?.toBookMediaType(): BookMediaType {
    return BookMediaType.entries.firstOrNull { it.name.equals(this, ignoreCase = true) }
        ?: BookMediaType.EBOOK
}
