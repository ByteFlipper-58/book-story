/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.parser.audiobook

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.charset.Charset

data class RawMp4Chapter(
    val title: String,
    val startMs: Long,
    val endMs: Long? = null
)

data class RawMp4Metadata(
    val title: String? = null,
    val album: String? = null,
    val author: String? = null,
    val narrator: String? = null,
    val description: String? = null
)

/**
 * Pure-Kotlin ISO-BMFF / MP4 chapter extractor for `.m4b` / `.m4a` audiobooks.
 *
 * Supports both:
 * 1. Nero-style `chpl` atom (`moov -> udta -> chpl`), where timestamps are in 100ns units.
 * 2. QuickTime chapter text tracks (`moov -> trak` referenced via `tref -> chap`), where each
 *    sample in `mdat` carries a 2-byte length prefix followed by UTF-8 or UTF-16 text.
 *
 * Reads only box headers and metadata atoms via random access — never loads the full audio
 * payload into memory.
 */
object Mp4ChapterParser {

    private const val MAX_ATOM_BYTES = 8 * 1024 * 1024 // 8 MB safety cap per metadata atom
    private const val MAX_CHAPTERS = 4096

    interface RandomReader {
        val size: Long
        fun readAt(position: Long, dst: ByteArray, offset: Int = 0, length: Int = dst.size): Int
    }

    private class ChannelReader(private val channel: FileChannel) : RandomReader {
        override val size: Long = channel.size()

        override fun readAt(position: Long, dst: ByteArray, offset: Int, length: Int): Int {
            if (position < 0 || position >= size || length <= 0) return 0
            val buf = ByteBuffer.wrap(dst, offset, length)
            var total = 0
            var pos = position
            while (buf.hasRemaining() && pos < size) {
                val read = channel.read(buf, pos)
                if (read <= 0) break
                total += read
                pos += read
            }
            return total
        }
    }

    private class ByteArrayReader(private val data: ByteArray) : RandomReader {
        override val size: Long = data.size.toLong()

        override fun readAt(position: Long, dst: ByteArray, offset: Int, length: Int): Int {
            if (position < 0 || position >= size || length <= 0) return 0
            val avail = minOf(length.toLong(), size - position).toInt()
            System.arraycopy(data, position.toInt(), dst, offset, avail)
            return avail
        }
    }

    private data class Box(
        val type: String,
        val start: Long,
        val headerSize: Long,
        val end: Long
    ) {
        val payloadStart: Long get() = start + headerSize
        val payloadSize: Long get() = (end - payloadStart).coerceAtLeast(0L)
    }

    fun parse(channel: FileChannel, totalDurationMs: Long = 0L): List<RawMp4Chapter> =
        parse(ChannelReader(channel), totalDurationMs)

    fun parse(bytes: ByteArray, totalDurationMs: Long = 0L): List<RawMp4Chapter> =
        parse(ByteArrayReader(bytes), totalDurationMs)

