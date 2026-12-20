/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser
import org.jsoup.safety.Safelist

data class ParsedSeriesInfo(
    val cleanTitle: String,
    val series: String? = null,
    val seriesNumber: String? = null
)

/**
 * Extracts structured (series, number) pairs from book titles/subtitles across English & Russian
 * conventions and sanitizes HTML descriptions from online catalogs.
 */
object SeriesMetadataParser {

    // Matches parenthetical series info at the end of a title or standalone subtitle, e.g.:
    // "(Dune Chronicles, Book 1)", "(The Witcher #2)", "(Ведьмак, книга 3)", "(Цикл «Дюна», том 1)"
    private val PAREN_SERIES_REGEX = Regex(
        """^(.*?)\s*[(\[]\s*([^)\]]+)\s*[)\]]\s*$"""
    )

    // Matches: "Series Name, Book 1", "Series Name #2.5", "Series Name, том 3", "Series Name №1"
    private val SERIES_WITH_NUMBER_REGEX = Regex(
        """(?iu)^(?:(?:цикл|серия|series)\s*[:\-–—]?\s*)?["«„']?(.+?)["»“']?\s*(?:[,:;–—-]?\s*(?:book|books|vol\.?|volume|part|pt\.?|no\.?|#|№|книга|кн\.?|том|т\.?|часть|ч\.?)\s*#?\s*(\d+(?:[.,]\d+)?(?:\s*[-–]\s*\d+)?))\s*$"""
    )

    // Matches: "Book 1 of The Dune Chronicles", "Book 2 in the Witcher Series", "Книга 1 цикла Ведьмак"
    private val NUMBER_BEFORE_SERIES_REGEX = Regex(
        """(?iu)^(?:book|vol\.?|volume|part|книга|том|часть)\s*#?\s*(\d+(?:[.,]\d+)?)\s+(?:of|in|from|цикла|серии|из\s+цикла|из\s+серии)\s+(?:the\s+)?["«„']?(.+?)["»“']?(?:\s+(?:series))?\s*$"""
    )

    // Matches explicit Russian/English label without number: "(Цикл: Ведьмак)" or "(Серия «Дюна»)"
    private val EXPLICIT_SERIES_NO_NUMBER_REGEX = Regex(
        """(?iu)^(?:цикл|серия|series)\s*[:\-–—]?\s*["«„']?(.+?)["»“']?\s*$"""
    )

    // Suffix audiobook markers we should strip cleanly from iTunes titles without confusing them with series
    private val EDITION_PAREN_REGEX = Regex(
        """(?iu)\s*[(\[]\s*(?:unabridged|abridged|audiobook|audio\s*book|аудиокнига|полная\s*версия)\s*[)\]]\s*$"""
    )

    private val SERIES_SUFFIX_NOISE_REGEX = Regex(
        """(?iu)\s+(?:series|novels|books)$"""
    )

    fun parse(
        rawTitle: String,
        rawSubtitle: String? = null,
        explicitSeries: String? = null,
        explicitNumber: String? = null
    ): ParsedSeriesInfo {
        var workingTitle = rawTitle.trim()
        // Strip trailing "(Unabridged)" / "(Аудиокнига)" tags repeatedly so series parens underneath are visible
        while (true) {
            val stripped = EDITION_PAREN_REGEX.replace(workingTitle, "").trim()
            if (stripped == workingTitle || stripped.isBlank()) break
            workingTitle = stripped
        }

        val normalizedExplicitSeries = explicitSeries
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let(::cleanSeriesName)
        val normalizedExplicitNumber = normalizeNumber(explicitNumber)

        if (normalizedExplicitSeries != null) {
            // Still remove a matching parenthetical from the title if present
            val fromTitle = extractFromParenthetical(workingTitle)
            val clean = if (fromTitle != null && fromTitle.cleanTitle.isNotBlank()) {
                fromTitle.cleanTitle
            } else {
                workingTitle
            }
            return ParsedSeriesInfo(
                cleanTitle = clean,
                series = normalizedExplicitSeries,
                seriesNumber = normalizedExplicitNumber ?: fromTitle?.seriesNumber
            )
        }

        // 1. Try parenthetical in the title: "Title (Series, Book 1)"
        extractFromParenthetical(workingTitle)?.let { parsed ->
            return parsed
        }

        // 2. Try colon-separated title: "Dune: Book 1 of the Dune Chronicles"
        if (workingTitle.contains(':')) {
            val head = workingTitle.substringBefore(':').trim()
            val tail = workingTitle.substringAfter(':').trim()
            parseSeriesFragment(tail)?.let { (series, number) ->
                if (head.isNotBlank()) {
                    return ParsedSeriesInfo(
                        cleanTitle = head,
                        series = series,
                        seriesNumber = number
                    )
                }
            }
        }

        // 3. Try subtitle if provided
        val cleanSubtitle = rawSubtitle?.trim()?.takeIf { it.isNotBlank() }
        if (cleanSubtitle != null) {
            parseSeriesFragment(cleanSubtitle)?.let { (series, number) ->
                return ParsedSeriesInfo(
                    cleanTitle = workingTitle,
                    series = series,
                    seriesNumber = number
                )
            }
        }

        return ParsedSeriesInfo(cleanTitle = workingTitle)
    }

