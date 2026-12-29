/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.core.constants.providePrimaryScrollbar
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    showMoveDialog: (BookInfoEvent.OnShowMoveDialog) -> Unit,
    showCategoriesDialog: (BookInfoEvent.OnShowCategoriesDialog) -> Unit,
    showDeleteDialog: (BookInfoEvent.OnShowDeleteDialog) -> Unit,
    navigateToReader: () -> Unit
) {
    val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = paddingValues)
    val bottomSafePadding = bottomEdgeToEdgeInsets(includeIme = true)
        .asPaddingValues()
        .calculateBottomPadding()
    val topScrimAlpha by animateFloatAsState(
        targetValue = if (listState.canScrollBackward) 1f else 0.35f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "BookInfoTopScrimAlpha"
    )
    val sectionPaddingModifier = Modifier.padding(start = edgeStart, end = edgeEnd)

    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        topScrimAlpha = topScrimAlpha
    ) {
        LazyColumnWithScrollbar(
            parentModifier = Modifier.fillMaxSize(),
            modifier = Modifier.fillMaxSize(),
            state = listState,
            scrollbarSettings = providePrimaryScrollbar(false),
            contentPadding = PaddingValues(bottom = 20.dp + bottomSafePadding)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (book.coverImage != null) {
                        BookInfoLayoutBackground(
                            height = paddingValues.calculateTopPadding() + 232.dp,
                            image = book.coverImage
                        )
                    }

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(sectionPaddingModifier)
                    ) {
                        Spacer(modifier = Modifier.height(paddingValues.calculateTopPadding() + 12.dp))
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
                        showMoveDialog = showMoveDialog,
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

            item {
                Spacer(Modifier.height(18.dp))
                Box(modifier = Modifier.fillMaxWidth().then(sectionPaddingModifier)) {
                    BookInfoLayoutButton(
                        book = book,
                        navigateToReader = navigateToReader
                    )
                }
            }
        }
    }
}
