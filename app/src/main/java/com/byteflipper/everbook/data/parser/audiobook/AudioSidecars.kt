package com.byteflipper.everbook.data.parser.audiobook

import android.graphics.Bitmap
import com.byteflipper.everbook.presentation.core.constants.provideImageExtensions
import android.graphics.BitmapFactory
import android.util.LruCache
import com.byteflipper.everbook.domain.file.CachedFile

internal object AudioSidecars {
    private val descriptions = listOf("description", "описание", "annotation", "аннотация",
        "desc", "info", "информация", "о книге", "readme")
    private val chapters = setOf("chapters.txt", "главы.txt", "содержание.txt")
    val coverNames = listOf("cover", "folder", "front", "albumart", "обложка")

    fun covers(files: List<CachedFile>) = files.filter { file -> provideImageExtensions().any { file.name.endsWith(it, true) } }
        .sortedBy { coverNames.indexOf(it.name.substringBeforeLast('.').lowercase()).let { rank ->
            if (rank < 0) Int.MAX_VALUE else rank
        } }

    fun descriptionRank(name: String): Int {
        val lower = name.lowercase()
        if (lower.endsWith(".nfo")) return descriptions.size
        return if (lower.endsWith(".txt")) descriptions.indexOf(lower.removeSuffix(".txt")) else -1
    }

    fun isSheet(name: String) = name.lowercase() in chapters || name.endsWith(".cue", true)

    // A CachedFile belongs to a single scan. New scans must see edits even on providers without timestamps.
    private val texts by lazy { object : LruCache<CachedFile, String>(512 * 1024) {
        override fun sizeOf(key: CachedFile, value: String) = value.length.coerceAtLeast(1)
    } }
    private val images by lazy { object : LruCache<CachedFile, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: CachedFile, value: Bitmap) = value.byteCount.coerceAtLeast(1)
    } }

    fun cover(file: CachedFile): Bitmap? {
        images.get(file)?.let { return it }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            file.openInputStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options = BitmapFactory.Options().apply {
                inSampleSize = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 1024) inSampleSize *= 2
            }
            file.openInputStream()?.use { BitmapFactory.decodeStream(it, null, options) }
                ?.also { images.put(file, it) }
        }.getOrNull()
    }

    fun description(file: CachedFile) = read(file, 65536)?.trim()?.take(4000)?.takeIf { it.isNotBlank() }

    fun read(file: CachedFile, limit: Int = 256 * 1024): String? {
        if (file.size > limit) return null
        texts.get(file)?.let { return it.takeIf { text -> text.length <= limit } }
        return decode(file, limit)?.also { texts.put(file, it) }
    }

    private fun decode(file: CachedFile, limit: Int): String? {
        if (file.size > limit) return null
        return runCatching {
            file.openInputStream()?.buffered()?.use { input ->
                val buffer = ByteArray(limit + 1)
                var n = 0
                while (n <= limit) {
                    val count = input.read(buffer, n, buffer.size - n)
                    if (count <= 0) break
                    n += count
                }
                if (n > limit) return null
                val text = buffer.decodeToString(0, n)
                if ('\uFFFD' in text) String(buffer, 0, n, charset("windows-1251"))
                else text.removePrefix("\uFEFF")
            }
        }.getOrNull()
    }

    // Only resolve entries against the files already found under this directory.
    fun playlist(text: String, paths: List<String>): List<Int>? {
        val lookup = paths.withIndex().associate { it.value.lowercase() to it.index }
        if (lookup.size != paths.size) return null
        val order = text.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith('#') }
            .map { lookup[it.replace('\\', '/').removePrefix("./").lowercase()] ?: return null }
        return order.takeIf { it.sorted() == paths.indices.toList() }
    }

    private val stamp = Regex("""^(?:(\d{1,3}):)?(\d{1,3}):([0-5]\d)(?:[.,](\d{1,3}))?\s+(.+)$""")
    private val index = Regex("""INDEX\s+01\s+(\d{1,4}):([0-5]\d):(\d\d)""", RegexOption.IGNORE_CASE)

    fun parse(text: String, cue: Boolean, path: String?, duration: Long): List<RawMp4Chapter> {
        val points = mutableListOf<RawMp4Chapter>()
        var active = path == null
        var title = ""
        for (line in text.lines().map { it.trim() }) {
            if (cue) {
                when {
                    line.startsWith("FILE ", true) -> {
                        val target = line.substring(5).trim().substringBeforeLast(' ').trim('"').replace('\\', '/')
                        active = path == null || target.removePrefix("./").equals(path, true)
                    }
                    line.startsWith("TRACK ", true) -> title = ""
                    line.startsWith("TITLE ", true) -> title = line.substring(6).trim().trim('"')
                    active -> {
                        val (m, s, f) = index.matchEntire(line)?.destructured ?: continue
                        if (f.toLong() >= 75) return emptyList()
                        points += RawMp4Chapter(title.ifBlank { (points.size + 1).toString() },
                            (m.toLong() * 60 + s.toLong()) * 1000 + f.toLong() * 1000 / 75)
                    }
                }
            } else {
                val (h, m, s, fraction, name) = stamp.matchEntire(line)?.destructured ?: continue
                val seconds = (h.toLongOrNull() ?: 0) * 3600 + m.toLong() * 60 + s.toLong()
                points += RawMp4Chapter(name.removePrefix("- ").trim(), seconds * 1000 + fraction.padEnd(3, '0').toLong())
            }
        }
        if (points.firstOrNull()?.startMs != 0L || points.last().startMs >= duration ||
            points.zipWithNext().any { (a, b) -> a.startMs >= b.startMs }) return emptyList()
        return points.mapIndexed { i, point -> point.copy(endMs = points.getOrNull(i + 1)?.startMs ?: duration) }
    }
}
