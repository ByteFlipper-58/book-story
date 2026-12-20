/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchQuery
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

private const val GOOGLE_BOOKS_ENDPOINT = "https://www.googleapis.com/books/v1/volumes"
private const val GOOGLE_BOOKS_MAX_RESULTS = 12
private const val GOOGLE_BOOKS_CACHE_TTL_MS = 10 * 60 * 1000L
private const val GOOGLE_BOOKS_RATE_LIMIT_COOLDOWN_MS = 90_000L
private const val GOOGLE_BOOKS_MAX_CACHE_ENTRIES = 40

class MetadataRateLimitedException(message: String) : IOException(message)

@Singleton
class GoogleBooksMetadataProvider @Inject constructor(
    private val transport: MetadataHttpTransport
) {
    private val cacheMutex = Mutex()
    private val cache = LinkedHashMap<String, CacheEntry>(32, 0.75f, true)
    @Volatile
    private var rateLimitedUntilMs: Long = 0L

    suspend fun search(request: BookMetadataSearchQuery): List<BookMetadataCandidate> {
        val cleanTitle = request.query.trim()
        val cleanAuthor = request.authorHint?.trim()?.takeIf { it.isNotBlank() }
        val cleanIsbn = request.isbnHint?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.isBlank() && cleanAuthor.isNullOrBlank() && cleanIsbn.isNullOrBlank()) {
            return emptyList()
        }

        val queryToRun = when {
            cleanIsbn != null -> "isbn:$cleanIsbn"
            else -> buildStructuredQuery(cleanTitle, cleanAuthor) ?: request.combinedQuery
        }

        // Serve from short-TTL memory cache first to avoid unnecessary calls to anonymous quota.
        getCached(queryToRun)?.let { return it }

        val now = System.currentTimeMillis()
        if (now < rateLimitedUntilMs) {
            throw MetadataRateLimitedException("Google Books rate limit cooldown active")
        }

        // Single clean request (avoid blasting 2-3 back-to-back calls that immediately trigger HTTP 429).
        val hits = queryWithRateLimit(queryToRun)

        // Only run a single broader fallback when structured query returned literally 0 items and we are not rate-limited.
        val finalHits = if (hits.isEmpty() && cleanIsbn == null) {
            val broad = request.combinedQuery.trim()
            if (broad.isNotBlank() && broad != queryToRun) {
                getCached(broad) ?: queryWithRateLimit(broad).also { putCached(broad, it) }
            } else {
                hits
            }
        } else {
            hits
        }

        putCached(queryToRun, finalHits)
        return finalHits
    }

    internal fun buildStructuredQuery(title: String, author: String?): String? {
        val t = title.trim().replace("\"", "")
        val a = author?.trim()?.replace("\"", "")?.takeIf { it.isNotBlank() }
        val titleExpr = t.takeIf { it.isNotBlank() }?.let {
            if (it.contains(' ')) "intitle:\"$it\"" else "intitle:$it"
        }
        val authorExpr = a?.let {
            // Using last name / clean author in quotes avoids partial matches on common first names.
            if (it.contains(' ')) "inauthor:\"$it\"" else "inauthor:$it"
        }
        // IMPORTANT: join with SPACE (not '+'), so URLEncoder encodes it to '+' instead of '%2B'.
        return listOfNotNull(titleExpr, authorExpr)
            .joinToString(" ")
            .takeIf { it.isNotBlank() }
    }

    private suspend fun queryWithRateLimit(query: String): List<BookMetadataCandidate> {
        return try {
            queryVolumes(query)
        } catch (e: IOException) {
            if (isRateLimitError(e)) {
                rateLimitedUntilMs = System.currentTimeMillis() + GOOGLE_BOOKS_RATE_LIMIT_COOLDOWN_MS
                throw MetadataRateLimitedException("Google Books returned HTTP 429")
            }
            throw e
        }
    }

    private suspend fun queryVolumes(q: String): List<BookMetadataCandidate> {
        val encodedQuery = URLEncoder.encode(q, Charsets.UTF_8.name())
        val url = "$GOOGLE_BOOKS_ENDPOINT?q=$encodedQuery&maxResults=$GOOGLE_BOOKS_MAX_RESULTS&printType=books"
        val body = transport.getText(url)
        return parseResponse(body)
    }

    private fun isRateLimitError(error: IOException): Boolean {
        val msg = error.message.orEmpty()
        return msg.contains("HTTP 429") || msg.contains("HTTP 403")
    }

    private suspend fun getCached(key: String): List<BookMetadataCandidate>? = cacheMutex.withLock {
        val entry = cache[key] ?: return@withLock null
        if (System.currentTimeMillis() - entry.timestampMs > GOOGLE_BOOKS_CACHE_TTL_MS) {
            cache.remove(key)
            null
        } else {
            entry.items
        }
    }

    private suspend fun putCached(key: String, items: List<BookMetadataCandidate>) = cacheMutex.withLock {
        cache[key] = CacheEntry(items = items, timestampMs = System.currentTimeMillis())
        while (cache.size > GOOGLE_BOOKS_MAX_CACHE_ENTRIES) {
            val eldest = cache.keys.firstOrNull() ?: break
            cache.remove(eldest)
        }
    }

    internal fun parseResponse(json: String): List<BookMetadataCandidate> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()

        return items.mapNotNull { element ->
            val item = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val volumeId = item.stringOrNull("id")?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val info = item.objectOrNull("volumeInfo") ?: return@mapNotNull null
            val rawTitle = info.stringOrNull("title")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val subtitle = info.stringOrNull("subtitle")?.trim()?.takeIf { it.isNotBlank() }

            val authors = info.getAsJsonArray("authors")
                ?.mapNotNull { it.stringOrNull()?.trim()?.takeIf { name -> name.isNotBlank() } }
                ?.distinct()
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }

            val description = SeriesMetadataParser.cleanHtmlDescription(
                info.stringOrNull("description")
                    ?: item.objectOrNull("searchInfo")?.stringOrNull("textSnippet")
            )

            val seriesInfo = info.objectOrNull("seriesInfo")
            val structuredOrderNumber = seriesInfo?.stringOrNull("bookDisplayNumber")
                ?: seriesInfo?.getAsJsonArray("volumeSeries")
                    ?.firstOrNull()
                    ?.asJsonObjectOrNull()
                    ?.stringOrNull("orderNumber")

            val parsedSeries = SeriesMetadataParser.parse(
                rawTitle = rawTitle,
                rawSubtitle = subtitle,
                explicitNumber = structuredOrderNumber
            )

            val isbn = extractIsbn(info)
            val publishedYear = info.stringOrNull("publishedDate")
                ?.trim()
                ?.take(4)
                ?.takeIf { it.length == 4 && it.all(Char::isDigit) }
            val language = info.stringOrNull("language")?.trim()?.takeIf { it.isNotBlank() }

            val (previewUrl, hdUrls) = buildCoverUrls(volumeId, info.objectOrNull("imageLinks"))

            BookMetadataCandidate(
                id = "gb:$volumeId",
                source = BookMetadataSource.GOOGLE_BOOKS,
                title = parsedSeries.cleanTitle,
                author = authors,
                description = description,
                series = parsedSeries.series,
                seriesNumber = parsedSeries.seriesNumber ?: structuredOrderNumber?.takeIf { parsedSeries.series != null },
                publishedYear = publishedYear,
                language = language,
                isbn = isbn,
                coverPreviewUrl = previewUrl,
                coverHdUrls = hdUrls,
                isAudiobookResult = false
            )
        }
    }

    private fun extractIsbn(info: JsonObject): String? {
        val identifiers = info.getAsJsonArray("industryIdentifiers") ?: return null
        var isbn10: String? = null
        for (el in identifiers) {
            val obj = el.asJsonObjectOrNull() ?: continue
            val type = obj.stringOrNull("type") ?: continue
            val value = obj.stringOrNull("identifier")?.trim()?.takeIf { it.isNotBlank() } ?: continue
            if (type == "ISBN_13") return value
            if (type == "ISBN_10" && isbn10 == null) isbn10 = value
        }
        return isbn10
    }

    private fun buildCoverUrls(
        volumeId: String,
        imageLinks: JsonObject?
    ): Pair<String?, List<String>> {
        val rawLinks = listOfNotNull(
            imageLinks?.stringOrNull("extraLarge"),
            imageLinks?.stringOrNull("large"),
            imageLinks?.stringOrNull("medium"),
            imageLinks?.stringOrNull("small"),
            imageLinks?.stringOrNull("thumbnail"),
            imageLinks?.stringOrNull("smallThumbnail")
        ).map(::normalizeGoogleCoverUrl).distinct()

        if (rawLinks.isEmpty()) return null to emptyList()

        val hdCandidates = buildList {
            add("https://books.google.com/books/publisher/content/images/frontcover/$volumeId?fife=w1000-h1500&source=gbs_api")
            addAll(rawLinks.take(3))
            add("https://books.google.com/books/content?id=$volumeId&printsec=frontcover&img=1&zoom=0&source=gbs_api")
            addAll(rawLinks)
        }.distinct()

        val previewUrl = rawLinks.firstOrNull()
        return previewUrl to hdCandidates
    }

    private fun normalizeGoogleCoverUrl(raw: String): String {
        return raw
            .trim()
            .replaceFirst("http://", "https://")
            .replace("&edge=curl", "")
            .replace("edge=curl&", "")
    }

    private data class CacheEntry(
        val items: List<BookMetadataCandidate>,
        val timestampMs: Long
    )
}

internal fun JsonElement.asJsonObjectOrNull(): JsonObject? =
    takeIf { it.isJsonObject }?.asJsonObject

internal fun JsonObject.objectOrNull(key: String): JsonObject? =
    get(key)?.asJsonObjectOrNull()

internal fun JsonElement.stringOrNull(): String? =
    runCatching { takeIf { it.isJsonPrimitive }?.asString }.getOrNull()

internal fun JsonObject.stringOrNull(key: String): String? =
    get(key)?.stringOrNull()
