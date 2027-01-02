/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.constants.provideHelpTips
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape

@Composable
fun HelpLayout(
    paddingValues: PaddingValues,
    listState: LazyListState,
    showBottomScrim: Boolean = true
) {
    val helpTips = remember { provideHelpTips() }

    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        showBottomScrim = showBottomScrim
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
                items = helpTips,
                key = { _, helpTip -> helpTip.title }
            ) { index, helpTip ->
                HelpItem(
                    helpTip = helpTip,
                    shape = settingsSegmentedShape(
                        index = index,
                        count = helpTips.size
                    )
                )
            }
        }
    }
}