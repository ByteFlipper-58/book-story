/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import com.byteflipper.everbook.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

interface MetadataHttpTransport {
    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String
    suspend fun getBytes(
        url: String,
        maxBytes: Int = DEFAULT_MAX_IMAGE_BYTES,
        headers: Map<String, String> = emptyMap()
    ): ByteArray?

    companion object {
        const val DEFAULT_MAX_IMAGE_BYTES = 8 * 1024 * 1024
    }
}

private const val METADATA_CONNECT_TIMEOUT_MS = 10_000
private const val METADATA_READ_TIMEOUT_MS = 12_000
private const val MAX_JSON_BYTES = 4 * 1024 * 1024
private const val MAX_REDIRECTS = 4
private val METADATA_USER_AGENT =
    "EverBook/${BuildConfig.VERSION_NAME} (Android; +https://github.com/ByteFlipper-58/book-story)"

@Singleton
class HttpUrlMetadataTransport @Inject constructor() : MetadataHttpTransport {

    override suspend fun getText(
        url: String,
        headers: Map<String, String>
    ): String = withContext(Dispatchers.IO) {
        val connection = openFollowingRedirects(
            initialUrl = url,
            headers = mapOf("Accept" to "application/json") + headers
        )
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val bytes = connection.inputStream.use { it.readBounded(MAX_JSON_BYTES) }
                ?: throw IOException("Metadata response too large")
            bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun getBytes(
        url: String,
        maxBytes: Int,
        headers: Map<String, String>
    ): ByteArray? = withContext(Dispatchers.IO) {
        val connection = openFollowingRedirects(
            initialUrl = url,
            headers = mapOf("Accept" to "image/*,*/*;q=0.8") + headers
        )
        try {
            val code = connection.responseCode
            if (code !in 200..299) return@withContext null

            val contentType = connection.contentType?.lowercase().orEmpty()
            if (contentType.isNotBlank() &&
                !contentType.startsWith("image/") &&
                !contentType.contains("octet-stream")
            ) {
                return@withContext null
            }

            val declaredLength = connection.contentLengthLong
            if (declaredLength > maxBytes) return@withContext null

            connection.inputStream.use { it.readBounded(maxBytes) }?.takeIf { it.isNotEmpty() }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun InputStream.readBounded(limit: Int): ByteArray? {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream(64 * 1024)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = read(buffer)
            if (read < 0) return out.toByteArray()
            if (read > limit - out.size()) return null
            out.write(buffer, 0, read)
        }
    }

    private suspend fun openFollowingRedirects(
        initialUrl: String,
        headers: Map<String, String>
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS + 1) {
            currentCoroutineContext().ensureActive()
            val uri = URI(currentUrl)
            if (!uri.scheme.equals("https", ignoreCase = true)) throw IOException("HTTPS required")
            val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = METADATA_CONNECT_TIMEOUT_MS
                readTimeout = METADATA_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", METADATA_USER_AGENT)
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            val code = try {
                connection.responseCode
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = connection.getHeaderField("Location")?.trim()
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect $code without Location header")
                }
                currentUrl = uri.resolve(location).toString()
            } else {
                return connection
            }
        }
        throw IOException("Too many redirects")
    }
}

/** A failed fallback must not discard successful hits or suppress cancellation. */
internal suspend fun <T> optionalLookup(block: suspend () -> T): T? = try {
    block()
} catch (_: IOException) {
    null
}
