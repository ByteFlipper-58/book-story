/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("FunctionName")

package com.byteflipper.everbook.presentation.settings.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

fun LazyListScope.SettingsSubcategory(
    titleColor: @Composable () -> Color,
    title: @Composable () -> String,
    showTitle: Boolean,
    showDivider: Boolean,
    content: LazyListScope.() -> Unit
) {
    val entries = RecordingSettingsListScope().apply(content).entries

    item {
        if (showTitle) {
            SettingsSectionHeader(
                title = title.invoke(),
                color = titleColor.invoke()
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (entries.isNotEmpty()) {
        item {
            SettingsSegmentedGroup(
                entries = entries,
                lazyItemScope = this,
                modifier = Modifier.padding(horizontal = SettingsSectionHorizontalPadding)
            )
        }
    }

    item {
        Spacer(modifier = Modifier.height(if (showDivider) 4.dp else 12.dp))
    }
}