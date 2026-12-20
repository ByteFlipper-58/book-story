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

private const val ARCHIVE_SEARCH_ENDPOINT = "https://archive.org/advancedsearch.php"
private const val ARCHIVE_ROWS = 12

@Singleton
class InternetArchiveMetadataProvider @Inject constructor(
    private val transport: MetadataHttpTransport
) {
    suspend fun search(request: BookMetadataSearchQuery): List<BookMetadataCandidate> {
        val cleanTitle = request.query.trim()
        val cleanAuthor = request.authorHint?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.isBlank() && cleanAuthor.isNullOrBlank()) return emptyList()

        val mediaClause = if (request.preferAudiobooks) {
            "(mediatype:audio OR mediatype:texts)"
        } else {
            "mediatype:texts"
        }

        val titleClause = cleanTitle.takeIf { it.isNotBlank() }?.let { buildAndClause("title", it) }
        val authorClause = cleanAuthor?.let { buildAuthorClause(it) }

        val queryParts = buildList {
            titleClause?.let(::add)
            authorClause?.let(::add)
            add(mediaClause)
        }

        return queryArchive(queryParts.joinToString(" AND "))
    }

    private fun buildAndClause(field: String, raw: String): String {
        val tokens = MetadataQuerySanitizer.tokenizeNormalized(raw)
        if (tokens.isEmpty()) return "$field:\"${escapeLucene(raw)}\""
        val joined = tokens.joinToString(" AND ") { "\"$it\"" }
        return "$field:($joined)"
    }

    private fun buildAuthorClause(rawAuthor: String): String {
        val tokens = MetadataQuerySanitizer.tokenizeNormalized(rawAuthor)
        // Match primarily on surname so "J. R. R. Tolkien" and "Tolkien" both hit cleanly without noise.
        val surname = tokens.lastOrNull() ?: escapeLucene(rawAuthor)
        return "creator:(\"$surname\")"
    }

    private suspend fun queryArchive(luceneQuery: String): List<BookMetadataCandidate> {
        val encodedQ = URLEncoder.encode(luceneQuery, Charsets.UTF_8.name())
        val url = "$ARCHIVE_SEARCH_ENDPOINT?q=$encodedQ" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&fl[]=description&fl[]=language&fl[]=mediatype&fl[]=downloads" +
            "&sort[]=downloads+desc&rows=$ARCHIVE_ROWS&output=json"
        val body = transport.getText(url)
        return parseResponse(body)
    }

    internal fun parseResponse(json: String): List<BookMetadataCandidate> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return emptyList()
        val docs = root.objectOrNull("response")?.getAsJsonArray("docs") ?: return emptyList()

        return docs.mapNotNull { element ->
            val doc = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val identifier = doc.stringOrNull("identifier")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val rawTitle = extractStringOrArray(doc, "title")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null

            val author = extractStringOrArray(doc, "creator")?.trim()?.takeIf { it.isNotBlank() }
            val description = extractStringOrArray(doc, "description")
                ?.let(SeriesMetadataParser::cleanHtmlDescription)
            val publishedYear = extractStringOrArray(doc, "year")
                ?.trim()
                ?.take(4)
                ?.takeIf { it.length == 4 && it.all(Char::isDigit) }
            val language = extractStringOrArray(doc, "language")?.trim()?.takeIf { it.isNotBlank() }
            val mediaType = doc.stringOrNull("mediatype")?.lowercase().orEmpty()
            val downloads = doc.get("downloads")
                ?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asInt }.getOrNull() }
                ?.coerceAtLeast(0)
                ?: 0

            val parsedSeries = SeriesMetadataParser.parse(rawTitle = rawTitle)
            val encodedId = URLEncoder.encode(identifier, Charsets.UTF_8.name())
            val hdThumbUrl = "https://archive.org/download/$encodedId/__ia_thumb.jpg"
            val serviceImgUrl = "https://archive.org/services/img/$encodedId"

            BookMetadataCandidate(
                id = "archive:$identifier",
                source = BookMetadataSource.INTERNET_ARCHIVE,
                title = parsedSeries.cleanTitle,
                author = author,
                description = description,
                series = parsedSeries.series,
                seriesNumber = parsedSeries.seriesNumber,
                publishedYear = publishedYear,
                language = language,
                coverPreviewUrl = serviceImgUrl,
                coverHdUrls = listOf(hdThumbUrl, serviceImgUrl),
                isAudiobookResult = mediaType == "audio",
                editionCount = (downloads / 500).coerceAtMost(80)
            )
        }
    }

    private fun extractStringOrArray(obj: com.google.gson.JsonObject, key: String): String? {
        val el = obj.get(key) ?: return null
        return when {
            el.isJsonPrimitive -> el.stringOrNull()
            el.isJsonArray -> el.asJsonArray
                .mapNotNull { it.stringOrNull()?.trim()?.takeIf { s -> s.isNotBlank() } }
                .distinct()
                .joinToString(", ")
                .takeIf { it.isNotBlank() }
            else -> null
        }
    }

    private fun escapeLucene(input: String): String =
        input.replace(Regex("""[+\-&|!(){}\[\]^"~*?:\\/]"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
}
