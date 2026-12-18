package com.byteflipper.everbook.data.tts

import com.byteflipper.everbook.domain.tts.TtsWordTiming
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FishTimestampStreamTest {
    private fun read(text: String, vararg events: String): Pair<String, List<TtsWordTiming>> {
        val output = ByteArrayOutputStream()
        val sse = events.joinToString("\r\n\r\n") { "data: $it" } + "\r\n\r\n"
        val words = FishTimestampStream().read(sse.reader().buffered(), output, text)
        return output.toString("UTF-8") to words
    }

    private fun event(seq: Int, offset: Double, audio: String, segments: String) =
        """{"audio_base64":"$audio","chunk_seq":$seq,"chunk_audio_offset_sec":$offset,"alignment":$segments}"""

    @Test fun audioAppendsButCumulativeSnapshotsReplaceAndChunkOffsetsApply() {
        val (audio, words) = read("One two.",
            event(0, 0.0, "QQ==", """{"audio_duration":1,"segments":[{"text":"One","start":0,"end":0.9}]}"""),
            event(0, 0.0, "Qg==", """{"audio_duration":1,"segments":[{"text":"One","start":0.1,"end":0.8}]}"""),
            event(0, 0.0, "", "null"),
            event(1, 1.0, "Qw==", """{"audio_duration":1,"segments":[{"text":"two","start":0.2,"end":0.7}]}"""))
        assertEquals("ABC", audio)
        assertEquals(listOf(TtsWordTiming("One", 100, 800, 0, 3),
            TtsWordTiming("two", 1200, 1700, 4, 7)), words)
    }

    @Test fun punctuationDifferencesKeepExactUtf16Coordinates() {
        val (_, words) = read("😀 I’ve!",
            event(0, 0.0, "QQ==",
                """{"audio_duration":1,"segments":[{"text":"Ive","start":0,"end":1}]}"""))
        assertEquals(3, words.single().charStart)
        assertEquals(7, words.single().charEnd)
    }

    @Test fun rewrittenOrMissingWordsNeverBecomeRealTimings() {
        for (segment in listOf("other", "one")) {
            val (audio, words) = read("one two",
                event(0, 0.0, "QQ==",
                    """{"audio_duration":1,"segments":[{"text":"$segment","start":0,"end":1}]}"""))
            assertEquals("A", audio)
            assertTrue(words.isEmpty())
        }
    }

    @Test fun invalidTimesFallBackWithoutDiscardingAudio() {
        val (audio, words) = read("one", event(0, 0.0, "QQ==",
            """{"audio_duration":1,"segments":[{"text":"one","start":0.8,"end":0.2}]}"""))
        assertEquals("A", audio)
        assertTrue(words.isEmpty())
    }

    @Test fun absentAlignmentKeepsAudioAndHasNoTimings() {
        val (audio, words) = read("one", event(0, 0.0, "QQ==", "null"))
        assertEquals("A", audio)
        assertTrue(words.isEmpty())
    }
}
