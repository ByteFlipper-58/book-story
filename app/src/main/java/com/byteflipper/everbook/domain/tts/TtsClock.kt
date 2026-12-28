/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.tts

/** Monotonic clock used to measure playback, independent of Android's UI lifecycle. */
fun interface TtsClock {
    fun elapsedRealtime(): Long
}