    fun parseSeriesFragment(fragment: String): Pair<String, String?>? {
        val trimmed = fragment.trim().trim('(', ')', '[', ']')
        if (trimmed.length < 2) return null

        NUMBER_BEFORE_SERIES_REGEX.matchEntire(trimmed)?.let { match ->
            val number = normalizeNumber(match.groupValues[1])
            val series = cleanSeriesName(match.groupValues[2])
            if (series.isNotBlank()) return series to number
        }

        SERIES_WITH_NUMBER_REGEX.matchEntire(trimmed)?.let { match ->
            val series = cleanSeriesName(match.groupValues[1])
            val number = normalizeNumber(match.groupValues[2])
            if (series.isNotBlank() && !isNoiseSeriesName(series)) {
                return series to number
            }
        }

        EXPLICIT_SERIES_NO_NUMBER_REGEX.matchEntire(trimmed)?.let { match ->
            val series = cleanSeriesName(match.groupValues[1])
            if (series.isNotBlank() && !isNoiseSeriesName(series)) {
                return series to null
            }
        }

        return null
    }

    fun cleanHtmlDescription(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val looksLikeHtml = raw.contains('<') && raw.contains('>')
        val plain = if (looksLikeHtml) {
            val doc = Jsoup.parseBodyFragment(raw)
            doc.outputSettings(Document.OutputSettings().prettyPrint(false))
            doc.select("br").before("\\n")
            doc.select("p, li").prepend("\\n\\n")
            val stripped = Jsoup.clean(
                doc.body().html(),
                "",
                Safelist.none(),
                Document.OutputSettings().prettyPrint(false)
            )
            Parser.unescapeEntities(stripped, false).replace("\\n", "\n")
        } else {
            Parser.unescapeEntities(raw, false)
        }

        return plain
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()
            .map { it.trim() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun extractFromParenthetical(title: String): ParsedSeriesInfo? {
        val match = PAREN_SERIES_REGEX.matchEntire(title) ?: return null
        val baseTitle = match.groupValues[1].trim().trimEnd(':', '-', '–', '—')
        val inside = match.groupValues[2].trim()
        if (baseTitle.isBlank()) return null

        val parsed = parseSeriesFragment(inside) ?: return null
        return ParsedSeriesInfo(
            cleanTitle = baseTitle,
            series = parsed.first,
            seriesNumber = parsed.second
        )
    }

    private fun cleanSeriesName(raw: String): String {
        return raw
            .trim()
            .trim('"', '\'', '«', '»', '„', '“', ',', ':', ';', '-', '–', '—')
            .let { SERIES_SUFFIX_NOISE_REGEX.replace(it, "") }
            .trim()
    }

    private fun normalizeNumber(raw: String?): String? {
        val cleaned = raw
            ?.trim()
            ?.replace(',', '.')
            ?.replace(Regex("""\s+"""), "")
            ?.removeSuffix(".0")
            ?.takeIf { it.isNotBlank() }
        return cleaned
    }

    private fun isNoiseSeriesName(name: String): Boolean {
        val lower = name.lowercase()
        return lower in setOf(
            "edition",
            "ed",
            "revised",
            "anniversary",
            "unabridged",
            "abridged",
            "audiobook",
            "издание",
            "том",
            "книга"
        )
    }
}
