/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("FunctionName")

package com.byteflipper.everbook.presentation.settings.reader.tts

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategory
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsAutoScrollOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsEnabledOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsFishApiKeyOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsFishModelOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsHighlightOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsPitchOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsPreferOriginalOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsProviderOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsRateOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsSkipChapterTitlesOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsStopOnTaskRemovalOption
import com.byteflipper.everbook.presentation.settings.reader.tts.components.TtsVoiceIdOption

fun LazyListScope.TtsSubcategory(
    titleColor: @Composable () -> Color = { MaterialTheme.colorScheme.primary },
    title: @Composable () -> String = { stringResource(id = R.string.tts_reader_settings) },
    showTitle: Boolean = true,
    showDivider: Boolean = true
) {
    SettingsSubcategory(
        titleColor = titleColor,
        title = title,
        showTitle = showTitle,
        showDivider = showDivider
    ) {
        item { TtsEnabledOption() }
        item { TtsProviderOption() }
        item { TtsFishApiKeyOption() }
        item { TtsFishModelOption() }
        item { TtsVoiceIdOption() }
        item { TtsRateOption() }
        item { TtsPitchOption() }
        item { TtsAutoScrollOption() }
        item { TtsStopOnTaskRemovalOption() }
        item { TtsHighlightOption() }
        item { TtsPreferOriginalOption() }
        item { TtsSkipChapterTitlesOption() }
    }
}
