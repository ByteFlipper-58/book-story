/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.credits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.constants.provideCredits
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.byteflipper.everbook.ui.about.AboutEvent

@Composable
fun CreditsLayout(
    paddingValues: PaddingValues,
    listState: LazyListState,
    navigateToBrowserPage: (AboutEvent.OnNavigateToBrowserPage) -> Unit
) {
    val context = LocalContext.current
    val credits = remember { provideCredits() }

    EdgeToEdgeContentBox(paddingValues = paddingValues) {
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
                items = credits,
                key = { _, it -> it.name }
            ) { index, credit ->
                CreditItem(
                    credit = credit,
                    shape = settingsSegmentedShape(
                        index = index,
                        count = credits.size
                    )
                ) {
                    credit.website?.let { website ->
                        navigateToBrowserPage(
                            AboutEvent.OnNavigateToBrowserPage(
                                page = website,
                                context = context
                            )
                        )
                    }
                }
            }
        }
    }
}