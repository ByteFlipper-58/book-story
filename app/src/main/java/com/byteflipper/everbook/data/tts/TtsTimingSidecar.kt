package com.byteflipper.everbook.data.tts

import com.byteflipper.everbook.domain.tts.TtsWordTiming
import com.byteflipper.everbook.domain.tts.ttsTextKey
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

/** Explicit disk keys survive R8. Missing/evicted/corrupt metadata never invalidates audio. */
internal object TtsTimingSidecar {
    fun file(audio: File) = File(audio.path + ".timings")

    fun write(audio: File, text: String, timings: List<TtsWordTiming>) {
        val json = JsonObject().apply {
            addProperty("textKey", ttsTextKey(text))
            add("words", JsonArray().apply {
                timings.forEach { word ->
                    add(JsonObject().apply {
                        addProperty("word", word.word)
                        addProperty("start", word.startMs)
                        addProperty("end", word.endMs)
                        addProperty("from", word.charStart)
                        addProperty("to", word.charEnd)
                    })
                }
            })
        }
        val target = file(audio)
        val temp = File(target.path + ".tmp")
        try {
            temp.writeText(json.toString())
            check(temp.renameTo(target)) { "Cannot commit TTS timings" }
        } finally {
            temp.delete()
        }
    }

    fun read(audio: File, text: String): List<TtsWordTiming> = runCatching {
        val sidecar = file(audio)
        if (!sidecar.exists() || sidecar.length() > 2 * 1024 * 1024) return emptyList()
        val obj = JsonParser.parseString(sidecar.readText()).asJsonObject
        require(obj.get("textKey").asString == ttsTextKey(text))
        val words = obj.getAsJsonArray("words").map { item ->
            val word = item.asJsonObject
            TtsWordTiming(word.get("word").asString, word.get("start").asLong,
                word.get("end").asLong, word.get("from").asInt, word.get("to").asInt)
        }
        var lastStart = -1L
        var lastEndChar = 0
        words.forEach {
            require(it.startMs >= 0 && it.startMs >= lastStart && it.endMs >= it.startMs &&
                it.charStart >= lastEndChar && it.charEnd > it.charStart && it.charEnd <= text.length)
            lastStart = it.startMs
            lastEndChar = it.charEnd
        }
        words
    }.getOrDefault(emptyList())
}
