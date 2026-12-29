/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.help

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.util.Position
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.constants.provideHelpTips

@Composable
fun HelpLayout(
    paddingValues: PaddingValues,
    listState: LazyListState,
    showBottomScrim: Boolean = true
) {
    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        showBottomScrim = showBottomScrim
    ) {
        LazyColumnWithScrollbar(
            parentModifier = Modifier.fillMaxSize(),
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = adaptiveEdgeToEdgeContentPadding(
                scaffoldPadding = paddingValues,
                top = 16.dp,
                bottom = 16.dp
            )
        ) {
            itemsIndexed(
                provideHelpTips(),
                key = { _, helpTip -> helpTip.title }
            ) { index, helpTip ->
                HelpItem(
                    helpTip = helpTip,
                    position = when (index) {
                        0 -> Position.TOP
                        provideHelpTips().lastIndex -> Position.BOTTOM
                        else -> Position.CENTER
                    }
                )
            }
        }
    }
}