/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TtsAudioCache internal constructor(
    private val cacheDirectory: () -> File
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this({ context.cacheDir })

    private val root: File
        get() = File(cacheDirectory(), DIRECTORY_NAME).also { it.mkdirs() }

    fun fileFor(
        provider: String,
        modelId: String,
        voiceId: String,
        rate: Float,
        text: String,
        extension: String = "mp3"
    ): File {
        val key = listOf(provider, modelId, voiceId, String.format(Locale.ROOT, "%.2f", rate), text)
            .joinToString("|")
        val hash = sha256(key).take(40)
        return File(root, "$hash.$extension")
    }

    fun touch(file: File) {
        file.setLastModified(System.currentTimeMillis())
        TtsTimingSidecar.file(file).takeIf { it.exists() }?.setLastModified(file.lastModified())
    }

    fun trimToMaxBytes(
        maxBytes: Long = MAX_CACHE_BYTES,
        protectedFiles: Set<File> = emptySet()
    ) {
        val files = root.listFiles()
            ?.filter { it.isFile && it.extension != "tmp" }
            ?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (file in files) {
            if (total <= maxBytes) break
            if (file in protectedFiles || protectedFiles.any { TtsTimingSidecar.file(it) == file }) continue
            val len = file.length()
            if (file.delete()) {
                total -= len
                if (file.extension == "mp3") {
                    val sidecar = TtsTimingSidecar.file(file)
                    val sidecarLength = sidecar.length()
                    if (sidecar.delete()) total -= sidecarLength
                }
            }
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    companion object {
        internal const val DIRECTORY_NAME = "tts_audio"
        private const val MAX_CACHE_BYTES = 200L * 1024L * 1024L
    }
}
