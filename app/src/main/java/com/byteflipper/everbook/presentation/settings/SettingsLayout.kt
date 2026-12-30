/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.translation.TranslationFeature
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategory
import com.byteflipper.everbook.ui.settings.PrivacySettingsEntry

@Composable
fun SettingsLayout(
    listState: LazyListState,
    paddingValues: PaddingValues,
    navigateToGeneralSettings: () -> Unit,
    navigateToAppearanceSettings: () -> Unit,
    navigateToReaderSettings: () -> Unit,
    navigateToTtsSettings: () -> Unit,
    navigateToBrowseSettings: () -> Unit,
    navigateToTranslatorSettings: () -> Unit,
    navigateToLibrarySettings: () -> Unit,
    navigateToPrivacySettings: () -> Unit
) {
    EdgeToEdgeContentBox(paddingValues = paddingValues) {
        LazyColumnWithScrollbar(
            parentModifier = Modifier.fillMaxSize(),
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = adaptiveEdgeToEdgeContentPadding(
                scaffoldPadding = paddingValues,
                bottom = 16.dp
            )
        ) {
            SettingsSubcategory(
                titleColor = { MaterialTheme.colorScheme.primary },
                title = { stringResource(id = R.string.settings_section_interface) },
                showTitle = true,
                showDivider = true
            ) {
                item {
                    SettingsLayoutItem(
                        icon = R.drawable.ic_display_settings_rounded_24px,
                        title = stringResource(id = R.string.general_settings),
                        description = stringResource(id = R.string.general_settings_desc),
                        onClick = navigateToGeneralSettings
                    )
                }

                item {
                    SettingsLayoutItem(
                        icon = R.drawable.ic_palette_rounded_24px,
                        title = stringResource(id = R.string.appearance_settings),
                        description = stringResource(id = R.string.appearance_settings_desc),
                        onClick = navigateToAppearanceSettings
                    )
                }
            }

            SettingsSubcategory(
                titleColor = { MaterialTheme.colorScheme.primary },
                title = { stringResource(id = R.string.settings_section_reading) },
                showTitle = true,
                showDivider = true
            ) {
                item {
                    SettingsLayoutItem(
                        icon = R.drawable.ic_local_library_rounded_24px,
                        title = stringResource(id = R.string.library_settings),
                        description = stringResource(id = R.string.library_settings_desc),
                        onClick = navigateToLibrarySettings
                    )
                }

                item {
                    SettingsLayoutItem(
                        icon = R.drawable.ic_menu_book_rounded_24px,
                        title = stringResource(id = R.string.reader_settings),
                        description = stringResource(id = R.string.reader_settings_desc),
                        onClick = navigateToReaderSettings
                    )
                }

                item {
                    SettingsLayoutItem(
                        icon = R.drawable.ic_record_voice_over_rounded_24px,
                        title = stringResource(id = R.string.tts_settings),
                        description = stringResource(id = R.string.tts_settings_desc),
                        onClick = navigateToTtsSettings
                    )
                }

                if (TranslationFeature.INLINE_TRANSLATION_ENABLED) {
                    item {
                        SettingsLayoutItem(
                            icon = R.drawable.ic_language_rounded_24px,
                            title = stringResource(id = R.string.translator_settings),
                            description = stringResource(id = R.string.translator_settings_desc),
                            onClick = navigateToTranslatorSettings
                        )
                    }
                }
            }

            SettingsSubcategory(
                titleColor = { MaterialTheme.colorScheme.primary },
                title = { stringResource(id = R.string.settings_section_files_privacy) },
                showTitle = true,
                showDivider = false
            ) {
                item {
                    SettingsLayoutItem(
                        icon = R.drawable.ic_explore_rounded_24px,
                        title = stringResource(id = R.string.browse_settings),
                        description = stringResource(id = R.string.browse_settings_desc),
                        onClick = navigateToBrowseSettings
                    )
                }

                item {
                    PrivacySettingsEntry(
                        navigateToPrivacySettings = navigateToPrivacySettings
                    )
                }
            }
        }
    }
}
