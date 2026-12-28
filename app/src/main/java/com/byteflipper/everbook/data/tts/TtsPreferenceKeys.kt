package com.byteflipper.everbook.data.tts

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** Existing on-disk names are retained; storage details do not belong to presentation. */
object TtsPreferenceKeys {
    val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
    val TTS_PROVIDER = stringPreferencesKey("tts_provider")
    val TTS_LOCALE = stringPreferencesKey("tts_locale")
    val TTS_VOICE_ID = stringPreferencesKey("tts_voice_id")
    val TTS_RATE = doublePreferencesKey("tts_rate")
    val TTS_PITCH = doublePreferencesKey("tts_pitch")
    val TTS_LINK_PITCH_TO_SPEED = booleanPreferencesKey("tts_link_pitch_to_speed")
    val TTS_SEEK_BACK_SECONDS = androidx.datastore.preferences.core.intPreferencesKey("tts_seek_back_seconds")
    val TTS_SEEK_FORWARD_SECONDS = androidx.datastore.preferences.core.intPreferencesKey("tts_seek_forward_seconds")
    val TTS_PREFER_ORIGINAL = booleanPreferencesKey("tts_prefer_original")
    val TTS_AUTO_SCROLL = booleanPreferencesKey("tts_auto_scroll")
    val TTS_STOP_ON_TASK_REMOVAL = booleanPreferencesKey("tts_stop_on_task_removal")
    val TTS_HIGHLIGHT = booleanPreferencesKey("tts_highlight")
    val TTS_SKIP_CHAPTER_TITLES = booleanPreferencesKey("tts_skip_chapter_titles")
    val TTS_FISH_API_KEY = stringPreferencesKey("tts_fish_api_key")
    val TTS_FISH_MODEL = stringPreferencesKey("tts_fish_model")
}
