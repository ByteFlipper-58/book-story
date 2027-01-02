/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.browse.display.BrowseLayout
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BrowseDefaultListShape = RoundedCornerShape(SettingsCardOuterRadius)

@Composable
fun BrowseItem(
    modifier: Modifier = Modifier,
    layout: BrowseLayout,
    listShape: RoundedCornerShape = BrowseDefaultListShape,
    bottomSpacing: Dp = 0.dp,
    file: SelectableFile,
    hasSelectedItems: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    when (layout) {
        BrowseLayout.LIST -> {
            BrowseListItem(
                modifier = modifier,
                file = file,
                shape = listShape,
                bottomSpacing = bottomSpacing,
                hasSelectedItems = hasSelectedItems,
                onClick = onClick,
                onLongClick = onLongClick
            )
        }

        BrowseLayout.GRID -> {
            BrowseGridItem(
                modifier = modifier,
                file = file,
                hasSelectedItems = hasSelectedItems,
                onClick = onClick,
                onLongClick = onLongClick
            )
        }
    }
}

internal fun formatBrowseFileSize(sizeBytes: Long, compact: Boolean): String {
    if (sizeBytes <= 0L) return "0 KB"
    val kb = sizeBytes.toDouble() / 1024.0
    val mb = kb / 1024.0
    return if (compact) {
        if (mb >= 1.0) "%.0f MB".format(mb) else "%.0f KB".format(kb)
    } else {
        if (mb >= 1.0) "%.2f MB".format(mb) else "%.2f KB".format(kb)
    }
}

internal fun formatBrowseModifiedDate(lastModified: Long, includeTime: Boolean): String {
    val pattern = if (includeTime) "HH:mm dd MMM yyyy" else "dd MMM yyyy"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(lastModified))
}

internal fun extractBrowseFormatLabel(file: SelectableFile): String? {
    if (file.data.isDirectory) return null
    val ext = file.data.name.substringAfterLast('.', "").trim()
    return ext.takeIf { it.isNotEmpty() && it.length <= 5 && ext != file.data.name }?.uppercase(Locale.ROOT)
}