/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.browse

import androidx.compose.runtime.Immutable
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.domain.util.Selected

@Immutable
data class SelectableFile(
    val data: CachedFile,
    val selected: Selected,
    val audio: com.byteflipper.everbook.domain.audiobook.AudiobookCandidate? = null
)