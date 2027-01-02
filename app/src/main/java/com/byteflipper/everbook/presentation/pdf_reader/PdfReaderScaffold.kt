/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.pdf_reader

import android.annotation.SuppressLint
import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.distribution.ReaderInlineContentPlacement
import com.byteflipper.everbook.domain.distribution.ReaderInlineViewFactory
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.PdfPageDisplayMode
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.ui.pdf_reader.PdfReaderEvent
import com.byteflipper.everbook.ui.pdf_reader.PdfReaderModel

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun PdfReaderScaffold(
    book: Book,
    pageCount: Int,
    listState: LazyListState,
    isLoading: Boolean,
    showMenu: Boolean,
    zoom: Float,
    zoomPageIndex: Int,
    zoomSessionId: Long,
    contentPadding: PaddingValues,
    bottomBarPadding: Dp,
    backgroundColor: Color,
    pageDisplayMode: PdfPageDisplayMode,
    showZoomControls: Boolean,
    pinchZoom: Boolean,
    fullscreenMode: Boolean,
    inlineContentPlacements: List<ReaderInlineContentPlacement>,
    createInlineContentView: ReaderInlineViewFactory,
    renderPage: suspend (pageIndex: Int, targetWidth: Int) -> Bitmap?,
    menuVisibility: (PdfReaderEvent.OnMenuVisibility) -> Unit,
    scrollToPage: (PdfReaderEvent.OnScrollToPage) -> Unit,
    changeZoom: (PdfReaderEvent.OnChangeZoom) -> Unit,
    showPdfReadingModeBottomSheet: (PdfReaderEvent.OnShowPdfReadingModeBottomSheet) -> Unit,
    showSettingsBottomSheet: (PdfReaderEvent.OnShowSettingsBottomSheet) -> Unit,
    leave: (PdfReaderEvent.OnLeave) -> Unit,
    navigateToBookInfo: () -> Unit,
    navigateBack: () -> Unit
) {
    val density = LocalDensity.current
    var topBarHeightPx by remember(book.id) { mutableIntStateOf(0) }
    var bottomBarHeightPx by remember(book.id) { mutableIntStateOf(0) }
    val topBarHeight = with(density) { topBarHeightPx.toDp() }
    val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = backgroundColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged {
                        if (it.height > 0) topBarHeightPx = it.height
                    }
            ) {
                AnimatedVisibility(
                    visible = showMenu,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut()
                ) {
                    PdfReaderTopBar(
                        book = book,
                        showPdfReadingModeBottomSheet = showPdfReadingModeBottomSheet,
                        leave = leave,
                        navigateBack = navigateBack,
                        navigateToBookInfo = navigateToBookInfo
                    )
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged {
                        if (it.height > 0) bottomBarHeightPx = it.height
                    }
            ) {
                AnimatedVisibility(
                    modifier = Modifier.fillMaxWidth(),
                    visible = showMenu,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    PdfReaderBottomBar(
                        pageIndex = listState.firstVisibleItemIndex,
                        pageCount = pageCount,
                        zoom = if (zoomPageIndex == listState.firstVisibleItemIndex) {
                            zoom
                        } else PdfReaderModel.MIN_ZOOM,
                        bottomBarPadding = bottomBarPadding,
                        showZoomControls = showZoomControls,
                        scrollToPage = scrollToPage,
                        changeZoom = changeZoom,
                        showSettingsBottomSheet = showSettingsBottomSheet
                    )
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isLoading) {
                PdfReaderLoadingPlaceholder(backgroundColor = backgroundColor)
            } else {
                PdfReaderLayout(
                    pageCount = pageCount,
                    listState = listState,
                    showMenu = showMenu,
                    zoom = zoom,
                    zoomPageIndex = zoomPageIndex,
                    zoomSessionId = zoomSessionId,
                    contentPadding = contentPadding,
                    backgroundColor = backgroundColor,
                    pageDisplayMode = pageDisplayMode,
                    pinchZoom = pinchZoom,
                    fullscreenMode = fullscreenMode,
                    inlineContentPlacements = inlineContentPlacements,
                    createInlineContentView = createInlineContentView,
                    renderPage = renderPage,
                    changeZoom = changeZoom,
                    menuVisibility = menuVisibility
                )

                PdfReaderTopEdgeScrim(
                    scrimColor = backgroundColor,
                    topBarHeight = topBarHeight,
                    contentTopInset = contentPadding.calculateTopPadding(),
                    showMenu = showMenu,
                    pageDisplayMode = pageDisplayMode,
                    fullscreenMode = fullscreenMode
                )
                PdfReaderBottomEdgeScrim(
                    scrimColor = backgroundColor,
                    bottomBarHeight = bottomBarHeight,
                    contentBottomInset = contentPadding.calculateBottomPadding(),
                    showMenu = showMenu,
                    pageDisplayMode = pageDisplayMode,
                    fullscreenMode = fullscreenMode
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxScope.PdfReaderTopEdgeScrim(
    scrimColor: Color,
    topBarHeight: Dp,
    contentTopInset: Dp,
    showMenu: Boolean,
    pageDisplayMode: PdfPageDisplayMode,
    fullscreenMode: Boolean
) {
    val topSystemInset = WindowInsets.statusBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
        .asPaddingValues()
        .calculateTopPadding()

    val targetHeight = when {
        showMenu -> maxOf(topBarHeight + 14.dp, topSystemInset + 64.dp)
        pageDisplayMode == PdfPageDisplayMode.PAGED -> 0.dp
        !fullscreenMode -> maxOf(topSystemInset + 16.dp, 28.dp)
        contentTopInset > 0.dp -> contentTopInset + 14.dp
        else -> 18.dp
    }
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "PdfReaderTopEdgeScrimHeight"
    )
    if (animatedHeight <= 1.dp) return

    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(animatedHeight)
            .background(
                Brush.verticalGradient(
                    0f to scrimColor.copy(alpha = 0.88f),
                    0.48f to scrimColor.copy(alpha = 0.50f),
                    0.80f to scrimColor.copy(alpha = 0.14f),
                    1f to Color.Transparent
                )
            )
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxScope.PdfReaderBottomEdgeScrim(
    scrimColor: Color,
    bottomBarHeight: Dp,
    contentBottomInset: Dp,
    showMenu: Boolean,
    pageDisplayMode: PdfPageDisplayMode,
    fullscreenMode: Boolean
) {
    val navBarBottom = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
        .asPaddingValues()
        .calculateBottomPadding()

    val targetHeight = when {
        showMenu -> maxOf(bottomBarHeight + 10.dp, navBarBottom + 100.dp)
        pageDisplayMode == PdfPageDisplayMode.PAGED -> 0.dp
        !fullscreenMode -> maxOf(navBarBottom + 16.dp, 28.dp)
        contentBottomInset > 0.dp -> contentBottomInset + 14.dp
        else -> 18.dp
    }
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "PdfReaderBottomEdgeScrimHeight"
    )
    if (animatedHeight <= 1.dp) return

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(animatedHeight)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.26f to scrimColor.copy(alpha = 0.12f),
                    0.62f to scrimColor.copy(alpha = 0.48f),
                    1f to scrimColor.copy(alpha = 0.88f)
                )
            )
    )
}
