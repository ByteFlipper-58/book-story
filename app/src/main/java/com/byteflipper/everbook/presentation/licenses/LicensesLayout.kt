/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.licenses

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.entity.Library
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding

@Composable
fun LicensesLayout(
    licenses: List<Library>,
    paddingValues: PaddingValues,
    listState: LazyListState,
    navigateToLicenseInfo: (Library) -> Unit
) {
    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        showBottomScrim = licenses.isNotEmpty()
    ) {
        AnimatedVisibility(
            visible = licenses.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LazyColumnWithScrollbar(
                parentModifier = Modifier.fillMaxSize(),
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = adaptiveEdgeToEdgeContentPadding(
                    scaffoldPadding = paddingValues,
                    top = 12.dp,
                    bottom = 12.dp
                )
            ) {
                items(
                    licenses,
                    key = { it.uniqueId }
                ) { library ->
                    LicensesItem(library = library) {
                        navigateToLicenseInfo(library)
                    }
                }
            }
        }
    }
}