package com.byteflipper.everbook.data.parser.audiobook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Mp4ChapterParserTest {

    @Test
    fun parsesNeroChplVersion1Chapters() {
        val mp4 = buildSyntheticNeroChplMp4(
            listOf(
                0L to "Prologue",
                65_000L to "Chapter 1: Awakening",
                210_500L to "Глава 2"
            )
        )

        val chapters = Mp4ChapterParser.parse(mp4, totalDurationMs = 300_000L)

        assertEquals(3, chapters.size)
        assertEquals("Prologue", chapters[0].title)
        assertEquals(0L, chapters[0].startMs)
        assertEquals(65_000L, chapters[0].endMs)

        assertEquals("Chapter 1: Awakening", chapters[1].title)
        assertEquals(65_000L, chapters[1].startMs)
        assertEquals(210_500L, chapters[1].endMs)

        assertEquals("Глава 2", chapters[2].title)
        assertEquals(210_500L, chapters[2].startMs)
        assertEquals(300_000L, chapters[2].endMs)
    }

    @Test
    fun handlesEmptyOrTruncatedInputSafely() {
        assertTrue(Mp4ChapterParser.parse(ByteArray(0)).isEmpty())
        assertTrue(Mp4ChapterParser.parse(byteArrayOf(0, 0, 0, 4, 'm'.code.toByte())).isEmpty())
    }

    @Test
    fun parsesIlstMetadataDescriptionAndNarrator() {
        val ilstPayload = wrapIlstTextItem("\u00A9alb", "Dune") +
            wrapIlstTextItem("aART", "Frank Herbert") +
            wrapIlstTextItem("\u00A9wrt", "Scott Brick") +
            wrapIlstTextItem("ldes", "Set on the desert planet Arrakis.")
        val ilst = wrapBox("ilst", ilstPayload)
        // Standard ISO-BMFF FullBox meta header (4 zero bytes before children)
        val meta = wrapBox("meta", byteArrayOf(0, 0, 0, 0) + ilst)
        val udta = wrapBox("udta", meta)
        val moov = wrapBox("moov", udta)

        val metadata = Mp4ChapterParser.parseMetadata(moov)

        assertEquals("Dune", metadata.album)
        assertEquals("Frank Herbert", metadata.author)
        assertEquals("Scott Brick", metadata.narrator)
        assertEquals("Set on the desert planet Arrakis.", metadata.description)
    }

    private fun wrapIlstTextItem(tag: String, value: String): ByteArray {
        val textBytes = value.toByteArray(Charsets.UTF_8)
        val dataPayload = ByteBuffer.allocate(8 + textBytes.size).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(1) // UTF-8
            putInt(0) // locale
            put(textBytes)
        }.array()
        val dataBox = wrapBox("data", dataPayload)
        val totalSize = 8 + dataBox.size
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.BIG_ENDIAN)
        out.putInt(totalSize)
        out.put(tag.toByteArray(Charsets.ISO_8859_1))
        out.put(dataBox)
        return out.array()
    }

    private fun buildSyntheticNeroChplMp4(entries: List<Pair<Long, String>>): ByteArray {
        val chplPayload = ByteArrayOutputStream().apply {
            // version=1, flags=0, reserved=0, count
            write(1)
            write(byteArrayOf(0, 0, 0))
            write(byteArrayOf(0, 0, 0, 0))
            write(entries.size)
            entries.forEach { (startMs, title) ->
                val start100ns = startMs * 10_000L
                val buf = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(start100ns)
                write(buf.array())
                val titleBytes = title.toByteArray(Charsets.UTF_8)
                write(titleBytes.size)
                write(titleBytes)
            }
        }.toByteArray()

        val chplBox = wrapBox("chpl", chplPayload)
        val udtaBox = wrapBox("udta", chplBox)
        val moovBox = wrapBox("moov", udtaBox)
        val ftypBox = wrapBox("ftyp", "M4B \u0000\u0000\u0000\u0000M4B ".toByteArray(Charsets.ISO_8859_1))
        return ftypBox + moovBox
    }

    private fun wrapBox(type: String, payload: ByteArray): ByteArray {
        val totalSize = 8 + payload.size
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.BIG_ENDIAN)
        out.putInt(totalSize)
        out.put(type.toByteArray(Charsets.ISO_8859_1))
        out.put(payload)
        return out.array()
    }
}