    fun parse(reader: RandomReader, totalDurationMs: Long = 0L): List<RawMp4Chapter> {
        return try {
            val moov = findChildBox(reader, 0L, reader.size, "moov") ?: return emptyList()
            val neroChapters = parseNeroChpl(reader, moov)
            val qtChapters = parseQuickTimeChapters(reader, moov)
            // Prefer whichever source yielded more chapters (QuickTime supports >255 chapters,
            // while Nero chpl v1 has a 1-byte count limit).
            val chosen = if (qtChapters.size > neroChapters.size) qtChapters else neroChapters
            finalizeChapters(chosen, totalDurationMs)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseMetadata(channel: FileChannel): RawMp4Metadata =
        parseMetadata(ChannelReader(channel))

    fun parseMetadata(bytes: ByteArray): RawMp4Metadata =
        parseMetadata(ByteArrayReader(bytes))

    fun parseMetadata(reader: RandomReader): RawMp4Metadata {
        return try {
            val moov = findChildBox(reader, 0L, reader.size, "moov") ?: return RawMp4Metadata()
            val udta = findChildBox(reader, moov.payloadStart, moov.end, "udta") ?: return RawMp4Metadata()
            val meta = findChildBox(reader, udta.payloadStart, udta.end, "meta") ?: return RawMp4Metadata()
            if (meta.payloadSize < 12) return RawMp4Metadata()

            // ISO-BMFF `meta` is a FullBox (4-byte version+flags before children); some QuickTime
            // writers omit the 4-byte header, so probe both offsets.
            val ilst = findChildBox(reader, meta.payloadStart + 4, meta.end, "ilst")
                ?: findChildBox(reader, meta.payloadStart, meta.end, "ilst")
                ?: return RawMp4Metadata()

            var title: String? = null
            var album: String? = null
            var artist: String? = null
            var albumArtist: String? = null
            var narrator: String? = null
            var longDesc: String? = null
            var shortDesc: String? = null
            var comment: String? = null

            var pos = ilst.payloadStart
            while (pos + 8 <= ilst.end) {
                val itemBox = readBoxHeader(reader, pos, ilst.end) ?: break
                val text = readIlstTextValue(reader, itemBox)
                if (!text.isNullOrBlank()) {
                    when (itemBox.type) {
                        "\u00A9nam" -> if (title == null) title = text
                        "\u00A9alb" -> if (album == null) album = text
                        "\u00A9ART" -> if (artist == null) artist = text
                        "aART" -> if (albumArtist == null) albumArtist = text
                        "\u00A9wrt", "\u00A9nrt" -> if (narrator == null) narrator = text
                        "ldes" -> if (longDesc == null) longDesc = text
                        "desc" -> if (shortDesc == null) shortDesc = text
                        "\u00A9cmt" -> if (comment == null) comment = text
                    }
                }
                pos = itemBox.end
            }

            RawMp4Metadata(
                title = title,
                album = album,
                author = albumArtist ?: artist,
                narrator = narrator,
                description = longDesc ?: shortDesc ?: comment
            )
        } catch (_: Exception) {
            RawMp4Metadata()
        }
    }

    private fun readIlstTextValue(reader: RandomReader, itemBox: Box): String? {
        val dataBox = findChildBox(reader, itemBox.payloadStart, itemBox.end, "data") ?: return null
        if (dataBox.payloadSize <= 8 || dataBox.payloadSize > 256 * 1024) return null
        val payload = readBoxPayload(reader, dataBox) ?: return null
        if (payload.size <= 8) return null
        // Bytes 0..3: type indicator (1 = UTF-8, 2 = UTF-16BE), bytes 4..7: locale.
        val typeIndicator = ByteBuffer.wrap(payload, 0, 4).order(ByteOrder.BIG_ENDIAN).int
        val charset = when (typeIndicator) {
            2 -> Charsets.UTF_16BE
            1, 0 -> Charsets.UTF_8
            else -> return null
        }
        return String(payload, 8, payload.size - 8, charset).trim().takeIf { it.isNotBlank() }
    }

    private fun parseNeroChpl(reader: RandomReader, moov: Box): List<RawMp4Chapter> {
        val udta = findChildBox(reader, moov.payloadStart, moov.end, "udta") ?: return emptyList()
        val chpl = findChildBox(reader, udta.payloadStart, udta.end, "chpl") ?: return emptyList()
        if (chpl.payloadSize < 5 || chpl.payloadSize > MAX_ATOM_BYTES) return emptyList()

        val bytes = readBoxPayload(reader, chpl) ?: return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val version = buf.get().toInt() and 0xFF
        // 3 bytes flags
        if (buf.remaining() < 3) return emptyList()
        buf.position(buf.position() + 3)

        val count: Int = when (version) {
            1 -> {
                if (buf.remaining() < 5) return emptyList()
                // 4 bytes reserved / padding
                buf.int
                buf.get().toInt() and 0xFF
            }
            0 -> {
                if (buf.remaining() < 1) return emptyList()
                buf.get().toInt() and 0xFF
            }
            else -> return emptyList()
        }
        if (count <= 0) return emptyList()

        val result = ArrayList<RawMp4Chapter>(minOf(count, MAX_CHAPTERS))
        for (i in 0 until minOf(count, MAX_CHAPTERS)) {
            if (buf.remaining() < 9) break
            val start100ns = buf.long
            val titleLen = buf.get().toInt() and 0xFF
            if (buf.remaining() < titleLen) break
            val titleBytes = ByteArray(titleLen)
            buf.get(titleBytes)
            val title = String(titleBytes, Charsets.UTF_8).trim()
            val startMs = (start100ns / 10_000L).coerceAtLeast(0L)
            result += RawMp4Chapter(
                title = title,
                startMs = startMs
            )
        }
        return result
    }

    private fun parseQuickTimeChapters(reader: RandomReader, moov: Box): List<RawMp4Chapter> {
        val tracks = findChildBoxes(reader, moov.payloadStart, moov.end, "trak")
        if (tracks.isEmpty()) return emptyList()

        // Find chapter track IDs referenced by any track's tref -> chap atom.
        val chapterTrackIds = mutableSetOf<Int>()
        for (trak in tracks) {
            val tref = findChildBox(reader, trak.payloadStart, trak.end, "tref") ?: continue
            val chap = findChildBox(reader, tref.payloadStart, tref.end, "chap") ?: continue
            if (chap.payloadSize < 4 || chap.payloadSize > 1024) continue
            val data = readBoxPayload(reader, chap) ?: continue
            val buf = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
            while (buf.remaining() >= 4) {
                val trackId = buf.int
                if (trackId > 0) chapterTrackIds += trackId
            }
        }
        if (chapterTrackIds.isEmpty()) return emptyList()

        for (trak in tracks) {
            val trackId = readTrackId(reader, trak) ?: continue
            if (trackId !in chapterTrackIds) continue

            val mdia = findChildBox(reader, trak.payloadStart, trak.end, "mdia") ?: continue
            val timescale = readMdhdTimescale(reader, mdia) ?: continue
            if (timescale <= 0L) continue

            val minf = findChildBox(reader, mdia.payloadStart, mdia.end, "minf") ?: continue
            val stbl = findChildBox(reader, minf.payloadStart, minf.end, "stbl") ?: continue

            val sampleDurations = readStts(reader, stbl)
            val sampleSizes = readStsz(reader, stbl)
            val chunkOffsets = readChunkOffsets(reader, stbl)
            val stscEntries = readStsc(reader, stbl)
            if (sampleDurations.isEmpty() || chunkOffsets.isEmpty()) continue

            val sampleCount = minOf(
                sampleDurations.size,
                if (sampleSizes.isNotEmpty()) sampleSizes.size else Int.MAX_VALUE,
                MAX_CHAPTERS
            )
            val samplePositions = computeSampleFileOffsets(
                sampleCount = sampleCount,
                sampleSizes = sampleSizes,
                chunkOffsets = chunkOffsets,
                stscEntries = stscEntries
            )

            val chapters = ArrayList<RawMp4Chapter>(sampleCount)
            var currentTicks = 0L
            for (i in 0 until sampleCount) {
                val durationTicks = sampleDurations[i]
                val startMs = (currentTicks * 1000L) / timescale
                val endMs = ((currentTicks + durationTicks) * 1000L) / timescale
                currentTicks += durationTicks

                val offset = samplePositions.getOrNull(i) ?: continue
                val size = sampleSizes.getOrNull(i) ?: continue
                if (size < 2 || size > 65_536) continue

                val sampleBytes = ByteArray(size)
                if (reader.readAt(offset, sampleBytes) < 2) continue
                val title = decodeQuickTimeTextSample(sampleBytes)
                chapters += RawMp4Chapter(
                    title = title,
                    startMs = startMs.coerceAtLeast(0L),
                    endMs = endMs.coerceAtLeast(startMs)
                )
            }
            if (chapters.isNotEmpty()) return chapters
        }
        return emptyList()
    }

    private fun decodeQuickTimeTextSample(sample: ByteArray): String {
        val textLen = ((sample[0].toInt() and 0xFF) shl 8) or (sample[1].toInt() and 0xFF)
        if (textLen <= 0 || 2 + textLen > sample.size) return ""
        val raw = sample.copyOfRange(2, 2 + textLen)
        return when {
            raw.size >= 2 && raw[0] == 0xFE.toByte() && raw[1] == 0xFF.toByte() ->
                String(raw, 2, raw.size - 2, Charsets.UTF_16BE)
            raw.size >= 2 && raw[0] == 0xFF.toByte() && raw[1] == 0xFE.toByte() ->
                String(raw, 2, raw.size - 2, Charsets.UTF_16LE)
            else -> String(raw, Charset.forName("UTF-8"))
        }.trim()
    }

    private fun readTrackId(reader: RandomReader, trak: Box): Int? {
        val tkhd = findChildBox(reader, trak.payloadStart, trak.end, "tkhd") ?: return null
        if (tkhd.payloadSize < 24 || tkhd.payloadSize > 1024) return null
        val bytes = readBoxPayload(reader, tkhd) ?: return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val version = buf.get().toInt() and 0xFF
        val idOffset = if (version == 1) 4 + 16 else 4 + 8
        if (bytes.size < idOffset + 4) return null
        buf.position(idOffset)
        return buf.int
    }

    private fun readMdhdTimescale(reader: RandomReader, mdia: Box): Long? {
        val mdhd = findChildBox(reader, mdia.payloadStart, mdia.end, "mdhd") ?: return null
        if (mdhd.payloadSize < 16 || mdhd.payloadSize > 1024) return null
        val bytes = readBoxPayload(reader, mdhd) ?: return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val version = buf.get().toInt() and 0xFF
        val timescaleOffset = if (version == 1) 4 + 16 else 4 + 8
        if (bytes.size < timescaleOffset + 4) return null
        buf.position(timescaleOffset)
        return buf.int.toLong() and 0xFFFFFFFFL
    }

    private fun readStts(reader: RandomReader, stbl: Box): List<Long> {
        val stts = findChildBox(reader, stbl.payloadStart, stbl.end, "stts") ?: return emptyList()
        if (stts.payloadSize < 8 || stts.payloadSize > MAX_ATOM_BYTES) return emptyList()
        val bytes = readBoxPayload(reader, stts) ?: return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        buf.int // version + flags
        val entryCount = buf.int
        if (entryCount <= 0) return emptyList()

        val durations = ArrayList<Long>()
        for (i in 0 until entryCount) {
            if (buf.remaining() < 8 || durations.size >= MAX_CHAPTERS) break
            val count = buf.int
            val delta = buf.int.toLong() and 0xFFFFFFFFL
            for (c in 0 until count) {
                if (durations.size >= MAX_CHAPTERS) break
                durations += delta
            }
        }
        return durations
    }

    private fun readStsz(reader: RandomReader, stbl: Box): List<Int> {
        val stsz = findChildBox(reader, stbl.payloadStart, stbl.end, "stsz") ?: return emptyList()
        if (stsz.payloadSize < 12 || stsz.payloadSize > MAX_ATOM_BYTES) return emptyList()
        val bytes = readBoxPayload(reader, stsz) ?: return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        buf.int // version + flags
        val uniformSize = buf.int
        val sampleCount = buf.int.coerceIn(0, MAX_CHAPTERS)
        if (sampleCount == 0) return emptyList()

        if (uniformSize > 0) {
            return List(sampleCount) { uniformSize }
        }
        val sizes = ArrayList<Int>(sampleCount)
        for (i in 0 until sampleCount) {
            if (buf.remaining() < 4) break
            sizes += buf.int
        }
        return sizes
    }

    private fun readChunkOffsets(reader: RandomReader, stbl: Box): List<Long> {
        val stco = findChildBox(reader, stbl.payloadStart, stbl.end, "stco")
        if (stco != null && stco.payloadSize in 8..MAX_ATOM_BYTES) {
            val bytes = readBoxPayload(reader, stco) ?: return emptyList()
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
            buf.int // version + flags
            val count = buf.int.coerceIn(0, MAX_CHAPTERS)
            return buildList(count) {
                repeat(count) {
                    if (buf.remaining() >= 4) add(buf.int.toLong() and 0xFFFFFFFFL)
                }
            }
        }
        val co64 = findChildBox(reader, stbl.payloadStart, stbl.end, "co64")
        if (co64 != null && co64.payloadSize in 8..MAX_ATOM_BYTES) {
            val bytes = readBoxPayload(reader, co64) ?: return emptyList()
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
            buf.int // version + flags
            val count = buf.int.coerceIn(0, MAX_CHAPTERS)
            return buildList(count) {
                repeat(count) {
                    if (buf.remaining() >= 8) add(buf.long)
                }
            }
        }
        return emptyList()
    }

    private data class StscEntry(val firstChunk: Int, val samplesPerChunk: Int)

    private fun readStsc(reader: RandomReader, stbl: Box): List<StscEntry> {
        val stsc = findChildBox(reader, stbl.payloadStart, stbl.end, "stsc") ?: return emptyList()
        if (stsc.payloadSize < 8 || stsc.payloadSize > MAX_ATOM_BYTES) return emptyList()
        val bytes = readBoxPayload(reader, stsc) ?: return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        buf.int // version + flags
        val count = buf.int.coerceIn(0, MAX_CHAPTERS)
        return buildList(count) {
            repeat(count) {
                if (buf.remaining() >= 12) {
                    val firstChunk = buf.int
                    val samplesPerChunk = buf.int
                    buf.int // sampleDescriptionIndex
                    add(StscEntry(firstChunk, samplesPerChunk))
                }
            }
        }
    }

    private fun computeSampleFileOffsets(
        sampleCount: Int,
        sampleSizes: List<Int>,
        chunkOffsets: List<Long>,
        stscEntries: List<StscEntry>
    ): List<Long> {
        val offsets = ArrayList<Long>(sampleCount)
        var sampleIdx = 0
        for (chunkIdx in chunkOffsets.indices) {
            if (sampleIdx >= sampleCount) break
            val chunkNumber = chunkIdx + 1 // 1-based in MP4
            val samplesInChunk = stscEntries
                .lastOrNull { it.firstChunk <= chunkNumber }
                ?.samplesPerChunk
                ?.coerceAtLeast(1)
                ?: 1

            var fileOffset = chunkOffsets[chunkIdx]
            for (s in 0 until samplesInChunk) {
                if (sampleIdx >= sampleCount) break
                offsets += fileOffset
                fileOffset += (sampleSizes.getOrNull(sampleIdx) ?: 0).toLong()
                sampleIdx++
            }
        }
        return offsets
    }

    private fun finalizeChapters(
        raw: List<RawMp4Chapter>,
        totalDurationMs: Long
    ): List<RawMp4Chapter> {
        if (raw.isEmpty()) return emptyList()
        val sorted = raw.sortedBy { it.startMs }
        return sorted.mapIndexed { idx, chapter ->
            val nextStart = sorted.getOrNull(idx + 1)?.startMs
            val resolvedEnd = when {
                nextStart != null && nextStart >= chapter.startMs -> nextStart
                chapter.endMs != null && chapter.endMs >= chapter.startMs -> chapter.endMs
                totalDurationMs > chapter.startMs -> totalDurationMs
                else -> chapter.startMs
            }
            chapter.copy(
                title = chapter.title.ifBlank { "Chapter ${idx + 1}" },
                endMs = resolvedEnd
            )
        }
    }

    private fun readBoxHeader(reader: RandomReader, position: Long, limit: Long): Box? {
        if (position + 8 > limit) return null
        val header = ByteArray(8)
        if (reader.readAt(position, header) < 8) return null
        val buf = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        val size32 = buf.int.toLong() and 0xFFFFFFFFL
        val type = String(header, 4, 4, Charsets.ISO_8859_1)

        var headerSize = 8L
        val boxEnd = when (size32) {
            0L -> limit
            1L -> {
                if (position + 16 > limit) return null
                val ext = ByteArray(8)
                if (reader.readAt(position + 8, ext) < 8) return null
                headerSize = 16L
                val size64 = ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
                if (size64 < 16L) return null
                minOf(position + size64, limit)
            }
            else -> {
                if (size32 < 8L) return null
                minOf(position + size32, limit)
            }
        }
        if (boxEnd <= position) return null
        return Box(type = type, start = position, headerSize = headerSize, end = boxEnd)
    }

    private fun findChildBox(
        reader: RandomReader,
        start: Long,
        end: Long,
        targetType: String
    ): Box? {
        var pos = start
        while (pos + 8 <= end) {
            val box = readBoxHeader(reader, pos, end) ?: break
            if (box.type == targetType) return box
            pos = box.end
        }
        return null
    }

    private fun findChildBoxes(
        reader: RandomReader,
        start: Long,
        end: Long,
        targetType: String
    ): List<Box> {
        val matches = mutableListOf<Box>()
        var pos = start
        while (pos + 8 <= end) {
            val box = readBoxHeader(reader, pos, end) ?: break
            if (box.type == targetType) matches += box
            pos = box.end
        }
        return matches
    }

    private fun readBoxPayload(reader: RandomReader, box: Box): ByteArray? {
        val len = box.payloadSize.toInt()
        if (len <= 0) return null
        val dst = ByteArray(len)
        val read = reader.readAt(box.payloadStart, dst)
        return if (read == len) dst else null
    }
}
