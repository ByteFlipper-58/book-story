package com.byteflipper.everbook.domain.distribution

/** Each reading mode can have one upcoming placement, independent of confirmed impressions. */
internal class ReaderInlineSession {
    private val upcoming = mutableMapOf<ReaderInlineContentMode, ReaderInlineContentPlacement>()
    private val counts = mutableMapOf<ReaderInlineContentMode, Int>()

    fun count(mode: ReaderInlineContentMode) = counts[mode] ?: 0

    fun pending(mode: ReaderInlineContentMode) = upcoming[mode]

    fun reserve(placement: ReaderInlineContentPlacement) {
        check(placement.mode !in upcoming)
        upcoming[placement.mode] = placement
    }

    fun confirm(mode: ReaderInlineContentMode, id: Long): Boolean {
        if (upcoming[mode]?.id != id) return false
        upcoming.remove(mode)
        counts[mode] = count(mode) + 1
        return true
    }

    fun discard(mode: ReaderInlineContentMode) {
        upcoming.remove(mode)
    }

    fun clearPending() = upcoming.clear()

    fun reset() {
        clearPending()
        counts.clear()
    }
}

internal fun nextInlinePosition(visibleEnd: Int, last: Int, lookahead: Int, endGuard: Int): Int? {
    val position = visibleEnd.toLong() + lookahead
    return if (position <= last.toLong() - endGuard) position.toInt() else null
}
