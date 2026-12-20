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
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

private const val AUDIBLE_CATALOG_ENDPOINT = "https://api.audible.com/1.0/catalog/products"
private const val AUDIBLE_NUM_RESULTS = 12
private const val AUDIBLE_RESPONSE_GROUPS = "contributors,product_desc,product_extended_attrs,media,series"
private const val AUDIBLE_IMAGE_SIZES = "500,1024"

@Singleton
class AudibleMetadataProvider @Inject constructor(
    private val transport: MetadataHttpTransport
) {
    suspend fun search(request: BookMetadataSearchQuery): List<BookMetadataCandidate> {
        val cleanTitle = request.query.trim()
        val cleanAuthor = request.authorHint?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.isBlank() && cleanAuthor.isNullOrBlank()) return emptyList()

        val collected = linkedMapOf<String, BookMetadataCandidate>()

        // 1. Structured title + author parameters for high precision.
        val structuredParams = buildList {
            if (cleanTitle.isNotBlank()) add("title=${encode(cleanTitle)}")
            if (cleanAuthor != null) add("author=${encode(cleanAuthor)}")
        }.joinToString("&")

        if (structuredParams.isNotBlank()) {
            val hits = queryCatalog(structuredParams)
            hits.forEach { collected.putIfAbsent(it.id, it) }
        }

        // 2. Fallback to broad keywords when structured query returns few hits.
        if (collected.size < 3) {
            val combined = request.combinedQuery.trim()
            if (combined.isNotBlank()) {
                val fallbackHits = optionalLookup { queryCatalog("keywords=${encode(combined)}") }
                    .orEmpty()
                fallbackHits.forEach { collected.putIfAbsent(it.id, it) }
            }
        }

        return collected.values.toList()
    }

    private suspend fun queryCatalog(queryParams: String): List<BookMetadataCandidate> {
        val url = "$AUDIBLE_CATALOG_ENDPOINT?$queryParams&num_results=$AUDIBLE_NUM_RESULTS" +
            "&response_groups=$AUDIBLE_RESPONSE_GROUPS&image_sizes=$AUDIBLE_IMAGE_SIZES"
        val body = transport.getText(url)
        return parseResponse(body)
    }

    internal fun parseResponse(json: String): List<BookMetadataCandidate> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return emptyList()
        val products = root.getAsJsonArray("products") ?: return emptyList()

        return products.mapNotNull { element ->
            val product = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val asin = product.stringOrNull("asin")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val rawTitle = product.stringOrNull("title")?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val subtitle = product.stringOrNull("subtitle")?.trim()?.takeIf { it.isNotBlank() }

            val authors = product.getAsJsonArray("authors")
                ?.mapNotNull { it.asJsonObjectOrNull()?.stringOrNull("name")?.trim()?.takeIf { n -> n.isNotBlank() } }
                ?.distinct()
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }

            val description = SeriesMetadataParser.cleanHtmlDescription(
                product.stringOrNull("publisher_summary")
                    ?: product.stringOrNull("merchandising_summary")
            )

            val nativeSeries = extractPrimarySeries(product)
            val parsedSeries = SeriesMetadataParser.parse(
                rawTitle = rawTitle,
                rawSubtitle = subtitle,
                explicitSeries = nativeSeries?.first,
                explicitNumber = nativeSeries?.second
            )

            val images = product.objectOrNull("product_images")
            val img1024 = images?.stringOrNull("1024")?.trim()?.replaceFirst("http://", "https://")
            val img500 = images?.stringOrNull("500")?.trim()?.replaceFirst("http://", "https://")
            val hdUrls = listOfNotNull(img1024, img500).distinct()
            val previewUrl = img500 ?: img1024

            val publishedYear = (product.stringOrNull("release_date")
                ?: product.stringOrNull("issue_date"))
                ?.trim()
                ?.take(4)
                ?.takeIf { it.length == 4 && it.all(Char::isDigit) }

            val language = product.stringOrNull("language")?.trim()?.takeIf { it.isNotBlank() }

            BookMetadataCandidate(
                id = "audible:$asin",
                source = BookMetadataSource.AUDIBLE,
                title = parsedSeries.cleanTitle,
                author = authors,
                description = description,
                series = parsedSeries.series,
                seriesNumber = parsedSeries.seriesNumber,
                publishedYear = publishedYear,
                language = language,
                coverPreviewUrl = previewUrl,
                coverHdUrls = hdUrls,
                isAudiobookResult = true
            )
        }
    }

    private fun extractPrimarySeries(product: JsonObject): Pair<String, String?>? {
        val seriesArray = product.getAsJsonArray("series") ?: return null
        val parsedEntries = seriesArray.mapNotNull { el ->
            val obj = el.asJsonObjectOrNull() ?: return@mapNotNull null
            val name = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val sequence = obj.stringOrNull("sequence")?.trim()?.takeIf { it.isNotBlank() }
            name to sequence
        }
        if (parsedEntries.isEmpty()) return null
        // Audible sometimes lists both a broad chronological reading-order sequence (#12) and the core series (#1);
        // preferring the lowest numeric sequence reliably selects the main series.
        return parsedEntries.minByOrNull { (_, seq) ->
            seq?.toDoubleOrNull() ?: Double.MAX_VALUE
        } ?: parsedEntries.first()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
