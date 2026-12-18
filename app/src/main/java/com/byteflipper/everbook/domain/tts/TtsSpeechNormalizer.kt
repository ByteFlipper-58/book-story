package com.byteflipper.everbook.domain.tts

/** Carries source coordinates through every replacement, including subsequent replacements. */
internal class TtsSpeechNormalizer {
    internal data class Text(val value: String, val starts: IntArray, val ends: IntArray) {
        fun slice(start: Int, end: Int): Text = if (start == 0 && end == value.length) this else Text(
            value.substring(start, end), starts.copyOfRange(start, end), ends.copyOfRange(start, end)
        )

        fun mapping(rawOffset: Int): TtsTextMapping {
            val spans = mutableListOf<TtsSourceSpan>()
            var index = 0
            while (index < value.length) {
                val first = index
                val identity = ends[index] == starts[index] + 1
                index++
                while (index < value.length && if (identity) {
                        starts[index] == starts[index - 1] + 1 && ends[index] == starts[index] + 1
                    } else {
                        starts[index] == starts[first] && ends[index] == ends[first]
                    }
                ) index++
                spans += TtsSourceSpan(first, index, rawOffset + starts[first], rawOffset + ends[index - 1], identity)
            }
            return TtsTextMapping(spans)
        }
    }

    fun normalize(raw: String, checkCancellation: () -> Unit = {}): Text {
        var text = Text(raw, IntArray(raw.length) {
            if (it % 4096 == 0) checkCancellation()
            it
        }, IntArray(raw.length) { it + 1 })
        for ((regex, replacement) in replacements) {
            checkCancellation()
            text = replace(text, regex, replacement, checkCancellation)
        }
        val start = text.value.indexOfFirst { !it.isWhitespace() }
        if (start < 0) return Text("", IntArray(0), IntArray(0))
        text = text.slice(start, text.value.indexOfLast { !it.isWhitespace() } + 1)
        if (text.value.last().let { it.isLetterOrDigit() || it in "»\"')" }) {
            val boundary = text.ends.last()
            text = Text(text.value + ".", text.starts + boundary, text.ends + boundary)
        }
        return text
    }

    private fun replace(
        input: Text, regex: Regex, replacement: (MatchResult) -> String,
        checkCancellation: () -> Unit
    ): Text {
        val matches = regex.findAll(input.value).toList()
        if (matches.isEmpty()) return input
        val replacements = matches.map {
            checkCancellation()
            replacement(it)
        }
        val length = input.value.length + matches.indices.sumOf {
            replacements[it].length - matches[it].value.length
        }
        val value = StringBuilder(length)
        val starts = IntArray(length)
        val ends = IntArray(length)
        var outputOffset = 0
        fun appendOriginal(start: Int, end: Int) {
            checkCancellation()
            value.append(input.value, start, end)
            input.starts.copyInto(starts, outputOffset, start, end)
            input.ends.copyInto(ends, outputOffset, start, end)
            outputOffset += end - start
        }
        var cursor = 0
        for ((index, match) in matches.withIndex()) {
            checkCancellation()
            appendOriginal(cursor, match.range.first)
            val replaced = replacements[index]
            value.append(replaced)
            starts.fill(input.starts[match.range.first], outputOffset, outputOffset + replaced.length)
            ends.fill(input.ends[match.range.last], outputOffset, outputOffset + replaced.length)
            outputOffset += replaced.length
            cursor = match.range.last + 1
        }
        appendOriginal(cursor, input.value.length)
        return Text(value.toString(), starts, ends)
    }

    private companion object {
        val replacements: List<Pair<Regex, (MatchResult) -> String>> = listOf(
            Regex("\\[\\d{1,4}\\]|\\{\\d{1,4}\\}") to { "" },
            Regex("https?://\\S+", RegexOption.IGNORE_CASE) to { " " },
            Regex("[*\\-_=~]{3,}") to { " " },
            // Explicit Unicode boundaries behave identically on Android and desktop JDKs.
            Regex("(?<![\\p{L}\\p{N}_])и\\s+т\\.?\\s*д\\.?(?=\\s|$|[,;!?])", RegexOption.IGNORE_CASE) to { "и так далее" },
            Regex("(?<![\\p{L}\\p{N}_])и\\s+т\\.?\\s*п\\.?(?=\\s|$|[,;!?])", RegexOption.IGNORE_CASE) to { "и тому подобное" },
            Regex("(?<![\\p{L}\\p{N}_])т(?:\\.\\s*|\\s+)е\\.?(?=\\s|$|[,;!?])", RegexOption.IGNORE_CASE) to { "то есть" },
            Regex("(?<![\\p{L}\\p{N}_])т(?:\\.\\s*|\\s+)к\\.?(?=\\s|$|[,;!?])", RegexOption.IGNORE_CASE) to { "так как" },
            Regex("([!?,.])\\1{2,}") to { it.value.first().toString() },
            Regex("\\s{2,}") to { " " }
        )
    }
}
