/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.translation

import android.content.Context
import com.byteflipper.everbook.domain.translation.TranslationSetupException
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import android.util.Log
import com.google.mlkit.common.MlKitException
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.repository.TranslationModelRepository
import com.byteflipper.everbook.domain.translation.TranslationException
import com.byteflipper.everbook.domain.translation.TranslationLanguage
import com.byteflipper.everbook.domain.translation.TranslationModelState
import com.byteflipper.everbook.domain.translation.nativeTranslationLanguageName
import com.byteflipper.everbook.domain.translation.normalizeTranslationLanguageCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext

private const val TRANSLATION_MODELS_LOG = "TranslationModels"
private const val MODEL_DOWNLOAD_TIMEOUT_MS = 5 * 60 * 1000L
private const val MODEL_DOWNLOAD_VERIFY_ATTEMPTS = 15
private const val MODEL_DOWNLOAD_VERIFY_DELAY_MS = 1_000L

@Singleton
class MlKitTranslationModelRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationController: TranslationModelNotificationController
) : TranslationModelRepository {
    override val available = true

    private val modelManager = RemoteModelManager.getInstance()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private fun lock(code: String) = locks.computeIfAbsent(code) { Mutex() }
    private val downloading = MutableStateFlow(false)
    val isDownloading = downloading.asStateFlow()
    private var activeDownloads = 0

    @Synchronized
    private fun changeDownloads(delta: Int) {
        activeDownloads += delta
        downloading.value = activeDownloads > 0
    }

    // Always acquire locks in the same order, including for reverse translations.
    suspend fun translate(source: String, target: String, text: String, wifiOnly: Boolean): String {
        val (first, second) = listOf(source, target).sorted()
        require(first != second)
        return lock(first).withLock {
            lock(second).withLock {
                ensureModel(source, wifiOnly)
                ensureModel(target, wifiOnly)
                val options = TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
                val translator = Translation.getClient(options)
                try {
                    // Cancelling Task.await does not stop native inference.
                    withContext(NonCancellable) { translator.translate(text).await() }
                } catch (error: MlKitException) {
                    if (error.errorCode == MlKitException.NOT_FOUND) {
                        throw TranslationSetupException("Translation model unavailable.", error)
                    }
                    throw error
                } finally {
                    translator.close()
                }
            }
        }
    }

    override fun getAvailableModels(): List<TranslationModelState> =
        TranslateLanguage.getAllLanguages().mapNotNull { mlKitCode ->
            val languageCode = normalizeTranslationLanguageCode(mlKitCode)
                ?: return@mapNotNull null
            TranslationModelState(
                language = TranslationLanguage(
                    code = languageCode,
                    name = nativeTranslationLanguageName(languageCode)
                ),
                downloaded = mlKitCode == TranslateLanguage.ENGLISH,
                builtIn = mlKitCode == TranslateLanguage.ENGLISH,
                supported = true
            )
        }.distinctBy { it.language.code }
            .sortedBy { it.language.name.lowercase(Locale.ROOT) }

    override suspend fun getModels(): List<TranslationModelState> =
        withContext(Dispatchers.IO) {
            Log.i(TRANSLATION_MODELS_LOG, "ML Kit get downloaded models started")
            val downloadedLanguages = modelManager
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .await()
                .mapNotNull { normalizeTranslationLanguageCode(it.language) }
                .toSet()
            val models = getAvailableModels().map {
                it.copy(
                    downloaded = it.builtIn || it.language.code in downloadedLanguages,
                )
            }
            Log.i(
                TRANSLATION_MODELS_LOG,
                "ML Kit get downloaded models finished: available=${models.size} " +
                        "downloaded=${downloadedLanguages.size}"
            )
            models
        }

    override suspend fun downloadModel(languageCode: String, requireWifi: Boolean) {
        val code = languageCode.toMlKitCode() ?: throw unsupportedLanguageException()
        withContext(Dispatchers.IO) { lock(code).withLock { ensureModel(code, requireWifi) } }
    }

    private suspend fun ensureModel(code: String, wifiOnly: Boolean) {
        if (code == TranslateLanguage.ENGLISH) return
        val model = code.toTranslateRemoteModel()
        try {
            withTimeout(MODEL_DOWNLOAD_TIMEOUT_MS) {
                val conditions = DownloadConditions.Builder().apply {
                    if (wifiOnly) requireWifi()
                }.build()
                prepareModel(
                    installed = { modelManager.isModelDownloaded(model).await() },
                    checkNetwork = { ensureDownloadNetworkAvailable(code, wifiOnly) },
                    retryable = { it is MlKitException && it.errorCode == MlKitException.UNAVAILABLE }
                ) {
                    changeDownloads(1)
                    try {
                        notificationController.showDownload(code)
                        modelManager.download(model, conditions).await()
                        verifyModelDownloaded(model, code)
                    } finally {
                        changeDownloads(-1)
                        notificationController.clear(code)
                    }
                }
            }
        } catch (error: TimeoutCancellationException) {
            throw TranslationSetupException(context.getString(R.string.translation_model_error_timeout), error)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TRANSLATION_MODELS_LOG, "Model preparation failed: language=$code", error)
            throw TranslationSetupException(error.message ?: "Could not prepare model $code.", error)
        }
    }

    override suspend fun deleteModel(languageCode: String) {
        val code = languageCode.toMlKitCode() ?: throw unsupportedLanguageException()
        if (code == TranslateLanguage.ENGLISH) throw unsupportedLanguageException()
        withContext(Dispatchers.IO) {
            lock(code).withLock {
                try {
                    notificationController.showDelete(code)
                    withContext(NonCancellable) {
                        modelManager.deleteDownloadedModel(code.toTranslateRemoteModel()).await()
                    }
                } finally {
                    notificationController.clear(code)
                }
            }
        }
    }

    private fun String.toTranslateRemoteModel(): TranslateRemoteModel =
        TranslateRemoteModel.Builder(toMlKitCode() ?: throw unsupportedLanguageException())
            .build()

    private suspend fun verifyModelDownloaded(
        model: TranslateRemoteModel,
        languageCode: String
    ) {
        repeat(MODEL_DOWNLOAD_VERIFY_ATTEMPTS) { attempt ->
            if (modelManager.isModelDownloaded(model).await()) {
                Log.i(
                    TRANSLATION_MODELS_LOG,
                    "ML Kit model download verification: language=$languageCode " +
                            "attempt=${attempt + 1} downloaded=true"
                )
                return
            }

            val downloadedLanguages = modelManager
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .await()
                .mapNotNull { normalizeTranslationLanguageCode(it.language) }
                .toSet()
            if (languageCode in downloadedLanguages) {
                Log.i(
                    TRANSLATION_MODELS_LOG,
                    "ML Kit model download verification: language=$languageCode " +
                            "attempt=${attempt + 1} downloaded=true via model list"
                )
                return
            }

            Log.i(
                TRANSLATION_MODELS_LOG,
                "ML Kit model download verification: language=$languageCode " +
                        "attempt=${attempt + 1} downloaded=false"
            )
            delay(MODEL_DOWNLOAD_VERIFY_DELAY_MS)
        }

        val downloadedLanguages = modelManager
            .getDownloadedModels(TranslateRemoteModel::class.java)
            .await()
            .mapNotNull { normalizeTranslationLanguageCode(it.language) }
            .sorted()
            .joinToString()
        Log.e(
            TRANSLATION_MODELS_LOG,
            "ML Kit model download verification failed: language=$languageCode " +
                    "downloadedLanguages=[$downloadedLanguages]"
        )
        throw TranslationException(
            "ML Kit reported the download as finished, but the model is not available. " +
                    "Check Google Play services and free storage, then try again."
        )
    }

    private fun ensureDownloadNetworkAvailable(languageCode: String, requireWifi: Boolean) {
        if (!requireWifi) return
        if (context.isConnectedToValidatedWifi()) return

        Log.w(
            TRANSLATION_MODELS_LOG,
            "ML Kit model download blocked: language=$languageCode wifiOnly=true wifiConnected=false"
        )
        throw TranslationException(
            "Connect to Wi-Fi or turn off Wi-Fi only model downloads, then try again."
        )
    }

    private fun String?.toMlKitCode(): String? =
        normalizeTranslationLanguageCode(this)
            ?.let { TranslateLanguage.fromLanguageTag(it) }

    private fun unsupportedLanguageException(): TranslationException =
        TranslationException("Unsupported translation language.")

}
