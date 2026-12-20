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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val ITUNES_SEARCH_ENDPOINT = "https://itunes.apple.com/search"
private const val ITUNES_LIMIT = 15

@Singleton
class ItunesMetadataProvider @Inject constructor(
    private val transport: MetadataHttpTransport
) {
    private val artworkDimensionRegex = Regex("""/\d+x\d+(bb)?\.""")

    suspend fun search(request: BookMetadataSearchQuery): List<BookMetadataCandidate> {
        val cleanQuery = request.combinedQuery.trim()
        if (cleanQuery.isBlank()) return emptyList()

        val primaryMedia = if (request.preferAudiobooks) "audiobook" else "ebook"
        val fallbackMedia = if (request.preferAudiobooks) "ebook" else "audiobook"
        val countries = resolveCountryOrder(cleanQuery)

        val collected = linkedMapOf<String, BookMetadataCandidate>()
        var succeededOnce = false
        var lastError: Exception? = null

        // Query storefronts in parallel so Russian catalogs (KZ/US/RU) return quickly without sequential timeouts.
        val primaryOutcomes = coroutineScope {
            countries.map { country ->
                async {
                    try {
                        Result.success(queryStore(cleanQuery, primaryMedia, country))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }
        primaryOutcomes.forEach { outcome ->
            outcome.onSuccess { hits ->
                succeededOnce = true
                hits.forEach { collected.putIfAbsent(it.id, it) }
            }.onFailure { err ->
                if (err is Exception) lastError = err
            }
        }

        // Supplement with secondary media in parallel if primary returned few hits.
        if (collected.size < 3) {
            val secondaryOutcomes = coroutineScope {
                countries.take(2).map { country ->
                    async {
                        try {
                            Result.success(queryStore(cleanQuery, fallbackMedia, country))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                }.awaitAll()
            }
            secondaryOutcomes.forEach { outcome ->
                outcome.onSuccess { hits ->
                    succeededOnce = true
                    hits.forEach { collected.putIfAbsent(it.id, it) }
                }.onFailure { err ->
                    if (err is Exception) lastError = err
                }
            }
        }

        if (!succeededOnce && lastError != null) {
            throw lastError!!
        }

        return collected.values.toList()
    }

    private suspend fun queryStore(
        query: String,
        media: String,
        country: String
    ): List<BookMetadataCandidate> {
        val encodedTerm = URLEncoder.encode(query, Charsets.UTF_8.name())
        val url = "$ITUNES_SEARCH_ENDPOINT?term=$encodedTerm&media=$media&entity=$media&country=$country&limit=$ITUNES_LIMIT"
        val body = transport.getText(url)
        return parseResponse(body, defaultAudiobook = media == "audiobook")
    }

    internal fun parseResponse(
        json: String,
        defaultAudiobook: Boolean = false
    ): List<BookMetadataCandidate> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
            ?: return emptyList()
        val results = root.getAsJsonArray("results") ?: return emptyList()

        return results.mapNotNull { element ->
            val item = element.asJsonObjectOrNull() ?: return@mapNotNull null
            val wrapperType = item.stringOrNull("wrapperType")?.lowercase().orEmpty()
            val kind = item.stringOrNull("kind")?.lowercase().orEmpty()
            val isAudiobook = wrapperType == "audiobook" || (defaultAudiobook && kind != "ebook")

            val rawTitle = (if (isAudiobook) {
                item.stringOrNull("collectionName") ?: item.stringOrNull("trackName")
            } else {
                item.stringOrNull("trackName") ?: item.stringOrNull("collectionName")
            })?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null

            val itemId = item.stringOrNull("collectionId")
                ?: item.stringOrNull("trackId")
                ?: rawTitle.hashCode().toString()

            val author = item.stringOrNull("artistName")?.trim()?.takeIf { it.isNotBlank() }
            val description = SeriesMetadataParser.cleanHtmlDescription(
                item.stringOrNull("description")
            )
            val parsedSeries = SeriesMetadataParser.parse(rawTitle = rawTitle)

            val publishedYear = item.stringOrNull("releaseDate")
                ?.trim()
                ?.take(4)
                ?.takeIf { it.length == 4 && it.all(Char::isDigit) }

            val rawArtwork = (item.stringOrNull("artworkUrl100")
                ?: item.stringOrNull("artworkUrl60"))
                ?.trim()
                ?.replaceFirst("http://", "https://")
                ?.takeIf { it.isNotBlank() }

            val hdUrls = rawArtwork?.let(::buildHdArtworkUrls).orEmpty()
            val previewUrl = hdUrls.getOrNull(1) ?: rawArtwork

            BookMetadataCandidate(
                id = "itunes:${if (isAudiobook) "audio" else "ebook"}:$itemId",
                source = BookMetadataSource.ITUNES,
                title = parsedSeries.cleanTitle,
                author = author,
                description = description,
                series = parsedSeries.series,
                seriesNumber = parsedSeries.seriesNumber,
                publishedYear = publishedYear,
                coverPreviewUrl = previewUrl,
                coverHdUrls = hdUrls,
                isAudiobookResult = isAudiobook
            )
        }
    }

    internal fun buildHdArtworkUrls(baseArtworkUrl: String): List<String> {
        val normalized = baseArtworkUrl.trim().replaceFirst("http://", "https://")
        val hd1200 = artworkDimensionRegex.replace(normalized, "/1200x1200bb.")
        val hd600 = artworkDimensionRegex.replace(normalized, "/600x600bb.")
        return listOf(hd1200, hd600, normalized).distinct()
    }

    internal fun resolveCountryOrder(query: String): List<String> {
        val hasCyrillic = MetadataQuerySanitizer.hasCyrillic(query)
        val deviceCountry = Locale.getDefault().country.uppercase(Locale.ROOT)
        return buildList {
            if (hasCyrillic) {
                // RU + KZ cover Russian-language catalogs even when specific publishers are unavailable in RU.
                add("RU")
                add("KZ")
                add("US")
            } else {
                if (deviceCountry.length == 2 && deviceCountry !in setOf("US", "RU", "KZ")) {
                    add(deviceCountry)
                }
                add("US")
            }
        }.distinct()
    }
}
