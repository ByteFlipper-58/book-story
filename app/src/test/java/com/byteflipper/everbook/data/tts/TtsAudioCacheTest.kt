package com.byteflipper.everbook.data.tts

import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TtsAudioCacheTest {
    @get:Rule val directory = TemporaryFolder()

    @Test
    fun cacheKeysDoNotDependOnDeviceLocale() {
        val original = Locale.getDefault()
        try {
            val cache = TtsAudioCache { directory.root }
            Locale.setDefault(Locale.US)
            val english = cache.fileFor("fish", "model", "voice", 1.25f, "Text")
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            val russian = cache.fileFor("fish", "model", "voice", 1.25f, "Text")
            assertEquals(english, russian)
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun evictionProtectsQueuedAudioAndTemporaryDownloads() {
        val cache = TtsAudioCache { directory.root }
        val queued = cache.fileFor("fish", "", "", 1f, "Queued").apply { writeText("12345") }
        val old = cache.fileFor("fish", "", "", 1f, "Old").apply { writeText("12345") }
        val temporary = File(old.parentFile, "download.tmp").apply { writeText("12345") }
        cache.trimToMaxBytes(maxBytes = 5L, protectedFiles = setOf(queued))
        assertTrue(queued.exists())
        assertTrue(temporary.exists())
        assertFalse(old.exists())
    }

    @Test
    fun cacheHitRefreshesEvictionOrder() {
        val cache = TtsAudioCache { directory.root }
        val recent = cache.fileFor("fish", "", "", 1f, "Recent").apply {
            writeText("12345")
            setLastModified(1_000L)
        }
        val old = cache.fileFor("fish", "", "", 1f, "Old").apply {
            writeText("12345")
            setLastModified(2_000L)
        }
        cache.touch(recent)
        cache.trimToMaxBytes(maxBytes = 5L)
        assertTrue(recent.exists())
        assertFalse(old.exists())
    }
}
