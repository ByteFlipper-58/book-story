package com.byteflipper.everbook.ui.reader

import kotlin.math.roundToInt

internal fun readerRestoreIndex(
    textSize: Int,
    isParsing: Boolean,
    progress: Float,
    savedIndex: Int
): Int? {
    if (textSize <= 0) return null
    val lastIndex = textSize - 1
    // A percentage only refers to the complete book, never to a partial chunk.
    if (progress > 0f) {
        if (isParsing) return null
        // Several rows can share the same displayed percentage near the end.
        if (savedIndex in 0..lastIndex &&
            readerProgress(savedIndex, lastIndex, reachedEnd = false) == progress
        ) return savedIndex
        return (progress * lastIndex).roundToInt().coerceIn(0, lastIndex)
    }
    if (isParsing && savedIndex > lastIndex) return null
    return savedIndex.coerceIn(0, lastIndex)
}

internal fun readerProgress(index: Int, lastIndex: Int, reachedEnd: Boolean): Float {
    if (lastIndex < 0) return 0f
    if (reachedEnd) return 1f
    if (lastIndex == 0) return 0f
    // Keep the last paragraph below 100% until its bottom is visible.
    return (index.toFloat() / lastIndex).coerceIn(0f, 0.9999f)
}
