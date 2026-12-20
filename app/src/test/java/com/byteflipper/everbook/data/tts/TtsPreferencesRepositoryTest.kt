package com.byteflipper.everbook.data.tts

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.byteflipper.everbook.data.local.data_store.DataStore
import com.byteflipper.everbook.domain.tts.TtsProviderId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TtsPreferencesRepositoryTest {
    private val data = object : DataStore {
        override val preferences = MutableStateFlow<Preferences>(emptyPreferences())
        var edits = 0
        override suspend fun editData(change: MutablePreferences.() -> Unit) {
            val next = preferences.value.toMutablePreferences()
            next.change()
            edits++
            preferences.value = next.toPreferences()
        }
        override suspend fun <T> getNullableData(key: Preferences.Key<T>): T? = preferences.value[key]
        override suspend fun getAllData() = preferences.value.asMap().keys
        override suspend fun <T> putData(key: Preferences.Key<T>, value: T) = editData { this[key] = value }
    }
    private val repository = TtsPreferencesRepositoryImpl(data)

    @Test fun providerAndVoiceResetUseSingleTransaction() = runTest {
        repository.update { copy(voiceId = "system_voice") }
        val before = data.edits
        repository.update { withProvider(TtsProviderId.FISH_AUDIO) }
        assertEquals(before + 1, data.edits)
        assertEquals("", repository.get().voiceId)
        assertEquals(TtsProviderId.FISH_AUDIO, repository.get().provider)
    }

    @Test fun stopOnTaskRemovalPersistsAcrossRepositoryRecreation() = runTest {
        assertEquals(false, repository.get().stopOnTaskRemoval)
        repository.update { copy(stopOnTaskRemoval = true) }
        repository.update { copy(rate = 1.5f) }
        assertEquals(true, TtsPreferencesRepositoryImpl(data).get().stopOnTaskRemoval)
    }

    @Test fun independentChangesDoNotOverwriteOneAnother() = runTest {
        repository.update { copy(rate = 1.5f) }
        repository.update { copy(voiceId = "new_voice") }
        assertEquals(1.5f, repository.get().rate, 0f)
        assertEquals("new_voice", repository.get().voiceId)
    }

    @Test fun unsupportedCloudSpeedIsClampedAtEngineBoundary() = runTest {
        repository.update { withProvider(TtsProviderId.FISH_AUDIO).copy(rate = 2.5f) }
        assertEquals(2f, repository.get().engineConfig().rate, 0f)
    }

    @Test fun seekStepsPersistAcrossRepositoryRecreation() = runTest {
        assertEquals(10, repository.get().seekBackSeconds)
        assertEquals(30, repository.get().seekForwardSeconds)
        repository.update { copy(seekBackSeconds = 5, seekForwardSeconds = 15) }
        val reloaded = TtsPreferencesRepositoryImpl(data).get()
        assertEquals(5, reloaded.seekBackSeconds)
        assertEquals(15, reloaded.seekForwardSeconds)
    }
}
