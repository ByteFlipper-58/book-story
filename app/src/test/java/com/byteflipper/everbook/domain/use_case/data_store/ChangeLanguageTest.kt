/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.use_case.data_store

import android.app.Application
import androidx.core.os.LocaleListCompat
import androidx.datastore.preferences.core.Preferences
import com.byteflipper.everbook.domain.repository.DataStoreRepository
import com.byteflipper.everbook.presentation.core.constants.DataStoreConstants
import com.byteflipper.everbook.ui.main.MainState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChangeLanguageTest {

    private class RecordingDataStoreRepository(
        private val events: MutableList<String>
    ) : DataStoreRepository {
        val values = mutableMapOf<String, Any>()

        override suspend fun <T> putDataToDataStore(key: Preferences.Key<T>, value: T) {
            values[key.name] = value as Any
            events += "persist:${key.name}=$value"
        }

        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> getNullableDataFromDataStore(key: Preferences.Key<T>): T? {
            return values[key.name] as? T
        }

        override suspend fun getAllSettings(): MainState = MainState.initialize(values)
    }

    @Test
    fun persistsLanguageBeforeApplyingApplicationLocales() = runTest {
        val events = mutableListOf<String>()
        val repository = RecordingDataStoreRepository(events)
        var current = LocaleListCompat.forLanguageTags("ru")

        val useCase = ChangeLanguage(
            repository = repository,
            getCurrentLocales = { current },
            setApplicationLocales = { locales ->
                events += "apply:${locales.toLanguageTags()}"
                current = locales
            }
        )

        useCase.execute("en")

        assertEquals(
            listOf(
                "persist:${DataStoreConstants.LANGUAGE.name}=en",
                "apply:en"
            ),
            events
        )
        assertEquals("en", repository.values[DataStoreConstants.LANGUAGE.name])
    }

    @Test
    fun skipsRedundantLocaleApplicationWhenAlreadyActive() = runTest {
        val events = mutableListOf<String>()
        val repository = RecordingDataStoreRepository(events)
        val current = LocaleListCompat.forLanguageTags("ru")

        val useCase = ChangeLanguage(
            repository = repository,
            getCurrentLocales = { current },
            setApplicationLocales = { locales ->
                events += "apply:${locales.toLanguageTags()}"
            }
        )

        useCase.execute("ru")

        assertEquals(
            listOf("persist:${DataStoreConstants.LANGUAGE.name}=ru"),
            events
        )
    }
}
