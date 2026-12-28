/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import java.text.Normalizer
import java.util.Locale

data class SanitizedMetadataQuery(
    val titleQuery: String,
    val authorQuery: String?,
    val isbnHint: String? = null
) {
    /** Combined representation for callers expecting a single string. */
    val query: String
        get() = when {
            titleQuery.isBlank() -> authorQuery.orEmpty()
            authorQuery.isNullOrBlank() -> titleQuery
            titleQuery.contains(authorQuery, ignoreCase = true) -> titleQuery
            else -> "$titleQuery $authorQuery"
        }

    val authorHint: String?
        get() = authorQuery
}

/**
 * Cleans noisy local filenames (TXT, PDF, folder MP3 audiobooks) into crisp separate
 * title and author fields for accurate structured queries across Google Books, OpenLibrary, and iTunes.
 */
object MetadataQuerySanitizer {

    private val FILE_EXTENSION_REGEX = Regex(
        """(?iu)(?:\.fb2\.zip|\.(?:epub|fb2|pdf|txt|html?|md|mp3|m4b|m4a|ogg|opus|flac|aac|wav|zip|rar|7z))$"""
    )

    private val BRACKET_NOISE_REGEX = Regex(
        """(?iu)[\[(]\s*(?:audiobook|audio\s*book|аудиокнига|аудиоспектакль|unabridged|abridged|полная\s*версия|mp3|m4b|flac|fb2|epub|pdf|txt|djvu|cbr|cbz|flibusta|litres|read\s+by\b[^)\]]*|читает\b[^)\]]*|озвучка\b[^)\]]*|исп\.?\b[^)\]]*|\d+\s*kbps|\d{3,4}\s*кбит[^)\]]*|\d{4})\s*[\])]"""
    )

    private val TRAILING_NOISE_WORDS_REGEX = Regex(
        """(?iu)(?:\s+[-–—]?\s*(?:audiobook|audio\s*book|аудиокнига|unabridged|abridged|mp3|m4b|flac|fb2|epub|pdf|txt|\d+\s*kbps))+\s*$"""
    )

    private val LEADING_TRACK_INDEX_REGEX = Regex("""^\s*\d{1,3}\s*(?:[._\-–—]+|\))\s*(?=\p{L})""")

    private val SEPARATOR_DOTS_REGEX = Regex("""(?<=\p{L}|\d)\.(?=\p{L})""")

    private val ISBN_13_REGEX = Regex("""(?<!\d)(97[89][-\s]?\d(?:[-\s]?\d){9})(?!\d)""")

    private val MULTISPACE_REGEX = Regex("""\s{2,}""")

    fun buildInitialQuery(
        rawTitle: String,
        rawAuthor: String?,
        rawDescription: String? = null
    ): SanitizedMetadataQuery {
        val isbn = extractIsbn(rawTitle) ?: rawDescription?.let(::extractIsbn)

        var cleanAuthor = rawAuthor
            ?.trim()
            ?.takeIf { it.isNotBlank() && !isPlaceholderAuthor(it) }
            ?.replace('_', ' ')
            ?.let { BRACKET_NOISE_REGEX.replace(it, " ") }
            ?.replace(MULTISPACE_REGEX, " ")
            ?.trim(' ', '-', '–', '—', '.', ',')
            ?.takeIf { it.isNotBlank() && !isPlaceholderAuthor(it) }

        var cleanedTitle = rawTitle.trim()
        cleanedTitle = FILE_EXTENSION_REGEX.replace(cleanedTitle, "")
        cleanedTitle = LEADING_TRACK_INDEX_REGEX.replace(cleanedTitle, "")
        cleanedTitle = cleanedTitle.replace('_', ' ')
        // Convert dot-separated filenames like "Frank.Herbert.Dune" without breaking initials like "J. R. R."
        if (!cleanedTitle.contains(' ') && cleanedTitle.count { it == '.' } >= 2) {
            cleanedTitle = SEPARATOR_DOTS_REGEX.replace(cleanedTitle, " ")
        }
        cleanedTitle = BRACKET_NOISE_REGEX.replace(cleanedTitle, " ")
        cleanedTitle = TRAILING_NOISE_WORDS_REGEX.replace(cleanedTitle, "")
        cleanedTitle = LEADING_TRACK_INDEX_REGEX.replace(cleanedTitle, "")
        cleanedTitle = cleanedTitle.replace(MULTISPACE_REGEX, " ").trim(' ', '-', '–', '—', '.', ',')

        // If author is embedded in "Author - Title" format and author is unknown, split them cleanly.
        if (cleanAuthor == null) {
            val splitMatch = Regex("""^(.{2,45}?)\s+[–—-]\s+(.{2,})$""").matchEntire(cleanedTitle)
            if (splitMatch != null) {
                val left = splitMatch.groupValues[1].trim()
                val right = splitMatch.groupValues[2].trim()
                val leftWords = left.split(' ').filter { it.isNotBlank() }
                if (leftWords.size in 1..4 && left.none { it.isDigit() }) {
                    cleanAuthor = left
                    cleanedTitle = right
                }
            }
        } else {
            // If author is already known AND duplicated at the start/end of the title (e.g. "Frank Herbert - Dune"),
            // strip the duplicated author from the title so structured `intitle:` queries stay pinpoint accurate.
            val authorNorm = normalizeForMatch(cleanAuthor)
            val prefixMatch = Regex("""^(.{2,50}?)\s+[–—-]\s+(.{2,})$""").matchEntire(cleanedTitle)
            if (prefixMatch != null) {
                val leftNorm = normalizeForMatch(prefixMatch.groupValues[1])
                val rightNorm = normalizeForMatch(prefixMatch.groupValues[2])
                if (leftNorm == authorNorm && rightNorm.isNotBlank()) {
                    cleanedTitle = prefixMatch.groupValues[2].trim()
                } else if (rightNorm == authorNorm && leftNorm.isNotBlank()) {
                    cleanedTitle = prefixMatch.groupValues[1].trim()
                }
            }
        }

        // Remove any lingering trailing series/edition parens in messy filenames when title remains substantial
        val seriesStripped = SeriesMetadataParser.parse(cleanedTitle)
        if (seriesStripped.series != null && seriesStripped.cleanTitle.length >= 2) {
            cleanedTitle = seriesStripped.cleanTitle
        }

        return SanitizedMetadataQuery(
            titleQuery = cleanedTitle.ifBlank { rawTitle.trim() },
            authorQuery = cleanAuthor,
            isbnHint = isbn
        )
    }

