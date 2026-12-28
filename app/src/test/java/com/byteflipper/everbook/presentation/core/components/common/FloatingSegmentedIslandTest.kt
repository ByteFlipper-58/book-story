/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingSegmentedIslandTest {

    @Test
    fun equalWidthDividesMaxWidthEvenlyWithRemainder() {
        val widths = computeFloatingIslandSegmentWidths(
            naturalWidthsPx = intArrayOf(60, 140),
            maxWidthPx = 301,
            equalWidth = true
        )

        assertArrayEquals(intArrayOf(151, 150), widths)
    }

    @Test
    fun proportionalKeepsNaturalWidthsWhenFittingInsideMaxWidth() {
        val widths = computeFloatingIslandSegmentWidths(
            naturalWidthsPx = intArrayOf(56, 102, 124),
            maxWidthPx = 320,
            equalWidth = false
        )

        assertArrayEquals(intArrayOf(56, 102, 124), widths)
    }

    @Test
    fun proportionalPreservesShortLabelsAndSplitsRemainingBudgetAcrossLongLabels() {
        val widths = computeFloatingIslandSegmentWidths(
            naturalWidthsPx = intArrayOf(56, 136, 172),
            maxWidthPx = 318,
            equalWidth = false
        )

        assertArrayEquals(intArrayOf(56, 131, 131), widths)
        assertEquals(318, widths.sum())
    }

    @Test
    fun handlesEmptyAndZeroWidthInputsSafely() {
        assertArrayEquals(
            intArrayOf(),
            computeFloatingIslandSegmentWidths(intArrayOf(), 300, equalWidth = false)
        )
        assertArrayEquals(
            intArrayOf(0, 0, 0),
            computeFloatingIslandSegmentWidths(intArrayOf(50, 80, 100), 0, equalWidth = false)
        )
    }
}
