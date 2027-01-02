/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.browse.display.BrowseLayout
import com.byteflipper.everbook.domain.browse.file.GroupedFiles
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius
import java.io.File

private val DefaultBrowseListShape = RoundedCornerShape(SettingsCardOuterRadius)

@Composable
fun BrowseLayout(
    files: List<SelectableFile>,
    pinnedPaths: List<String>,
    layout: BrowseLayout,
    gridSize: Int,
    autoGridSize: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    headerContent: @Composable (header: String, pinned: Boolean, fileCount: Int, isFirst: Boolean) -> Unit,
    itemContent: @Composable (
        file: SelectableFile,
        listShape: RoundedCornerShape,
        bottomSpacing: Dp
    ) -> Unit
) {
    val groupedFiles = remember(files, pinnedPaths) {
        files.groupBy { file ->
            file.data.path.substringBeforeLast(File.separator)
        }.map { (header, groupFiles) ->
            GroupedFiles(
                header = header,
                pinned = pinnedPaths.any { it.lowercase().trim() == header.lowercase().trim() },
                files = groupFiles
            )
        }.sortedByDescending { group ->
            group.pinned
        }
    }

    when (layout) {
        BrowseLayout.LIST -> {
            BrowseListLayout(
                groupedFiles = groupedFiles,
                listState = listState,
                headerContent = headerContent,
                itemContent = itemContent
            )
        }

        BrowseLayout.GRID -> {
            BrowseGridLayout(
                groupedFiles = groupedFiles,
                gridSize = gridSize,
                autoGridSize = autoGridSize,
                gridState = gridState,
                headerContent = headerContent,
                itemContent = { file ->
                    itemContent(file, DefaultBrowseListShape, 0.dp)
                }
            )
        }
    }
}