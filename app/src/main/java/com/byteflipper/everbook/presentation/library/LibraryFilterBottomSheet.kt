/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.library

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.display.LibraryMediaFilter
import com.byteflipper.everbook.domain.ui.ButtonItem
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ExpressiveSheetDragHandle
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.SheetEdgeFadeScrims
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.sheetEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.components.settings.SegmentedButtonWithTitle
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.library.display.LibraryDisplaySubcategory
import com.byteflipper.everbook.presentation.settings.library.sort.LibrarySortSubcategory
import com.byteflipper.everbook.presentation.settings.library.tabs.LibraryTabsSubcategory
import com.byteflipper.everbook.ui.library.LibraryEvent
import kotlinx.coroutines.launch

private var initialPage = 0

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryFilterBottomSheet(
    mediaFilter: LibraryMediaFilter,
    changeMediaFilter: (LibraryEvent.OnChangeMediaFilter) -> Unit,
    dismissBottomSheet: (LibraryEvent.OnDismissBottomSheet) -> Unit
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
            dismissBottomSheet(LibraryEvent.OnDismissBottomSheet)
        },
        sheetGesturesEnabled = true
    ) {
        LibraryFilterBottomSheetTabRow(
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
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = SettingsSectionHorizontalPadding),
                                    shape = RoundedCornerShape(SettingsCardOuterRadius),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    SegmentedButtonWithTitle(
                                        title = stringResource(id = R.string.library_filter_media_title),
                                        buttons = listOf(
                                            ButtonItem(
                                                id = LibraryMediaFilter.ALL.name,
                                                title = stringResource(id = R.string.all_tab),
                                                textStyle = MaterialTheme.typography.labelLarge,
                                                selected = mediaFilter == LibraryMediaFilter.ALL
                                            ),
                                            ButtonItem(
                                                id = LibraryMediaFilter.EBOOKS.name,
                                                title = stringResource(id = R.string.library_filter_books),
                                                textStyle = MaterialTheme.typography.labelLarge,
                                                selected = mediaFilter == LibraryMediaFilter.EBOOKS
                                            ),
                                            ButtonItem(
                                                id = LibraryMediaFilter.AUDIOBOOKS.name,
                                                title = stringResource(id = R.string.library_filter_audiobooks),
                                                textStyle = MaterialTheme.typography.labelLarge,
                                                selected = mediaFilter == LibraryMediaFilter.AUDIOBOOKS
                                            )
                                        ),
                                        onClick = { item ->
                                            val chosen = LibraryMediaFilter.entries
                                                .firstOrNull { it.name == item.id }
                                                ?: LibraryMediaFilter.ALL
                                            changeMediaFilter(LibraryEvent.OnChangeMediaFilter(chosen))
                                        }
                                    )
                                }
                            }
                            LibrarySortSubcategory(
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
                            LibraryDisplaySubcategory(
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
                            LibraryTabsSubcategory(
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
