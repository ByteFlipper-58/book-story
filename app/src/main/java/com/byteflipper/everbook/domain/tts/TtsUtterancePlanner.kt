/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.tts

import com.byteflipper.everbook.domain.reader.ReaderText
import javax.inject.Inject

/**
 * Builds speakable units from [ReaderText], splitting long paragraphs for system TTS stability.
 */
class TtsUtterancePlanner @Inject constructor() {

    fun buildUnits(
        text: List<ReaderText>,
        skipChapterTitles: Boolean = false,
        maxChars: Int = MAX_UTTERANCE_CHARS,
        checkCancellation: () -> Unit = {}
    ): List<TtsUtterance> {
        require(maxChars >= 2)
        val rawUnits = mutableListOf<TtsUtterance>()
        text.forEachIndexed { index, entry ->
            checkCancellation()
            when (entry) {
                is ReaderText.Chapter -> {
                    if (skipChapterTitles) return@forEachIndexed
                    val leadingOffset = entry.title.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                    val title = entry.title.trim()
                    if (title.isBlank()) return@forEachIndexed
                    rawUnits += splitText(
                        readerTextIndex = index,
                        kind = TtsUtteranceKind.CHAPTER,
                        text = title,
                        baseParagraphOffset = leadingOffset,
                        maxChars = maxChars,
                        checkCancellation = checkCancellation
                    )
                }

                is ReaderText.Text -> {
                    val raw = entry.line.text
                    val leadingOffset = raw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                    val body = raw.trim()
                    if (body.isBlank()) return@forEachIndexed
                    rawUnits += splitText(
                        readerTextIndex = index,
                        kind = TtsUtteranceKind.TEXT,
                        text = body,
                        baseParagraphOffset = leadingOffset,
                        maxChars = maxChars,
                        checkCancellation = checkCancellation
                    )
                }

                is ReaderText.Image,
                is ReaderText.Math,
                ReaderText.Separator -> Unit
            }
        }
        var accumulatedMs = 0L
        return rawUnits.map { unit ->
            checkCancellation()
            val durationMs = estimateBaseDurationMs(unit.text, unit.kind)
            val scheduled = unit.copy(
                baseDurationMs = durationMs,
                baseStartMs = accumulatedMs
            )
            accumulatedMs += durationMs
            scheduled
        }
    }

    fun findUnitIndexAtOrAfter(
        units: List<TtsUtterance>,
        readerTextIndex: Int
    ): Int {
        if (units.isEmpty()) return 0
        var low = 0
        var high = units.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (units[mid].readerTextIndex < readerTextIndex) low = mid + 1
            else high = mid
        }
        return low.coerceAtMost(units.lastIndex)
    }

    fun findUnitIndexAtPositionMs(
        units: List<TtsUtterance>,
        basePositionMs: Long
    ): Int {
        if (units.isEmpty()) return 0
        if (basePositionMs <= units.first().baseStartMs) return 0
        val last = units.last()
        if (basePositionMs >= last.baseStartMs + last.baseDurationMs) return units.lastIndex

        var low = 0
        var high = units.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val unit = units[mid]
            val start = unit.baseStartMs
            val end = start + unit.baseDurationMs
            when {
                basePositionMs < start -> high = mid - 1
                basePositionMs >= end -> low = mid + 1
                else -> return mid
            }
        }
        return low.coerceIn(0, units.lastIndex)
    }

    fun estimateBaseDurationMs(text: String, kind: TtsUtteranceKind): Long {
        if (text.isBlank()) return MIN_UTTERANCE_DURATION_MS
        var ms = 0L
        var prevSentenceEnd = false
        for (ch in text) {
            when {
                isCjkChar(ch) -> {
                    ms += 190L
                    prevSentenceEnd = false
                }

                ch.isLetter() -> {
                    ms += 66L
                    prevSentenceEnd = false
                }

                ch.isDigit() -> {
                    ms += 180L
                    prevSentenceEnd = false
                }

                ch == '.' || ch == '!' || ch == '?' || ch == '…' ||
                    ch == '。' || ch == '！' || ch == '？' -> {
                    if (!prevSentenceEnd) {
                        ms += 300L
                    }
                    prevSentenceEnd = true
                }

                ch == ',' || ch == ';' || ch == ':' || ch == '—' || ch == '–' -> {
                    ms += 150L
                    prevSentenceEnd = false
                }

                else -> {
                    prevSentenceEnd = false
                }
            }
        }
        ms += when (kind) {
            TtsUtteranceKind.CHAPTER -> 420L
            TtsUtteranceKind.TEXT -> 180L
        }
        return ms.coerceAtLeast(MIN_UTTERANCE_DURATION_MS)
    }

    private fun isCjkChar(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) ||
            (code in 0x3040..0x30FF) ||
            (code in 0xAC00..0xD7AF)
    }

    private fun splitText(
        readerTextIndex: Int,
        kind: TtsUtteranceKind,
        text: String,
        baseParagraphOffset: Int,
        maxChars: Int,
        checkCancellation: () -> Unit
    ): List<TtsUtterance> {
        val normalized = TtsSpeechNormalizer().normalize(text, checkCancellation)
        val chunks = mutableListOf<TtsUtterance>()
        var offset = 0
        var part = 0
        while (offset < normalized.value.length) {
            checkCancellation()
            var windowEnd = (offset + maxChars).coerceAtMost(normalized.value.length)
            if (windowEnd < normalized.value.length &&
                normalized.value[windowEnd - 1].isHighSurrogate() &&
                normalized.value[windowEnd].isLowSurrogate()
            ) windowEnd--
            val window = normalized.value.substring(offset, windowEnd)
            val end = if (windowEnd == normalized.value.length) windowEnd else {
                offset + (findSentenceBreak(window) ?: findWhitespaceBreak(window) ?: window.lastIndex) + 1
            }
            var trimmedEnd = end
            while (trimmedEnd > offset && normalized.value[trimmedEnd - 1].isWhitespace()) trimmedEnd--
            val slice = normalized.slice(offset, trimmedEnd)
            if (slice.value.any { it.isLetterOrDigit() }) {
                val mapping = slice.mapping(baseParagraphOffset)
                val range = checkNotNull(mapping.rawRange(0, slice.value.length))
                chunks += TtsUtterance(
                    id = utteranceId(readerTextIndex, part),
                    readerTextIndex = readerTextIndex,
                    kind = kind,
                    text = slice.value,
                    charOffsetInParagraph = range.start,
                    rawLength = range.end - range.start,
                    sourceMapping = mapping
                )
                part++
            }
            offset = end
            while (offset < normalized.value.length && normalized.value[offset].isWhitespace()) offset++
        }
        return chunks
    }

    private fun findSentenceBreak(window: String): Int? {
        val punctuation = charArrayOf('.', '!', '?', '…', '。', '！', '？')
        for (i in window.lastIndex downTo (window.length / 3).coerceAtLeast(0)) {
            if (window[i] in punctuation) return i
        }
        return null
    }

    private fun findWhitespaceBreak(window: String): Int? {
        for (i in window.lastIndex downTo (window.length / 2).coerceAtLeast(0)) {
            if (window[i].isWhitespace()) return i
        }
        return null
    }

    private fun utteranceId(readerTextIndex: Int, part: Int): String =
        "tts_${readerTextIndex}_$part"

    companion object {
        const val MAX_UTTERANCE_CHARS = 360
        const val MIN_UTTERANCE_DURATION_MS = 500L

    }
}
