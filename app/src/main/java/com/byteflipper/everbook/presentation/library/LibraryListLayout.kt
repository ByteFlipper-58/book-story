/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.library.book.SelectableBook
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
fun LibraryListLayout(
    books: List<SelectableBook>,
    itemContent: @Composable (book: SelectableBook, shape: RoundedCornerShape) -> Unit
) {
    val floatingStartInset = LocalFloatingNavStartInset.current
    val floatingTopInset = LocalFloatingTopBarInset.current
    val floatingBottomInset = LocalFloatingNavBottomInset.current
    LazyColumnWithScrollbar(
        modifier = Modifier.fillMaxSize(),
        scrollbarSettings = providePrimaryScrollbar(false),
        verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
        contentPadding = PaddingValues(
            start = SettingsSectionHorizontalPadding + floatingStartInset,
            top = 10.dp + floatingTopInset,
            end = SettingsSectionHorizontalPadding,
            bottom = 16.dp + floatingBottomInset
        )
    ) {
        itemsIndexed(
            items = books,
            key = { _, it -> it.data.id }
        ) { index, book ->
            Box(
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    fadeOutSpec = null
                )
            ) {
                itemContent(
                    book,
                    settingsSegmentedShape(
                        index = index,
                        count = books.size
                    )
                )
            }
        }
    }
}
