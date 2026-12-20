package com.byteflipper.everbook.domain.tts

import kotlinx.coroutines.flow.Flow

data class TtsPreferences(
    val enabled: Boolean = true,
    val provider: TtsProviderId = TtsProviderId.SYSTEM,
    val locale: String = "",
    val voiceId: String = "",
    val rate: Float = 1f,
    val pitch: Float = 1f,
    val linkPitchToSpeed: Boolean = false,
    val seekBackSeconds: Int = 10,
    val seekForwardSeconds: Int = 30,
    val preferOriginal: Boolean = false,
    val autoScroll: Boolean = true,
    val stopOnTaskRemoval: Boolean = false,
    val highlight: Boolean = true,
    val skipChapterTitles: Boolean = false,
    val fishApiKey: String = "",
    val fishModel: String = DEFAULT_FISH_MODEL
) {
    fun engineConfig(): TtsEngineConfig {
        val clampedRate = rate.coerceIn(0.5f, if (provider == TtsProviderId.FISH_AUDIO) 2f else 2.5f)
        val effectivePitch = if (linkPitchToSpeed) {
            clampedRate.coerceIn(0.5f, 2f)
        } else {
            pitch.coerceIn(0.5f, 2f)
        }
        return TtsEngineConfig(
            locale, voiceId,
            clampedRate,
            effectivePitch,
            provider,
            if (provider == TtsProviderId.FISH_AUDIO) fishModel else ""
        )
    }

    /** A voice identifier is scoped to its provider; publish both changes atomically. */
    fun withProvider(value: TtsProviderId) =
        if (provider == value) this else copy(provider = value, voiceId = "")

    companion object {
        const val DEFAULT_FISH_MODEL = "s2.1-pro-free"
    }
}

interface TtsPreferencesRepository {
    val changes: Flow<TtsPreferences>
    suspend fun get(): TtsPreferences
    suspend fun update(change: TtsPreferences.() -> TtsPreferences)
}
