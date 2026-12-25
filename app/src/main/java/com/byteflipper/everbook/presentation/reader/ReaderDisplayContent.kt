/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import com.byteflipper.everbook.domain.distribution.ReaderInlineContentMode
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentPlacement
import com.byteflipper.everbook.domain.reader.ReaderText

data class ReaderDisplayContent(
    val rows: List<ReaderDisplayRow>,
    private val displayToTextIndex: IntArray,
    private val textToDisplayIndex: IntArray
) {
    val textCount: Int get() = textToDisplayIndex.size

    fun displayIndexToTextIndex(index: Int): Int {
        if (displayToTextIndex.isEmpty()) return 0
        return displayToTextIndex[index.coerceIn(displayToTextIndex.indices)]
    }

    fun textIndexToDisplayIndex(index: Int): Int {
        if (textToDisplayIndex.isEmpty()) return 0
        return textToDisplayIndex[index.coerceIn(textToDisplayIndex.indices)]
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as ReaderDisplayContent

        if (rows != other.rows) return false
        if (!displayToTextIndex.contentEquals(other.displayToTextIndex)) return false
        if (!textToDisplayIndex.contentEquals(other.textToDisplayIndex)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = rows.hashCode()
        result = 31 * result + displayToTextIndex.contentHashCode()
        result = 31 * result + textToDisplayIndex.contentHashCode()
        return result
    }
}

sealed interface ReaderDisplayRow {
    data class Text(
        val readerIndex: Int,
        val entry: ReaderText
    ) : ReaderDisplayRow

    data class InlineContent(
        val placement: ReaderInlineContentPlacement
    ) : ReaderDisplayRow
}

fun buildReaderDisplayContent(
    text: List<ReaderText>,
    inlineContentPlacements: List<ReaderInlineContentPlacement>
): ReaderDisplayContent {
    val placementsByTextIndex = inlineContentPlacements
        .asSequence()
        .filter { it.mode == ReaderInlineContentMode.TEXT }
        .filter { it.progressUnit in text.indices }
        .sortedBy { it.id }
        .groupBy { it.progressUnit }

    if (placementsByTextIndex.isEmpty()) {
        val identity = IntArray(text.size) { it }
        return ReaderDisplayContent(
            rows = text.mapIndexed { index, entry -> ReaderDisplayRow.Text(index, entry) },
            displayToTextIndex = identity,
            textToDisplayIndex = identity
        )
    }

    val rowCount = text.size + placementsByTextIndex.values.sumOf { it.size }
    val displayToTextIndex = IntArray(rowCount)
    val textToDisplayIndex = IntArray(text.size)
    val rows = buildList<ReaderDisplayRow>(rowCount) {
        text.forEachIndexed { index, entry ->
            textToDisplayIndex[index] = size
            displayToTextIndex[size] = index
            add(ReaderDisplayRow.Text(index, entry))
            placementsByTextIndex[index]?.forEach { placement ->
                displayToTextIndex[size] = index
                add(ReaderDisplayRow.InlineContent(placement))
            }
        }
    }

    return ReaderDisplayContent(
        rows = rows,
        displayToTextIndex = displayToTextIndex,
        textToDisplayIndex = textToDisplayIndex
    )
}
