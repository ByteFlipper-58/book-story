/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.parser.audiobook

/**
 * Heuristics for detecting multi-disc / multi-part audiobook subfolders (e.g. `CD1`, `Disc 2`,
 * `Часть 1`, `Диск 02`, `01`) so a parent book folder collapses into a single audiobook instead of
 * showing every disc as a separate book.
 */
object AudiobookFolderRules {

    private val discPrefixPattern = Regex(
        pattern = "^(cd|disc|disk|part|pt|vol|volume|side|chapter|ch|book|диск|часть|том|сторона|глава|книга)[\\s._-]*([0-9]{1,3}|[a-dA-D]|[ivxIVX]{1,4})(\\b.*)?$",
        option = RegexOption.IGNORE_CASE
    )

    // 1..3 digits avoids misclassifying year-named books like "1984" or "2001".
    private val shortNumberPattern = Regex("^\\d{1,3}$")

    fun isDiscSubfolderName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        return discPrefixPattern.matches(trimmed) || shortNumberPattern.matches(trimmed)
    }
}
