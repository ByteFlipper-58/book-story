/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.translation

import android.util.Log
import com.byteflipper.everbook.domain.translation.TranslationSetupException
import com.byteflipper.everbook.domain.translation.AUTO_TRANSLATION_LANGUAGE
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.byteflipper.everbook.domain.repository.TranslationRepository
import com.byteflipper.everbook.domain.translation.TranslationCapability
import com.byteflipper.everbook.domain.translation.TranslationException
import com.byteflipper.everbook.domain.translation.TranslationProviderMode
import com.byteflipper.everbook.domain.translation.TranslationRequest
import com.byteflipper.everbook.domain.translation.TranslationResult
import com.byteflipper.everbook.domain.translation.normalizeTranslationLanguageCode
import com.byteflipper.everbook.domain.translation.resolveTranslationLanguageCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val UNDETERMINED_LANGUAGE = "und"
private const val BOOK_TRANSLATION_LOG = "BookTranslation"

@Singleton
class MlKitTranslationRepository @Inject constructor(
    private val googleTranslateWebClient: GoogleTranslateWebClient,
    private val models: MlKitTranslationModelRepository
) : TranslationRepository {
    override val capability = TranslationCapability(
        inAppAvailable = true,
        googleTranslateAvailable = true
    )
    override val isModelDownloadInProgress = models.isDownloading
    private val languageIdentifier = LanguageIdentification.getClient()

    override suspend fun translate(request: TranslationRequest): TranslationResult =
        when (request.providerMode) {
            TranslationProviderMode.IN_APP -> translateWithMlKit(request)
            TranslationProviderMode.GOOGLE_TRANSLATE -> googleTranslateWebClient.translate(request)
            TranslationProviderMode.EXTERNAL ->
                throw TranslationException("External translation uses installed apps.")
        }

    private suspend fun translateWithMlKit(request: TranslationRequest): TranslationResult =
        withContext(Dispatchers.IO) {
            val source = resolveSourceLanguage(request)
            val target = resolveTranslationLanguageCode(request.targetLanguageCode).toMlKitCode()
                ?: throw TranslationSetupException("Unsupported target language.")
            if (Log.isLoggable(BOOK_TRANSLATION_LOG, Log.VERBOSE)) {
                Log.v(
                    BOOK_TRANSLATION_LOG,
                    "ML Kit translate requested: source=$source target=$target " +
                            "wifiOnly=${request.requireWifi}"
                )
            }

            if (source == target) {
                if (Log.isLoggable(BOOK_TRANSLATION_LOG, Log.VERBOSE)) {
                    Log.v(BOOK_TRANSLATION_LOG, "ML Kit translate skipped: source equals target=$target")
                }
                return@withContext TranslationResult(
                    sourceLanguageCode = source,
                    targetLanguageCode = target,
                    translatedText = request.text
                )
            }

            val translatedText = models.translate(source, target, request.text, request.requireWifi)
            if (Log.isLoggable(BOOK_TRANSLATION_LOG, Log.VERBOSE)) {
                Log.v(BOOK_TRANSLATION_LOG, "ML Kit translate finished: source=$source target=$target")
            }

            TranslationResult(
                sourceLanguageCode = source,
                targetLanguageCode = target,
                translatedText = translatedText
            )
        }

    private suspend fun resolveSourceLanguage(request: TranslationRequest): String {
        if (request.sourceLanguageCode != null && request.sourceLanguageCode != AUTO_TRANSLATION_LANGUAGE) {
            return request.sourceLanguageCode.toMlKitCode()
                ?: throw TranslationSetupException("Unsupported source language.")
        }
        return identifyLanguage(request.text)
            ?: throw TranslationSetupException("Could not detect the source language.")
    }

    override suspend fun identifyLanguage(text: String): String? =
        withContext(Dispatchers.IO) {
            try {
                languageIdentifier.identifyLanguage(text).await()
                    .takeUnless { it == UNDETERMINED_LANGUAGE }?.toMlKitCode()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                throw TranslationSetupException("Could not detect the source language.", error)
            }
        }

    private fun String?.toMlKitCode(): String? =
        normalizeTranslationLanguageCode(this)
            ?.let { TranslateLanguage.fromLanguageTag(it) }
}
