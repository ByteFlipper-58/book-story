/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.browse

import com.byteflipper.everbook.data.parser.audiobook.AudiobookFolderRules

internal data class TrackEdges(val top: Boolean, val bottom: Boolean)

internal data class AudioTrackRow(
    val path: String,
    val disc: String?,
    val discSize: Int,
    val edges: TrackEdges,
) {
    val key = "track:$path"
}

// Keep consecutive runs separate: grouping by folder would undo manual reordering.
internal fun audioTrackLayout(root: String?, paths: List<String>): List<AudioTrackRow> {
    val prefix = root?.replace('\\', '/')?.trimEnd('/')?.plus("/")
    val folders =
        paths.map { path ->
            val normalized = path.replace('\\', '/')
            if (prefix == null || !normalized.startsWith(prefix)) null
            else
                normalized
                    .removePrefix(prefix)
                    .substringBefore('/', "")
                    .takeIf(AudiobookFolderRules::isDiscSubfolderName)
        }
    return paths.mapIndexed { index, path ->
        val disc = folders[index]
        val first = index == 0 || folders[index - 1] != disc
        val last = index == folders.lastIndex || folders[index + 1] != disc
        var count = 0
        if (first && disc != null) {
            while (folders.getOrNull(index + count) == disc) count++
        }
        AudioTrackRow(path, disc, count, TrackEdges(first && disc == null, last))
    }
}

internal fun <T> List<T>.moveTrack(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
