package com.byteflipper.everbook.data.tts

import androidx.datastore.preferences.core.Preferences
import com.byteflipper.everbook.data.local.data_store.DataStore
import com.byteflipper.everbook.domain.tts.TtsPreferences
import com.byteflipper.everbook.domain.tts.TtsPreferencesRepository
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_ENABLED
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_PROVIDER
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_LOCALE
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_VOICE_ID
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_RATE
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_PITCH
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_LINK_PITCH_TO_SPEED
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_SEEK_BACK_SECONDS
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_SEEK_FORWARD_SECONDS
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_PREFER_ORIGINAL
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_AUTO_SCROLL
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_STOP_ON_TASK_REMOVAL
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_HIGHLIGHT
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_SKIP_CHAPTER_TITLES
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_FISH_API_KEY
import com.byteflipper.everbook.data.tts.TtsPreferenceKeys.TTS_FISH_MODEL
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TtsPreferencesRepositoryImpl @Inject constructor(
    private val store: DataStore
) : TtsPreferencesRepository {
    override val changes = store.preferences.map(::decode).distinctUntilChanged()
    override suspend fun get(): TtsPreferences = changes.first()

    override suspend fun update(change: TtsPreferences.() -> TtsPreferences) {
        store.editData {
            val next = decode(this).change()
            this[TTS_ENABLED] = next.enabled
            this[TTS_PROVIDER] = next.provider.name
            this[TTS_LOCALE] = next.locale
            this[TTS_VOICE_ID] = next.voiceId
            this[TTS_RATE] = next.rate.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.5f)?.toDouble() ?: 1.0
            this[TTS_PITCH] = next.pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2f)?.toDouble() ?: 1.0
            this[TTS_LINK_PITCH_TO_SPEED] = next.linkPitchToSpeed
            this[TTS_SEEK_BACK_SECONDS] = next.seekBackSeconds.coerceIn(3, 60)
            this[TTS_SEEK_FORWARD_SECONDS] = next.seekForwardSeconds.coerceIn(3, 60)
            this[TTS_PREFER_ORIGINAL] = next.preferOriginal
            this[TTS_AUTO_SCROLL] = next.autoScroll
            this[TTS_STOP_ON_TASK_REMOVAL] = next.stopOnTaskRemoval
            this[TTS_HIGHLIGHT] = next.highlight
            this[TTS_SKIP_CHAPTER_TITLES] = next.skipChapterTitles
            this[TTS_FISH_API_KEY] = next.fishApiKey.trim()
            this[TTS_FISH_MODEL] = next.fishModel.ifBlank { TtsPreferences.DEFAULT_FISH_MODEL }
        }
    }

    private fun decode(value: Preferences) = TtsPreferences(
        enabled = value[TTS_ENABLED] ?: true,
        provider = com.byteflipper.everbook.domain.tts.TtsProviderId.entries.firstOrNull {
            it.name.equals(value[TTS_PROVIDER], ignoreCase = true)
        } ?: com.byteflipper.everbook.domain.tts.TtsProviderId.SYSTEM,
        locale = value[TTS_LOCALE].orEmpty(),
        voiceId = value[TTS_VOICE_ID].orEmpty(),
        rate = value[TTS_RATE]?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.5f) ?: 1f,
        pitch = value[TTS_PITCH]?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(0.5f, 2f) ?: 1f,
        linkPitchToSpeed = value[TTS_LINK_PITCH_TO_SPEED] ?: false,
        seekBackSeconds = (value[TTS_SEEK_BACK_SECONDS] ?: 10).coerceIn(3, 60),
        seekForwardSeconds = (value[TTS_SEEK_FORWARD_SECONDS] ?: 30).coerceIn(3, 60),
        preferOriginal = value[TTS_PREFER_ORIGINAL] ?: false,
        autoScroll = value[TTS_AUTO_SCROLL] ?: true,
        stopOnTaskRemoval = value[TTS_STOP_ON_TASK_REMOVAL] ?: false,
        highlight = value[TTS_HIGHLIGHT] ?: true,
        skipChapterTitles = value[TTS_SKIP_CHAPTER_TITLES] ?: false,
        fishApiKey = value[TTS_FISH_API_KEY].orEmpty().trim(),
        fishModel = value[TTS_FISH_MODEL]?.takeIf { it.isNotBlank() } ?: TtsPreferences.DEFAULT_FISH_MODEL
    )
}
