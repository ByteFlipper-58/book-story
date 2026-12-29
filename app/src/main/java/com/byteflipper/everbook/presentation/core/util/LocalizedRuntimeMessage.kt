/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.byteflipper.everbook.R

private val FISH_NO_CREDIT_REGEX = Regex("""^Fish Audio: no credit for model (.+)$""")
private val FISH_HTTP_ERROR_REGEX = Regex("""^Fish Audio error (\d+): (.*)$""", RegexOption.DOT_MATCHES_ALL)
private val MISSING_LANGUAGE_DATA_REGEX = Regex("""^Missing language data: (.+)$""")
private val FAILED_ITEMS_REGEX = Regex("""^Could not translate (\d+) text items\.$""")

@Composable
fun localizedRuntimeMessage(message: String): String {
    val context = LocalContext.current
    return context.localizedRuntimeMessage(message)
}

fun Context.localizedRuntimeMessage(message: String): String {
    return when (message) {
        "Fish Audio API key is required" -> getString(R.string.error_tts_fish_api_key_required)
        "Invalid Fish Audio API key" -> getString(R.string.error_tts_fish_invalid_api_key)
        "Fish Audio rate limit — try again later" -> getString(R.string.error_tts_fish_rate_limit)
        "Fish Audio returned an unexpected timestamp response" -> getString(R.string.error_tts_fish_unexpected_timestamps)
        "Failed to enqueue utterance" -> getString(R.string.error_tts_enqueue_failed)
        "No speakable text" -> getString(R.string.error_tts_no_speakable_text)
        "TTS error" -> getString(R.string.error_tts_generic)
        "Failed to load voices" -> getString(R.string.error_tts_load_voices_failed)
        "Failed to load system voices" -> getString(R.string.error_tts_load_system_voices_failed)
        "Failed to load more voices" -> getString(R.string.error_tts_load_more_voices_failed)
        "Preview failed" -> getString(R.string.error_tts_preview_failed)
        "Book text changed. Please translate it again." -> getString(R.string.error_translation_book_text_changed)
        "This book has no text to translate." -> getString(R.string.error_translation_no_text)
        "Selected translation provider is unavailable." -> getString(R.string.error_translation_provider_unavailable)
        "Translation paused by the provider's rate limit. It will continue automatically." ->
            getString(R.string.error_translation_rate_limit_paused)
        "Could not translate the book." -> getString(R.string.error_translation_book_failed)
        "Could not translate text." -> getString(R.string.error_translation_text_failed)
        "Unsupported translation language." -> getString(R.string.error_translation_unsupported_language)
        "Offline translation models are unavailable in this build." ->
            getString(R.string.error_translation_offline_unavailable)
        "Could not update translation model." -> getString(R.string.error_translation_update_model_failed)
        "In-app translation is unavailable in this build." ->
            getString(R.string.error_translation_in_app_unavailable)
        "Google Translate is unavailable in this build." ->
            getString(R.string.error_translation_google_unavailable)
        "External translation uses installed apps." ->
            getString(R.string.error_translation_external_apps)
        else -> {
            FISH_NO_CREDIT_REGEX.matchEntire(message)?.let { match ->
                return getString(R.string.error_tts_fish_no_credit, match.groupValues[1])
            }
            FISH_HTTP_ERROR_REGEX.matchEntire(message)?.let { match ->
                val code = match.groupValues[1].toIntOrNull()
                if (code != null) {
                    return getString(R.string.error_tts_fish_http, code, match.groupValues[2])
                }
            }
            MISSING_LANGUAGE_DATA_REGEX.matchEntire(message)?.let { match ->
                return getString(R.string.error_tts_missing_language_data, match.groupValues[1])
            }
            FAILED_ITEMS_REGEX.matchEntire(message)?.let { match ->
                val count = match.groupValues[1].toIntOrNull()
                if (count != null) {
                    return getString(R.string.error_translation_failed_items, count)
                }
            }
            message
        }
    }
}
