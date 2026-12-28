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
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

private const val FANTLAB_SEARCH_ENDPOINT = "https://api.fantlab.ru/search-works"
private const val FANTLAB_WORK_ENDPOINT = "https://api.fantlab.ru/work"
private const val FANTLAB_PRIMARY_IMAGE_HOST = "https://fantlab.ru"
private const val FANTLAB_FALLBACK_IMAGE_HOST = "https://data.fantlab.ru"
private const val FANTLAB_MAX_RESULTS = 12

data class FantLabWorkEnrichment(
    val description: String? = null,
    val series: String? = null,
    val coverHdUrls: List<String> = emptyList()
)

@Singleton
class FantLabMetadataProvider @Inject constructor(
    private val transport: MetadataHttpTransport
) {
    private val excludedWorkTypes = setOf(
        "article",
        "monography",
        "essay",
        "review",
        "interview",
        "film",
        "comic",
        "excerpt"
    )

    suspend fun search(request: BookMetadataSearchQuery): List<BookMetadataCandidate> {
        val cleanQuery = request.combinedQuery.trim()
        if (cleanQuery.isBlank()) return emptyList()

        val preferCyrillic = MetadataQuerySanitizer.hasCyrillic(cleanQuery)
        val encoded = URLEncoder.encode(cleanQuery, Charsets.UTF_8.name())
        val url = "$FANTLAB_SEARCH_ENDPOINT?q=$encoded&page=1"
        val body = transport.getText(url)
        return parseSearchResponse(body, preferCyrillic = preferCyrillic)
    }

    suspend fun fetchWorkDetails(workId: Long): FantLabWorkEnrichment? {
        if (workId <= 0L) return null
        val body = transport.getText("$FANTLAB_WORK_ENDPOINT/$workId")
        return parseWorkResponse(body)
    }

    internal fun parseSearchResponse(
        json: String,
        preferCyrillic: Boolean = true
    ): List<BookMetadataCandidate> {
        val parsed = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return emptyList()
        val matches: JsonArray = when {
            parsed.isJsonObject -> parsed.asJsonObject.getAsJsonArray("matches") ?: return emptyList()
            parsed.isJsonArray -> parsed.asJsonArray
            else -> return emptyList()
        }

        val allItems = matches.mapNotNull { element ->
            val obj = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val workId = obj.get("work_id")
                ?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asLong }.getOrNull() }
                ?.takeIf { it > 0L }
                ?: return@mapNotNull null

            val workTypeEng = obj.stringOrNull("name_eng")?.lowercase().orEmpty()
            val rusTitle = (obj.stringOrNull("rusname") ?: obj.stringOrNull("work_name"))
                ?.trim()?.takeIf { it.isNotBlank() }
            val origTitle = (obj.stringOrNull("name") ?: obj.stringOrNull("work_name_orig"))
                ?.trim()?.takeIf { it.isNotBlank() }

            val rawTitle = if (preferCyrillic) {
                rusTitle ?: origTitle
            } else {
                origTitle ?: rusTitle
            } ?: return@mapNotNull null

            val rusAuthor = (obj.stringOrNull("all_autor_rusname")
                ?: obj.stringOrNull("autor_rusname")
                ?: obj.stringOrNull("autor1_rusname"))
                ?.trim()?.takeIf { it.isNotBlank() }
            val origAuthor = (obj.stringOrNull("all_autor_name")
                ?: obj.stringOrNull("autor_name")
                ?: obj.stringOrNull("autor1_name"))
                ?.trim()?.takeIf { it.isNotBlank() }

            val author = if (preferCyrillic) {
                rusAuthor ?: origAuthor
            } else {
                origAuthor ?: rusAuthor
            }

            val year = (obj.stringOrNull("year") ?: obj.stringOrNull("work_year"))
                ?.trim()
                ?.take(4)
                ?.takeIf { it.length == 4 && it.all(Char::isDigit) && it != "0000" }

            val picId = obj.get("pic_edition_id")
                ?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asLong }.getOrNull() }
                ?.takeIf { it > 0L }
                ?: obj.get("pic_edition_id_auto")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.let { runCatching { it.asLong }.getOrNull() }
                    ?.takeIf { it > 0L }

            val markCount = obj.get("markcount")
                ?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asInt }.getOrNull() }
                ?.coerceAtLeast(0)
                ?: 0

            val hdUrls = picId?.let { id ->
                listOf(
                    "$FANTLAB_PRIMARY_IMAGE_HOST/images/editions/big/$id",
                    "$FANTLAB_FALLBACK_IMAGE_HOST/images/editions/big/$id"
                )
            }.orEmpty()
            val previewUrl = picId?.let { id ->
                "$FANTLAB_PRIMARY_IMAGE_HOST/images/editions/small/$id"
            }

            val parsedSeries = SeriesMetadataParser.parse(rawTitle = rawTitle)

            workTypeEng to BookMetadataCandidate(
                id = "fantlab:$workId",
                source = BookMetadataSource.FANTLAB,
                title = parsedSeries.cleanTitle,
                author = author,
                description = null,
                series = parsedSeries.series,
                seriesNumber = parsedSeries.seriesNumber,
                publishedYear = year,
                language = if (preferCyrillic && rusTitle != null) "ru" else null,
                coverPreviewUrl = previewUrl,
                coverHdUrls = hdUrls,
                fantLabWorkId = workId,
                isAudiobookResult = false,
                editionCount = (markCount / 25).coerceAtLeast(if (markCount > 0) 1 else 0)
            )
        }

        val filtered = allItems.filterNot { (type, _) -> type in excludedWorkTypes }
        val finalPool = if (filtered.isNotEmpty()) filtered else allItems
        return finalPool.take(FANTLAB_MAX_RESULTS).map { it.second }
    }

    internal fun parseWorkResponse(json: String): FantLabWorkEnrichment? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return null

        val description = SeriesMetadataParser.cleanHtmlDescription(
            root.stringOrNull("work_description")
        )

        val imagePath = root.stringOrNull("image")?.trim()?.takeIf { it.startsWith("/") }
        val hdUrls = imagePath?.let { path ->
            listOf(
                "$FANTLAB_PRIMARY_IMAGE_HOST$path",
                "$FANTLAB_FALLBACK_IMAGE_HOST$path"
            )
        }.orEmpty()

        val rootSagaName = root.objectOrNull("work_root_saga")
            ?.stringOrNull("work_name")
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val parentCycleName = root.objectOrNull("parents")
            ?.getAsJsonArray("cycles")
            ?.firstOrNull()
            ?.asJsonObjectOrNull()
            ?.stringOrNull("work_name")
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        return FantLabWorkEnrichment(
            description = description,
            series = parentCycleName ?: rootSagaName,
            coverHdUrls = hdUrls
        )
    }
}
