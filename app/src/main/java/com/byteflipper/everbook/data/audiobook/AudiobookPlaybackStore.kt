/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.byteflipper.everbook.data.local.data_store.DataStore
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.byteflipper.everbook.domain.library.book.Book
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudiobookPlaybackStore @Inject constructor(
    private val dataStore: DataStore
) {
    // Room owns position and settings. MediaSession only needs the last book ID.
    suspend fun lastBookId(): Int? =
        dataStore.getNullableData(KEY_BOOK_ID)?.takeIf { it >= 0 }

    suspend fun rememberBook(bookId: Int) {
        dataStore.putData(KEY_BOOK_ID, bookId)
    }

    suspend fun isShakeToExtendEnabled(): Boolean {
        return dataStore.getNullableData(KEY_SHAKE_TO_EXTEND) ?: true
    }

    suspend fun setShakeToExtendEnabled(enabled: Boolean) {
        dataStore.putData(KEY_SHAKE_TO_EXTEND, enabled)
    }

    suspend fun isSleepFadeOutEnabled(): Boolean {
        return dataStore.getNullableData(KEY_SLEEP_FADE_OUT) ?: true
    }

    suspend fun setSleepFadeOutEnabled(enabled: Boolean) {
        dataStore.putData(KEY_SLEEP_FADE_OUT, enabled)
    }

    suspend fun isSleepFinishChapterEnabled(): Boolean {
        return dataStore.getNullableData(KEY_SLEEP_FINISH_CHAPTER) ?: false
    }

    suspend fun setSleepFinishChapterEnabled(enabled: Boolean) {
        dataStore.putData(KEY_SLEEP_FINISH_CHAPTER, enabled)
    }

    suspend fun getLastSleepTimerMinutes(): Int {
        return (dataStore.getNullableData(KEY_SLEEP_LAST_MINUTES) ?: 30).coerceIn(1, 120)
    }

    suspend fun setLastSleepTimerMinutes(minutes: Int) {
        dataStore.putData(KEY_SLEEP_LAST_MINUTES, minutes.coerceIn(1, 120))
    }

    suspend fun getPitchSemitones(bookId: Int): Int {
        return (dataStore.getNullableData(intPreferencesKey("audiobook_pitch_$bookId")) ?: 0)
            .coerceIn(-12, 12)
    }

    suspend fun setPitchSemitones(bookId: Int, semitones: Int) {
        dataStore.putData(intPreferencesKey("audiobook_pitch_$bookId"), semitones.coerceIn(-12, 12))
    }

    suspend fun isLinkPitchToSpeed(bookId: Int): Boolean {
        return dataStore.getNullableData(booleanPreferencesKey("audiobook_link_pitch_$bookId")) ?: false
    }

    suspend fun setLinkPitchToSpeed(bookId: Int, linked: Boolean) {
        dataStore.putData(booleanPreferencesKey("audiobook_link_pitch_$bookId"), linked)
    }

    suspend fun steps(): Pair<Int, Int> {
        val prefs = dataStore.preferences.first()
        return (prefs[BACK] ?: 10) to (prefs[FORWARD] ?: 30)
    }

    suspend fun saveSteps(back: Int, forward: Int) = dataStore.editData {
        this[BACK] = back
        this[FORWARD] = forward
    }

    suspend fun defaultSpeed() = dataStore.getNullableData(SPEED) ?: 1f
    suspend fun saveDefaultSpeed(speed: Float) = dataStore.putData(SPEED, speed)
    suspend fun markCustomSpeed(id: Int) = dataStore.putData(booleanPreferencesKey("audio_custom_$id"), true)
    suspend fun speedFor(book: Book): Float {
        val custom = dataStore.getNullableData(booleanPreferencesKey("audio_custom_${book.id}"))
        return if (custom == true || book.audioPlaybackSpeed != 1f) book.audioPlaybackSpeed.coerceIn(.25f, 3f)
        else defaultSpeed()
    }

    suspend fun links(): Map<Int, Int> = dataStore.preferences.first().asMap().mapNotNull { (k, v) ->
        if (!k.name.startsWith("audio_pair_") || v !is Int) return@mapNotNull null
        k.name.removePrefix("audio_pair_").toIntOrNull()?.let { it to v }
    }.toMap()

    suspend fun link(audio: Int, text: Int?) = dataStore.editData {
        val key = intPreferencesKey("audio_pair_$audio")
        if (text == null) remove(key) else {
            asMap().filter { it.key.name.startsWith("audio_pair_") && it.value == text }
                .keys.forEach { remove(intPreferencesKey(it.name)) }
            this[key] = text
        }
    }

    suspend fun root(id: Int) = dataStore.getNullableData(stringPreferencesKey("audio_root_$id"))
    suspend fun saveRoot(id: Int, uri: String) = dataStore.putData(stringPreferencesKey("audio_root_$id"), uri)

    suspend fun forget(ids: Set<Int>) = dataStore.editData {
        if (this[KEY_BOOK_ID] in ids) remove(KEY_BOOK_ID)
        for (id in ids) {
            remove(intPreferencesKey("audiobook_pitch_$id"))
            remove(booleanPreferencesKey("audiobook_link_pitch_$id"))
            remove(booleanPreferencesKey("audio_custom_$id"))
            remove(stringPreferencesKey("audio_root_$id"))
            remove(intPreferencesKey("audio_pair_$id"))
        }
        asMap().filter { (key, value) ->
            (key.name.startsWith("audio_pair_") || key.name.startsWith("external_book_")) &&
                value is Int && value in ids
        }.keys.forEach { remove(intPreferencesKey(it.name)) }
    }

    private fun externalKey(source: String) = intPreferencesKey(
        "external_book_" + java.util.UUID.nameUUIDFromBytes(source.toByteArray())
    )

    suspend fun importedSource(source: String) = dataStore.getNullableData(externalKey(source))

    suspend fun rememberSources(sources: Map<String, Int>) = dataStore.editData {
        sources.forEach { (source, id) -> this[externalKey(source)] = id }
    }

    private companion object {
        val BACK = intPreferencesKey("audio_back")
        val FORWARD = intPreferencesKey("audio_forward")
        val SPEED = floatPreferencesKey("audio_default_speed")
        val KEY_BOOK_ID = intPreferencesKey("audiobook_last_book_id")
        val KEY_SHAKE_TO_EXTEND = booleanPreferencesKey("audiobook_sleep_shake_extend")
        val KEY_SLEEP_FADE_OUT = booleanPreferencesKey("audiobook_sleep_fade_out")
        val KEY_SLEEP_FINISH_CHAPTER = booleanPreferencesKey("audiobook_sleep_finish_chapter")
        val KEY_SLEEP_LAST_MINUTES = intPreferencesKey("audiobook_sleep_last_minutes")
    }
}
