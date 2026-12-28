package com.byteflipper.everbook.data.tts

import com.byteflipper.everbook.domain.tts.TtsWordTiming
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.BufferedReader
import java.io.OutputStream
import java.util.Base64
import kotlin.math.roundToLong

/** Fish SSE: audio is append-only; cumulative alignment snapshots replace by chunk_seq. */
internal class FishTimestampStream {
    private val chunks = sortedMapOf<Int, JsonObject>()

    fun read(
        reader: BufferedReader, output: OutputStream, text: String,
        checkCancellation: () -> Unit = {}
    ): List<TtsWordTiming> {
        val data = StringBuilder()
        fun dispatch() {
            if (data.isEmpty()) return
            val payload = data.toString()
            data.clear()
            if (payload == "[DONE]") return
            val event = JsonParser.parseString(payload).asJsonObject
            check(!event.has("error")) { "Fish Audio timestamp stream failed" }
            event.get("audio_base64")?.asString?.takeIf { it.isNotEmpty() }?.let {
                output.write(Base64.getDecoder().decode(it))
            }
            val sequence = event.get("chunk_seq")?.asInt ?: return
            check(sequence in 0..10_000) { "Invalid Fish chunk sequence" }
            // A null alignment is "unchanged", not "erase the previous snapshot".
            if (event.get("alignment")?.isJsonObject == true) chunks[sequence] = event
        }
        while (true) {
            checkCancellation()
            val line = reader.readLine() ?: break
            if (line.isEmpty()) dispatch()
            else if (line.startsWith("data:")) {
                if (data.isNotEmpty()) data.append('\n')
                data.append(line.substring(5).removePrefix(" "))
                check(data.length <= 4 * 1024 * 1024) { "Fish SSE event is too large" }
            }
        }
        dispatch()
        return runCatching { mapTimings(text) }.getOrDefault(emptyList())
    }

    private fun mapTimings(text: String): List<TtsWordTiming> {
        // Ignore punctuation/case, but never guess positions for rewritten numbers or words.
        val sourceIndices = mutableListOf<Int>()
        val normalized = buildString {
            text.forEachIndexed { index, char ->
                if (char.isLetterOrDigit()) {
                    append(char.lowercaseChar())
                    sourceIndices += index
                }
            }
        }
        var cursor = 0
        var lastStart = -1L
        val result = mutableListOf<TtsWordTiming>()
        for ((_, event) in chunks) {
            val offset = event.get("chunk_audio_offset_sec").asDouble
            val alignment = event.getAsJsonObject("alignment")
            val duration = alignment.get("audio_duration").asDouble
            require(offset.isFinite() && offset >= 0 && duration.isFinite() && duration >= 0)
            for (entry in alignment.getAsJsonArray("segments")) {
                val segment = entry.asJsonObject
                val word = segment.get("text").asString
                val letters = word.filter { it.isLetterOrDigit() }.lowercase()
                if (letters.isEmpty()) continue
                // Strict sequential matching prevents a repeated word jumping to a later occurrence.
                require(normalized.startsWith(letters, cursor))
                val start = segment.get("start").asDouble
                val end = segment.get("end").asDouble
                require(start.isFinite() && end.isFinite() && start >= 0 &&
                    end >= start && end <= duration + 0.05)
                val startMs = ((offset + start) * 1000).roundToLong()
                val endMs = ((offset + end) * 1000).roundToLong()
                require(startMs >= lastStart)
                val charStart = sourceIndices[cursor]
                cursor += letters.length
                var charEnd = sourceIndices[cursor - 1] + 1
                if (charEnd < text.length && Character.isLowSurrogate(text[charEnd])) charEnd++
                result += TtsWordTiming(word, startMs, endMs, charStart, charEnd)
                lastStart = startMs
            }
        }
        // Partial/mismatched alignment remains approximate rather than falsely "real".
        require(cursor == normalized.length)
        return result
    }
}
