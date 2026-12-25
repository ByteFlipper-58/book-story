package com.byteflipper.everbook.presentation.reader

internal fun autoScrollDistance(speedPx: Float, frameMs: Long, elapsedMs: Long): Float {
    val ramp = (elapsedMs / 1000f).coerceIn(0f, 1f)
    return speedPx * frameMs.coerceIn(0L, 50L) / 1000f * ramp
}

internal fun spokenFocusOffset(size: Int, viewport: Float, lineCenter: Float?, fraction: Float): Float {
    if (size <= viewport * 0.42f) return size * 0.38f
    if (lineCenter != null) return lineCenter.coerceIn(0f, size.toFloat())
    return (size * fraction.coerceIn(0f, 1f) + viewport * 0.10f).coerceAtMost(size.toFloat())
}
