/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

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
import com.byteflipper.everbook.presentation.settings.appearance.colors.ColorsSubcategory
import com.byteflipper.everbook.presentation.settings.reader.auto_scroll.AutoScrollSubcategory
import com.byteflipper.everbook.presentation.settings.reader.chapters.ChaptersSubcategory
import com.byteflipper.everbook.presentation.settings.reader.font.FontSubcategory
import com.byteflipper.everbook.presentation.settings.reader.images.ImagesSubcategory
import com.byteflipper.everbook.presentation.settings.reader.misc.MiscSubcategory
import com.byteflipper.everbook.presentation.settings.reader.padding.PaddingSubcategory
import com.byteflipper.everbook.presentation.settings.reader.progress.ProgressSubcategory
import com.byteflipper.everbook.presentation.settings.reader.reading_mode.ReadingModeSubcategory
import com.byteflipper.everbook.presentation.settings.reader.reading_speed.ReadingSpeedSubcategory
import com.byteflipper.everbook.presentation.settings.reader.system.SystemSubcategory
import com.byteflipper.everbook.presentation.settings.reader.text.TextSubcategory
import com.byteflipper.everbook.presentation.settings.reader.translator.TranslatorSubcategory
import com.byteflipper.everbook.presentation.settings.reader.tts.TtsSubcategory

private var initialPage = 0

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReaderSettingsBottomSheet(
    fullscreenMode: Boolean,
    menuVisibility: (show: Boolean, fullscreenMode: Boolean) -> Unit,
    dismissBottomSheet: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage) { 3 }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    DisposableEffect(Unit) { onDispose { initialPage = pagerState.currentPage } }

    val sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
    val animatedScrimColor by animateColorAsState(
        targetValue = if (pagerState.currentPage == 2) Color.Transparent
        else BottomSheetDefaults.ScrimColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "ReaderSettingsScrim"
    )

    LaunchedEffect(pagerState.currentPage) {
        menuVisibility(
            pagerState.currentPage != 2,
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
        partialExpandKey = if (pagerState.currentPage == 2) Unit else null,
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
        ReaderSettingsBottomSheetTabRow(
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
                            ReadingModeSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface },
                                showPdfReadingMode = false,
                                showHorizontalGesture = true
                            )
                            PaddingSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            SystemSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            ReadingSpeedSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            AutoScrollSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            TtsSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            MiscSubcategory(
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
                            FontSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            TextSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            ImagesSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            ChaptersSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            ProgressSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface }
                            )
                            TranslatorSubcategory(
                                titleColor = { MaterialTheme.colorScheme.onSurface },
                                showDivider = false
                            )
                        }
                    }

                    2 -> {
                        LazyColumnWithScrollbar(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding
                        ) {
                            ColorsSubcategory(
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
