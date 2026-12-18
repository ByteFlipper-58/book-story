package com.byteflipper.everbook.domain.tts

/** UTF-16 offsets, like Android TTS and Compose text ranges. End is exclusive. */
data class TtsTextRange(val start: Int, val end: Int)

data class TtsSourceSpan(
    val spokenStart: Int,
    val spokenEnd: Int,
    val rawStart: Int,
    val rawEnd: Int,
    val identity: Boolean
)

/** Compact runs: ordinary text costs one span, expanded abbreviations one more. */
data class TtsTextMapping(val spans: List<TtsSourceSpan>) {
    fun rawRange(start: Int, end: Int): TtsTextRange? {
        if (start == end) {
            val span = spans.firstOrNull { it.spokenEnd > start }
                ?: return spans.lastOrNull()?.let { TtsTextRange(it.rawEnd, it.rawEnd) }
            val offset = if (span.identity) {
                span.rawStart + (start - span.spokenStart).coerceAtLeast(0)
            } else span.rawStart
            return TtsTextRange(offset, offset)
        }
        val first = spans.firstOrNull { it.spokenEnd > start && it.spokenStart < end } ?: return null
        val last = spans.last { it.spokenEnd > start && it.spokenStart < end }
        return TtsTextRange(
            if (first.identity) first.rawStart + (start - first.spokenStart).coerceAtLeast(0) else first.rawStart,
            if (last.identity) last.rawStart + (end.coerceAtMost(last.spokenEnd) - last.spokenStart) else last.rawEnd
        )
    }

    fun spokenOffset(rawOffset: Int): Int {
        val span = spans.firstOrNull { it.rawEnd > rawOffset } ?: return spans.lastOrNull()?.spokenEnd ?: 0
        return if (span.identity) {
            span.spokenStart + (rawOffset - span.rawStart).coerceIn(0, span.spokenEnd - span.spokenStart)
        } else span.spokenStart
    }
}
