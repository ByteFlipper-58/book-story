package com.byteflipper.everbook.data.tts

import com.byteflipper.everbook.domain.tts.TtsWordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TtsTimingSidecarTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun metadataSurvivesRestartAndCannotApplyToAnotherText() {
        val audio = temporary.newFile("audio.mp3")
        val words = listOf(TtsWordTiming("one", 100, 500, 0, 3))
        TtsTimingSidecar.write(audio, "one", words)
        assertEquals(words, TtsTimingSidecar.read(audio, "one"))
        assertTrue(TtsTimingSidecar.read(audio, "two").isEmpty())
    }

    @Test fun missingOrCorruptMetadataFallsBackSafely() {
        val audio = temporary.newFile("audio.mp3")
        assertTrue(TtsTimingSidecar.read(audio, "one").isEmpty())
        TtsTimingSidecar.file(audio).writeText("{broken")
        assertTrue(TtsTimingSidecar.read(audio, "one").isEmpty())
    }
}
