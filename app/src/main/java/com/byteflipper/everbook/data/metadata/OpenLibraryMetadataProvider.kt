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
import com.google.gson.JsonParser
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

private const val OPEN_LIBRARY_SEARCH_ENDPOINT = "https://openlibrary.org/search.json"
private const val OPEN_LIBRARY_BASE = "https://openlibrary.org"
private const val OPEN_LIBRARY_COVERS_BASE = "https://covers.openlibrary.org/b"
private const val OPEN_LIBRARY_LIMIT = 15
private const val OPEN_LIBRARY_FIELDS =
    "key,title,subtitle,author_name,cover_i,isbn,first_publish_year,first_sentence,language,series,edition_count"

@Singleton
class OpenLibraryMetadataProvider @Inject constructor(
    private val transport: MetadataHttpTransport
) {
    suspend fun search(request: BookMetadataSearchQuery): List<BookMetadataCandidate> {
        val cleanTitle = request.query.trim()
        val cleanAuthor = request.authorHint?.trim()?.takeIf { it.isNotBlank() }
        val cleanIsbn = request.isbnHint?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.isBlank() && cleanAuthor.isNullOrBlank() && cleanIsbn.isNullOrBlank()) {
            return emptyList()
        }

        val collected = linkedMapOf<String, BookMetadataCandidate>()

        if (cleanIsbn != null) {
            optionalLookup {
                queryEndpoint("isbn=${URLEncoder.encode(cleanIsbn, Charsets.UTF_8.name())}")
            }?.forEach { collected.putIfAbsent(it.id, it) }
        }

        // Structured title + author lookup prevents matching random books that mention the title in text.
        if (cleanTitle.isNotBlank() && cleanAuthor != null) {
            val titleParam = URLEncoder.encode(cleanTitle, Charsets.UTF_8.name())
            val authorParam = URLEncoder.encode(cleanAuthor, Charsets.UTF_8.name())
            val structuredHits = queryEndpoint("title=$titleParam&author=$authorParam")
            structuredHits.forEach { collected.putIfAbsent(it.id, it) }
        } else if (cleanTitle.isNotBlank()) {
            val titleParam = URLEncoder.encode(cleanTitle, Charsets.UTF_8.name())
            val titleHits = queryEndpoint("title=$titleParam")
            titleHits.forEach { collected.putIfAbsent(it.id, it) }
        }

        // Fallback to general `q=` search if structured params returned too few hits (e.g. translated names).
        if (collected.size < 4) {
            val combined = request.combinedQuery
            if (combined.isNotBlank()) {
                val qParam = URLEncoder.encode(combined, Charsets.UTF_8.name())
                val fallbackHits = optionalLookup { queryEndpoint("q=$qParam") }.orEmpty()
                fallbackHits.forEach { collected.putIfAbsent(it.id, it) }
            }
        }

        return collected.values.toList()
    }

    private suspend fun queryEndpoint(queryParams: String): List<BookMetadataCandidate> {
        val url = "$OPEN_LIBRARY_SEARCH_ENDPOINT?$queryParams&limit=$OPEN_LIBRARY_LIMIT&fields=$OPEN_LIBRARY_FIELDS"
        val body = transport.getText(url)
        return parseSearchResponse(body)
    }

    /**
     * Fetches the full work description from OpenLibrary when a candidate is selected,
     * since search results only contain `first_sentence`.
     */
    suspend fun fetchWorkDescription(workKey: String): String? {
        val normalizedKey = workKey.trim().takeIf { it.startsWith("/works/") } ?: return null
        val url = "$OPEN_LIBRARY_BASE$normalizedKey.json"
        val body = transport.getText(url)
        return parseWorkDescription(body)
    }

    internal fun parseSearchResponse(json: String): List<BookMetadataCandidate> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return emptyList()
        val docs = root.getAsJsonArray("docs") ?: return emptyList()

        return docs.mapNotNull { element ->
            val doc = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val workKey = doc.stringOrNull("key")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val rawTitle = doc.stringOrNull("title")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val subtitle = doc.stringOrNull("subtitle")?.trim()?.takeIf { it.isNotBlank() }

            val author = doc.getAsJsonArray("author_name")
                ?.mapNotNull { it.stringOrNull()?.trim()?.takeIf { name -> name.isNotBlank() } }
                ?.distinct()
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }

            val firstSentence = doc.get("first_sentence")?.let { el ->
                when {
                    el.isJsonPrimitive -> el.stringOrNull()
                    el.isJsonArray -> el.asJsonArray.firstOrNull()?.stringOrNull()
                    else -> null
                }
            }?.let(SeriesMetadataParser::cleanHtmlDescription)

            val rawSeriesEntry = doc.get("series")?.let { el ->
                when {
                    el.isJsonPrimitive -> el.stringOrNull()
                    el.isJsonArray -> el.asJsonArray.firstOrNull()?.stringOrNull()
                    else -> null
                }
            }?.trim()?.takeIf { it.isNotBlank() }

            val explicitParsed = rawSeriesEntry?.let(SeriesMetadataParser::parseSeriesFragment)
            val parsedSeries = SeriesMetadataParser.parse(
                rawTitle = rawTitle,
                rawSubtitle = subtitle,
                explicitSeries = explicitParsed?.first ?: rawSeriesEntry,
                explicitNumber = explicitParsed?.second
            )

            val coverId = doc.get("cover_i")
                ?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asLong }.getOrNull() }
                ?.takeIf { it > 0L }

            val editionCount = doc.get("edition_count")
                ?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asInt }.getOrNull() }
                ?.coerceAtLeast(0)
                ?: 0

            val isbn = doc.getAsJsonArray("isbn")
                ?.mapNotNull { it.stringOrNull()?.trim()?.takeIf { s -> s.isNotBlank() } }
                ?.firstOrNull { it.length == 13 }
                ?: doc.getAsJsonArray("isbn")
                    ?.firstOrNull()
                    ?.stringOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }

            val hdUrls = buildList {
                if (coverId != null) {
                    add("$OPEN_LIBRARY_COVERS_BASE/id/$coverId-L.jpg?default=false")
                    add("$OPEN_LIBRARY_COVERS_BASE/id/$coverId-M.jpg?default=false")
                }
                if (isbn != null) {
                    add("$OPEN_LIBRARY_COVERS_BASE/isbn/$isbn-L.jpg?default=false")
                    add("$OPEN_LIBRARY_COVERS_BASE/isbn/$isbn-M.jpg?default=false")
                }
            }.distinct()

            val previewUrl = when {
                coverId != null -> "$OPEN_LIBRARY_COVERS_BASE/id/$coverId-M.jpg?default=false"
                isbn != null -> "$OPEN_LIBRARY_COVERS_BASE/isbn/$isbn-M.jpg?default=false"
                else -> null
            }

            val publishedYear = doc.stringOrNull("first_publish_year")
                ?.trim()
                ?.take(4)
                ?.takeIf { it.length == 4 && it.all(Char::isDigit) }

            val language = doc.getAsJsonArray("language")
                ?.firstOrNull()
                ?.stringOrNull()
                ?.trim()
                ?.takeIf { it.isNotBlank() }

            BookMetadataCandidate(
                id = "ol:$workKey",
                source = BookMetadataSource.OPEN_LIBRARY,
                title = parsedSeries.cleanTitle,
                author = author,
                description = firstSentence,
                series = parsedSeries.series,
                seriesNumber = parsedSeries.seriesNumber,
                publishedYear = publishedYear,
                language = language,
                isbn = isbn,
                coverPreviewUrl = previewUrl,
                coverHdUrls = hdUrls,
                openLibraryWorkKey = workKey,
                isAudiobookResult = false,
                editionCount = editionCount
            )
        }
    }

    internal fun parseWorkDescription(json: String): String? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return null
        val descEl = root.get("description") ?: return null
        val raw = when {
            descEl.isJsonPrimitive -> descEl.stringOrNull()
            descEl.isJsonObject -> descEl.asJsonObject.stringOrNull("value")
            else -> null
        } ?: return null

        // Clean OpenLibrary Markdown reference links like "[source][1]" or "[title](https://...)"
        val cleaned = raw
            .replace(Regex("""\[([^\]\n]+)\]\([^)\n]+\)"""), "$1")
            .replace(Regex("""\(\[[^\]]+\]\[\d+\]\)"""), "")
            .replace(Regex("""(?m)^\s*\[\d+\]:\s+\S+.*$"""), "")
            .substringBefore("\n----------")
        return SeriesMetadataParser.cleanHtmlDescription(cleaned)
    }
}
