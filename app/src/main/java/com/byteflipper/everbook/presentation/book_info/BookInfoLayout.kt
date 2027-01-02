/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.core.constants.providePrimaryScrollbar
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@Composable
fun BookInfoLayout(
    book: Book,
    listState: LazyListState,
    paddingValues: PaddingValues,
    showChangeCoverBottomSheet: (BookInfoEvent.OnShowChangeCoverBottomSheet) -> Unit,
    showTitleDialog: (BookInfoEvent.OnShowTitleDialog) -> Unit,
    showAuthorDialog: (BookInfoEvent.OnShowAuthorDialog) -> Unit,
    showDescriptionDialog: (BookInfoEvent.OnShowDescriptionDialog) -> Unit,
    showSeriesDialog: (BookInfoEvent.OnShowSeriesDialog) -> Unit,
    showMetadataSearchBottomSheet: (BookInfoEvent.OnShowMetadataSearchBottomSheet) -> Unit,
    showCategoriesDialog: (BookInfoEvent.OnShowCategoriesDialog) -> Unit,
    showDeleteDialog: (BookInfoEvent.OnShowDeleteDialog) -> Unit,
    navigateToReader: () -> Unit
) {
    val density = LocalDensity.current
    val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = paddingValues)
    val topBarInset = paddingValues.calculateTopPadding()
    val bottomSafePadding = bottomEdgeToEdgeInsets(includeIme = false)
        .asPaddingValues()
        .calculateBottomPadding()
    val scrollFadeRangePx = with(density) { 96.dp.toPx() }
    val topScrimProgress by remember(listState, scrollFadeRangePx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                scrollFadeRangePx <= 0f -> 0f
                else -> (listState.firstVisibleItemScrollOffset / scrollFadeRangePx).coerceIn(0f, 1f)
            }
        }
    }
    var bottomDockHeightPx by remember { mutableIntStateOf(0) }
    val bottomListPadding = if (bottomDockHeightPx > 0) {
        with(density) { bottomDockHeightPx.toDp() } + 14.dp
    } else {
        96.dp + bottomSafePadding
    }
    val sectionPaddingModifier = Modifier.padding(start = edgeStart, end = edgeEnd)
    val surfaceColor = MaterialTheme.colorScheme.surface

    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        showTopScrim = false,
        showBottomScrim = false
    ) {
        LazyColumnWithScrollbar(
            parentModifier = Modifier.fillMaxSize(),
            modifier = Modifier.fillMaxSize(),
            state = listState,
            scrollbarSettings = providePrimaryScrollbar(false),
            contentPadding = PaddingValues(bottom = bottomListPadding)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (book.coverImage != null) {
                        BookInfoLayoutBackground(
                            height = topBarInset + 260.dp,
                            image = book.coverImage
                        )
                    }

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(sectionPaddingModifier)
                    ) {
                        Spacer(modifier = Modifier.height(topBarInset + 12.dp))
                        BookInfoLayoutInfo(
                            book = book,
                            showTitleDialog = showTitleDialog,
                            showAuthorDialog = showAuthorDialog,
                            showSeriesDialog = showSeriesDialog,
                            showChangeCoverBottomSheet = showChangeCoverBottomSheet
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                Box(modifier = Modifier.fillMaxWidth().then(sectionPaddingModifier)) {
                    BookInfoLayoutActions(
                        showCategoriesDialog = showCategoriesDialog,
                        showMetadataSearchBottomSheet = showMetadataSearchBottomSheet,
                        showDeleteDialog = showDeleteDialog
                    )
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                Box(modifier = Modifier.fillMaxWidth().then(sectionPaddingModifier)) {
                    BookInfoLayoutDescription(
                        book = book,
                        showDescriptionDialog = showDescriptionDialog
                    )
                }
            }
        }

        if (topBarInset > 0.dp && topScrimProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topBarInset + 28.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to surfaceColor.copy(alpha = 0.90f * topScrimProgress),
                            0.42f to surfaceColor.copy(alpha = 0.54f * topScrimProgress),
                            0.76f to surfaceColor.copy(alpha = 0.16f * topScrimProgress),
                            1f to Color.Transparent
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.32f to surfaceColor.copy(alpha = 0.86f),
                        0.68f to surfaceColor.copy(alpha = 0.98f),
                        1f to surfaceColor
                    )
                )
                .onSizeChanged { bottomDockHeightPx = it.height }
                .then(sectionPaddingModifier)
                .padding(top = 22.dp, bottom = 14.dp + bottomSafePadding)
        ) {
            BookInfoLayoutButton(
                book = book,
                navigateToReader = navigateToReader
            )
        }
    }
}
