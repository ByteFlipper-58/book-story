/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.compose.runtime.compositionLocalOf

/** Current speakable [ReaderText] index while TTS is active, or null. */
val LocalTtsHighlightReaderIndex = compositionLocalOf<Int?> { null }

/** Active word/phrase character range inside the highlighted paragraph, or null. */
val LocalTtsHighlightCharRange = compositionLocalOf<IntRange?> { null }

/** Double-tap seek callback while a TTS session is active, or null. */
val LocalTtsOnSeekToReaderIndex = compositionLocalOf<((Int) -> Unit)?> { null }

internal val LocalTtsLineCenter = compositionLocalOf<((Float) -> Unit)?> { null }
