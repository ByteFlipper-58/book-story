/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.browse.file.GroupedFiles
import com.byteflipper.everbook.presentation.core.components.common.LazyVerticalGridWithScrollbar
import com.byteflipper.everbook.presentation.core.constants.providePrimaryScrollbar
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavBottomInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavStartInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingTopBarInset
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseGridLayout(
    groupedFiles: List<GroupedFiles>,
    gridSize: Int,
    autoGridSize: Boolean,
    gridState: LazyGridState,
    headerContent: @Composable (header: String, pinned: Boolean, fileCount: Int, isFirst: Boolean) -> Unit,
    itemContent: @Composable (file: SelectableFile) -> Unit
) {
    val floatingStartInset = LocalFloatingNavStartInset.current
    val floatingTopInset = LocalFloatingTopBarInset.current
    val floatingBottomInset = LocalFloatingNavBottomInset.current
    LazyVerticalGridWithScrollbar(
        columns = if (autoGridSize) GridCells.Adaptive(156.dp)
        else GridCells.Fixed(gridSize.coerceAtLeast(1)),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(
            start = SettingsSectionHorizontalPadding + floatingStartInset,
            top = 6.dp + floatingTopInset,
            end = SettingsSectionHorizontalPadding
        ),
        scrollbarSettings = providePrimaryScrollbar(false)
    ) {
        groupedFiles.forEachIndexed { groupIndex, group ->
            item(
                key = "header:${group.header}",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                Box(
                    Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        fadeOutSpec = null
                    )
                ) {
                    headerContent(group.header, group.pinned, group.files.size, groupIndex == 0)
                }
            }

            items(
                items = group.files,
                key = { "${group.header}:${it.data.path}" }
            ) { selectableFile ->
                Box(
                    Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        fadeOutSpec = null
                    )
                ) {
                    itemContent(selectableFile)
                }
            }
        }

        item(
            key = "browse_grid_bottom_spacer",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            Spacer(modifier = Modifier.height(88.dp + floatingBottomInset))
        }
    }
}