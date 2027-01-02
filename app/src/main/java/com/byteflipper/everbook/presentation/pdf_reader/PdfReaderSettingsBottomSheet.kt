/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.pdf_reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ExpressiveSheetDragHandle
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.SheetEdgeFadeScrims
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.sheetEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.settings.reader.pdf.PdfColorsSubcategory
import com.byteflipper.everbook.presentation.settings.reader.pdf.PdfDisplaySubcategory
import com.byteflipper.everbook.presentation.settings.reader.pdf.PdfPaddingSubcategory
import com.byteflipper.everbook.presentation.settings.reader.pdf.PdfSystemSubcategory

private var pdfSettingsInitialPage = 0

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PdfReaderSettingsBottomSheet(
    fullscreenMode: Boolean,
    menuVisibility: (show: Boolean, fullscreenMode: Boolean) -> Unit,
    dismissBottomSheet: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pdfSettingsInitialPage.coerceIn(0, 1)) { 2 }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    DisposableEffect(Unit) { onDispose { pdfSettingsInitialPage = pagerState.currentPage } }

    val sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
    val animatedScrimColor by animateColorAsState(
        targetValue = if (pagerState.currentPage == 1) Color.Transparent
        else BottomSheetDefaults.ScrimColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "PdfReaderSettingsScrim"
    )

    LaunchedEffect(pagerState.currentPage) {
        menuVisibility(
            pagerState.currentPage != 1,
            fullscreenMode
        )
    }

    ModalBottomSheet(
        scrimColor = animatedScrimColor,
        containerColor = sheetContainerColor,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        skipPartiallyExpanded = false,
        partialExpandKey = if (pagerState.currentPage == 1) Unit else null,
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Top) },
        dragHandle = {
            ExpressiveSheetDragHandle(
                topPadding = if (compactHeight) 8.dp else 12.dp,
                bottomPadding = if (compactHeight) 4.dp else 8.dp
            )
        },
        onDismissRequest = {
            dismissBottomSheet()
        },
        sheetGesturesEnabled = true
    ) {
        PdfReaderSettingsBottomSheetTabRow(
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
                .weight(1f)
                .fillMaxWidth()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> {
                        LazyColumnWithScrollbar(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding
                        ) {
                            PdfDisplaySubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            PdfPaddingSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            PdfSystemSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface },
                                showDivider = false
                            )
                        }
                    }

                    1 -> {
                        LazyColumnWithScrollbar(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding
                        ) {
                            PdfColorsSubcategory(
                                showTitle = false,
                                showDivider = false,
                                backgroundColor = { MaterialTheme.colorScheme.surfaceContainer }
                            )
                        }
                    }
                }
            }

            SheetEdgeFadeScrims(containerColor = sheetContainerColor)
        }
    }
}
