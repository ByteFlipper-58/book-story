/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.byteflipper.everbook.data.local.data_store.DataStore
import com.byteflipper.everbook.domain.tts.TtsPlaybackSnapshot
import com.byteflipper.everbook.domain.tts.TtsPlaybackStore
import com.byteflipper.everbook.domain.tts.TtsTextSource
import com.google.gson.Gson
import com.google.gson.JsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TtsPlaybackStoreImpl @Inject constructor(
    private val dataStore: DataStore
) : TtsPlaybackStore {
    private val gson = Gson()

    override suspend fun save(snapshot: TtsPlaybackSnapshot) {
        // One DataStore transaction, rather than five partially cancellable writes.
        val json = JsonObject().apply {
            addProperty("bookId", snapshot.bookId)
            addProperty("bookTitle", snapshot.bookTitle)
            addProperty("readerTextIndex", snapshot.readerTextIndex)
            addProperty("unitIndex", snapshot.unitIndex)
            addProperty("wasPlaying", snapshot.wasPlaying)
            addProperty("translationId", snapshot.textSource.translationId)
            addProperty("sourceFingerprint", snapshot.textSource.fingerprint)
            addProperty("charOffset", snapshot.charOffsetInParagraph)
            addProperty("elapsedBaseMs", snapshot.elapsedBaseInUnitMs)
            addProperty("audioPositionMs", snapshot.audioPositionMs)
            addProperty("audioConfigKey", snapshot.audioConfigKey)
            addProperty("unitTextKey", snapshot.unitTextKey)
        }
        dataStore.putData(SNAPSHOT, gson.toJson(json))
    }

    override suspend fun load(): TtsPlaybackSnapshot? {
        dataStore.getNullableData(SNAPSHOT)?.let { json ->
            // Explicit JSON keys remain stable across R8-obfuscated release builds.
            return runCatching {
                val obj = gson.fromJson(json, JsonObject::class.java) ?: return@runCatching null
                TtsPlaybackSnapshot(
                    bookId = obj.get("bookId").asInt,
                    bookTitle = obj.get("bookTitle").asString,
                    readerTextIndex = obj.get("readerTextIndex").asInt.coerceAtLeast(0),
                    unitIndex = obj.get("unitIndex").asInt.coerceAtLeast(0),
                    wasPlaying = obj.get("wasPlaying").asBoolean,
                    textSource = TtsTextSource(
                        obj.get("translationId")?.takeUnless { it.isJsonNull }?.asLong,
                        obj.get("sourceFingerprint")?.asString.orEmpty()
                    ),
                    charOffsetInParagraph = obj.get("charOffset")?.asInt?.coerceAtLeast(0) ?: 0,
                    elapsedBaseInUnitMs = obj.get("elapsedBaseMs")?.asLong?.coerceAtLeast(0L) ?: 0L,
                    audioPositionMs = obj.get("audioPositionMs")?.takeUnless { it.isJsonNull }
                        ?.asLong?.coerceAtLeast(0L),
                    audioConfigKey = obj.get("audioConfigKey")?.asString.orEmpty(),
                    unitTextKey = obj.get("unitTextKey")?.asString.orEmpty()
                )
            }
                .getOrNull()?.takeIf { it.bookId >= 0 }
        }
        // Read sessions saved by builds predating the atomic snapshot.
        val bookId = dataStore.getNullableData(BOOK_ID) ?: return null
        if (bookId < 0) return null
        return TtsPlaybackSnapshot(
            bookId = bookId,
            bookTitle = dataStore.getNullableData(BOOK_TITLE).orEmpty(),
            readerTextIndex = dataStore.getNullableData(READER_TEXT_INDEX) ?: 0,
            unitIndex = dataStore.getNullableData(UNIT_INDEX) ?: 0,
            wasPlaying = dataStore.getNullableData(WAS_PLAYING) ?: false
        )
    }

    override suspend fun clear() {
        dataStore.putData(SNAPSHOT, "")
    }

    private companion object {
        val SNAPSHOT = stringPreferencesKey("tts_playback_snapshot")
        val BOOK_ID = intPreferencesKey("tts_playback_book_id")
        val BOOK_TITLE = stringPreferencesKey("tts_playback_book_title")
        val READER_TEXT_INDEX = intPreferencesKey("tts_playback_reader_text_index")
        val UNIT_INDEX = intPreferencesKey("tts_playback_unit_index")
        val WAS_PLAYING = booleanPreferencesKey("tts_playback_was_playing")
    }
}
