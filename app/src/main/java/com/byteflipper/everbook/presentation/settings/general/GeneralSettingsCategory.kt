/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("FunctionName")

package com.byteflipper.everbook.presentation.settings.general

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategory
import com.byteflipper.everbook.presentation.settings.general.components.AppLanguageOption
import com.byteflipper.everbook.presentation.settings.general.components.DoublePressExitOption

fun LazyListScope.GeneralSettingsCategory() {
    SettingsSubcategory(
        titleColor = { MaterialTheme.colorScheme.primary },
        title = { "" },
        showTitle = false,
        showDivider = false
    ) {
        item {
            AppLanguageOption()
        }

        item {
            DoublePressExitOption()
        }
    }
}