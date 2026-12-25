package com.byteflipper.everbook.presentation.reader

internal fun annotationOffset(start: Int, length: Int): Int? =
    if (length <= 0) null else start.coerceIn(0, length - 1)
