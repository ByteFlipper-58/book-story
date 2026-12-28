package com.byteflipper.everbook.data.tts

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.byteflipper.everbook.data.local.data_store.DataStore
import com.byteflipper.everbook.domain.tts.TtsPlaybackSnapshot
import com.byteflipper.everbook.domain.tts.TtsTextSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TtsPlaybackStoreTest {
    private val dataStore = FakeDataStore()
    private val store = TtsPlaybackStoreImpl(dataStore)

    @Test
    fun snapshotRoundTripUsesOneAtomicWrite() = runTest {
        val snapshot = TtsPlaybackSnapshot(7, "Book", 12, 3, true,
            TtsTextSource(42L, "source-key"), 123, 4500L, 3210L, "voice-key", "unit-key")
        store.save(snapshot)
        assertEquals(1, dataStore.writeCount)
        assertEquals(snapshot, store.load())
    }

    @Test fun oldAtomicSnapshotDefaultsToOriginalAndParagraphStart() = runTest {
        dataStore.putData(stringPreferencesKey("tts_playback_snapshot"),
            """{"bookId":7,"bookTitle":"Old","readerTextIndex":12,"unitIndex":3,"wasPlaying":true}""")
        assertEquals(TtsPlaybackSnapshot(7, "Old", 12, 3, true), store.load())
    }

    @Test fun invalidOffsetsAreClampedWithoutLosingSource() = runTest {
        dataStore.putData(stringPreferencesKey("tts_playback_snapshot"),
            """{"bookId":7,"bookTitle":"Old","readerTextIndex":-1,"unitIndex":-2,"wasPlaying":false,"translationId":42,"charOffset":-4,"elapsedBaseMs":-5,"audioPositionMs":-6}""")
        val result = store.load()!!
        assertEquals(42L, result.textSource.translationId)
        assertEquals(0, result.charOffsetInParagraph)
        assertEquals(0L, result.audioPositionMs)
    }

    @Test
    fun readsLegacySnapshotAndClearDoesNotResurrectIt() = runTest {
        dataStore.putData(intPreferencesKey("tts_playback_book_id"), 7)
        dataStore.putData(intPreferencesKey("tts_playback_reader_text_index"), 12)
        assertEquals(7, store.load()?.bookId)
        assertEquals(12, store.load()?.readerTextIndex)
        store.clear()
        assertNull(store.load())
    }

    @Test
    fun corruptSnapshotDoesNotCrashOrRestoreUnrelatedLegacyData() = runTest {
        dataStore.putData(intPreferencesKey("tts_playback_book_id"), 7)
        dataStore.putData(stringPreferencesKey("tts_playback_snapshot"), "{broken")
        assertNull(store.load())
    }

    private class FakeDataStore : DataStore {
        override val preferences = MutableStateFlow<Preferences>(emptyPreferences())
        var writeCount = 0

        override suspend fun <T> getNullableData(key: Preferences.Key<T>): T? = preferences.value[key]
        override suspend fun getAllData(): Set<Preferences.Key<*>> = preferences.value.asMap().keys
        override suspend fun <T> putData(key: Preferences.Key<T>, value: T) {
            editData { this[key] = value }
        }
        override suspend fun editData(change: MutablePreferences.() -> Unit) {
            val next = preferences.value.toMutablePreferences()
            next.change()
            preferences.value = next.toPreferences()
            writeCount++
        }
    }
}
