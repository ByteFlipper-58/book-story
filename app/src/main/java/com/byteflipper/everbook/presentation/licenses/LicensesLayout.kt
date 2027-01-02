/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.licenses

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.mikepenz.aboutlibraries.entity.Library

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
                verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
                contentPadding = adaptiveEdgeToEdgeContentPadding(
                    scaffoldPadding = paddingValues,
                    start = SettingsSectionHorizontalPadding,
                    top = 12.dp,
                    end = SettingsSectionHorizontalPadding,
                    bottom = 24.dp
                )
            ) {
                itemsIndexed(
                    items = licenses,
                    key = { _, it -> it.uniqueId }
                ) { index, library ->
                    LicensesItem(
                        library = library,
                        shape = settingsSegmentedShape(
                            index = index,
                            count = licenses.size
                        )
                    ) {
                        navigateToLicenseInfo(library)
                    }
                }
            }
        }
    }
}