/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ExpressiveSheetDragHandle
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.SheetEdgeFadeScrims
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.sheetEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.settings.browse.display.BrowseDisplaySubcategory
import com.byteflipper.everbook.presentation.settings.browse.filter.BrowseFilterSubcategory
import com.byteflipper.everbook.presentation.settings.browse.sort.BrowseSortSubcategory
import com.byteflipper.everbook.ui.browse.BrowseEvent

private var initialPage = 0

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseFilterBottomSheet(
    dismissBottomSheet: (BrowseEvent.OnDismissBottomSheet) -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage) { 3 }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
    DisposableEffect(Unit) { onDispose { initialPage = pagerState.currentPage } }

    ModalBottomSheet(
        containerColor = sheetContainerColor,
        modifier = Modifier.fillMaxWidth(),
        skipPartiallyExpanded = false,
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Top) },
        dragHandle = {
            ExpressiveSheetDragHandle(
                topPadding = if (compactHeight) 8.dp else 12.dp,
                bottomPadding = if (compactHeight) 4.dp else 8.dp
            )
        },
        onDismissRequest = {
            dismissBottomSheet(BrowseEvent.OnDismissBottomSheet)
        },
        sheetGesturesEnabled = true
    ) {
        BrowseFilterBottomSheetTabRow(
            currentPage = pagerState.currentPage,
            scrollToPage = {
                scope.launch {
                    pagerState.animateScrollToPage(it)
                }
            }
        )

        val listPadding = sheetEdgeToEdgeContentPadding()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
        ) {
            HorizontalPager(
                state = pagerState,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> {
                        LazyColumnWithScrollbar(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = listPadding
                        ) {
                            BrowseFilterSubcategory(
                                showTitle = false,
                                showDivider = false
                            )
                        }
                    }

                    1 -> {
                        LazyColumnWithScrollbar(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = listPadding
                        ) {
                            BrowseSortSubcategory(
                                showTitle = false,
                                showDivider = false
                            )
                        }
                    }

                    2 -> {
                        LazyColumnWithScrollbar(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = listPadding
                        ) {
                            BrowseDisplaySubcategory(
                                showTitle = false,
                                showDivider = false
                            )
                        }
                    }
                }
            }

            SheetEdgeFadeScrims(containerColor = sheetContainerColor)
        }
    }
}