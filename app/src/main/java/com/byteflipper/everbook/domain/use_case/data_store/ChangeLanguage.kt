/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.use_case.data_store

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.byteflipper.everbook.domain.repository.DataStoreRepository
import com.byteflipper.everbook.presentation.core.constants.DataStoreConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ChangeLanguage internal constructor(
    private val repository: DataStoreRepository,
    private val getCurrentLocales: () -> LocaleListCompat,
    private val setApplicationLocales: (LocaleListCompat) -> Unit
) {
    @Inject
    constructor(repository: DataStoreRepository) : this(
        repository = repository,
        getCurrentLocales = AppCompatDelegate::getApplicationLocales,
        setApplicationLocales = AppCompatDelegate::setApplicationLocales
    )

    suspend fun execute(language: String) {
        // Persist first so any Activity recreation triggered by setApplicationLocales
        // always observes the newly selected language in DataStore.
        repository.putDataToDataStore(
            DataStoreConstants.LANGUAGE,
            language
        )

        val appLocale = LocaleListCompat.forLanguageTags(language)
        withContext(Dispatchers.Main.immediate) {
            val currentLocales = getCurrentLocales()
            if (!currentLocales.toLanguageTags().equals(appLocale.toLanguageTags(), ignoreCase = true)) {
                setApplicationLocales(appLocale)
            }
        }
    }
}