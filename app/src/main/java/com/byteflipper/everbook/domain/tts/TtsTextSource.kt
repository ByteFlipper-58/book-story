package com.byteflipper.everbook.domain.tts

import com.byteflipper.everbook.domain.reader.ReaderText
import java.security.MessageDigest

/** Null translation ID means original, never "whichever translation is selected now". */
data class TtsTextSource(
    val translationId: Long? = null,
    val fingerprint: String = ""
)

internal fun ttsTextKey(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** Includes whitespace because resume coordinates refer to exact UTF-16 text. */
fun ttsSourceFingerprint(text: List<ReaderText>, checkCancellation: () -> Unit = {}): String {
    val digest = MessageDigest.getInstance("SHA-256")
    text.forEachIndexed { index, entry ->
        checkCancellation()
        val value = when (entry) {
            is ReaderText.Text -> "text:${entry.line.text}"
            is ReaderText.Chapter -> "chapter:${entry.title}"
            else -> "-"
        }
        digest.update("$index:${value.length}:$value\n".toByteArray(Charsets.UTF_8))
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun TtsEngineConfig.audioKey(): String =
    ttsTextKey("$providerId|$modelId|$localeTag|$voiceId|$rate|$pitch")
