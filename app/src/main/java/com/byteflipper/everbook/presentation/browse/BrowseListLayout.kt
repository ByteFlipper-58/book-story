/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.browse.file.GroupedFiles
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.constants.providePrimaryScrollbar
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavBottomInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavStartInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingTopBarInset
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseListLayout(
    groupedFiles: List<GroupedFiles>,
    listState: LazyListState,
    headerContent: @Composable (header: String, pinned: Boolean, fileCount: Int, isFirst: Boolean) -> Unit,
    itemContent: @Composable (
        file: SelectableFile,
        shape: RoundedCornerShape,
        bottomSpacing: Dp
    ) -> Unit
) {
    val floatingStartInset = LocalFloatingNavStartInset.current
    val floatingTopInset = LocalFloatingTopBarInset.current
    val floatingBottomInset = LocalFloatingNavBottomInset.current
    LazyColumnWithScrollbar(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SettingsSectionHorizontalPadding + floatingStartInset,
            top = 6.dp + floatingTopInset,
            end = SettingsSectionHorizontalPadding
        ),
        scrollbarSettings = providePrimaryScrollbar(false)
    ) {
        groupedFiles.forEachIndexed { groupIndex, group ->
            item(key = "header:${group.header}") {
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

            itemsIndexed(
                items = group.files,
                key = { _, it -> "${group.header}:${it.data.path}" }
            ) { itemIndex, selectableFile ->
                Box(
                    Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        fadeOutSpec = null
                    )
                ) {
                    itemContent(
                        selectableFile,
                        settingsSegmentedShape(
                            index = itemIndex,
                            count = group.files.size
                        ),
                        if (itemIndex < group.files.lastIndex) SettingsCardGap else 0.dp
                    )
                }
            }
        }

        item(key = "browse_list_bottom_spacer") {
            Spacer(modifier = Modifier.height(88.dp + floatingBottomInset))
        }
    }
}