    fun extractIsbn(text: String): String? {
        val match = ISBN_13_REGEX.find(text) ?: return null
        val digits = match.groupValues[1].filter(Char::isDigit)
        return digits.takeIf { it.length == 13 }
    }

    /**
     * Normalizes text for cross-language matching: lowercases, folds Russian `ё -> е`,
     * strips Latin diacritics, and removes punctuation.
     */
    fun normalizeForMatch(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val noDiacritics = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            val type = Character.getType(ch)
            if (type == Character.NON_SPACING_MARK.toInt()) continue
            noDiacritics.append(if (ch == 'ё') 'е' else ch)
        }
        return noDiacritics.toString()
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
    }

    private val STOP_WORDS = setOf(
        "the", "a", "an", "of", "in", "on", "at", "to", "for", "and", "or", "by", "from", "with",
        "и", "в", "во", "на", "по", "о", "об", "от", "до", "из", "к", "с", "со", "у", "за",
        "под", "над", "не", "но", "или", "для", "про"
    )

    fun tokenizeNormalized(text: String): List<String> =
        normalizeForMatch(text)
            .split(' ')
            .filter { it.length >= 2 }

    fun significantTokens(text: String): List<String> {
        val all = tokenizeNormalized(text)
        val filtered = all.filterNot { it in STOP_WORDS }
        return if (filtered.isNotEmpty()) filtered else all
    }

    fun hasCyrillic(text: String): Boolean =
        text.any { it in '\u0400'..'\u04FF' }

    /**
     * Converts Cyrillic & Latin text into a shared phonetic Latin key so cross-script author/title
     * checks match ("Фрэнк Герберт" <-> "Frank Herbert", "Сапковский" <-> "Sapkowski") while
     * still cleanly rejecting unrelated authors.
     */
    fun toPhoneticKey(text: String): String {
        val normalized = normalizeForMatch(text)
        val sb = StringBuilder(normalized.length + 8)
        for (ch in normalized) {
            when (ch) {
                'а' -> sb.append('a')
                'б' -> sb.append('b')
                'в' -> sb.append('v')
                'г' -> sb.append('g')
                'д' -> sb.append('d')
                'е', 'ё', 'э' -> sb.append('e')
                'ж' -> sb.append("zh")
                'з' -> sb.append('z')
                'и', 'й', 'ы' -> sb.append('i')
                'к' -> sb.append('k')
                'л' -> sb.append('l')
                'м' -> sb.append('m')
                'н' -> sb.append('n')
                'о' -> sb.append('o')
                'п' -> sb.append('p')
                'р' -> sb.append('r')
                'с' -> sb.append('s')
                'т' -> sb.append('t')
                'у', 'ю' -> sb.append('u')
                'ф' -> sb.append('f')
                'х' -> sb.append('h')
                'ц' -> sb.append("ts")
                'ч' -> sb.append("ch")
                'ш', 'щ' -> sb.append("sh")
                'я' -> sb.append('a')
                'ъ', 'ь' -> Unit
                'w' -> sb.append('v')
                'y' -> sb.append('i')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace("ph", "f")
            .replace("ck", "k")
            .replace("ii", "i")
            .replace("ee", "i")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    private fun isPlaceholderAuthor(author: String): Boolean {
        val lower = author.trim().lowercase(Locale.ROOT)
        return lower in setOf(
            "unknown",
            "unknown author",
            "неизвестно",
            "неизвестный",
            "неизвестный автор",
            "автор неизвестен",
            "n/a",
            "none",
            "various",
            "various artists"
        )
    }
}
