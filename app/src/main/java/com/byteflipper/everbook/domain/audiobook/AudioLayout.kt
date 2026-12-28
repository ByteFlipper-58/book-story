package com.byteflipper.everbook.domain.audiobook

/** Track-local positions survive reordering, unlike offsets from the start of the book. */
class AudioLayout(
    private val old: List<AudiobookTrack>,
    ordered: List<AudiobookTrack>,
    sourceChapters: List<AudiobookChapter>
) {
    val tracks: List<AudiobookTrack>
    val chapters: List<AudiobookChapter>
    val duration: Long
    private val byUri: Map<String, AudiobookTrack>
    private val byPath: Map<String, AudiobookTrack>
    private val byName: Map<String, List<AudiobookTrack>>

    init {
        require(ordered.isNotEmpty())
        var offset = 0L
        val groups = sourceChapters.groupBy { it.trackIndex }
        val adjusted = mutableListOf<AudiobookChapter>()
        tracks = ordered.mapIndexed { i, t ->
            val start = offset
            offset += t.durationMs
            groups[t.trackIndex].orEmpty().forEach { ch ->
                adjusted += ch.copy(
                    chapterIndex = adjusted.size, trackIndex = i,
                    bookStartMs = start + ch.startMs, bookEndMs = start + ch.endMs
                )
            }
            t.copy(trackIndex = i, startOffsetMs = start)
        }
        duration = offset
        chapters = adjusted
        byUri = tracks.associateBy { it.uri }
        byPath = tracks.associateBy { it.filePath }
        byName = tracks.groupBy { it.filePath.substringAfterLast('/') }
    }

    private fun match(previous: AudiobookTrack): AudiobookTrack? =
        byUri[previous.uri] ?: byPath[previous.filePath]
            ?: byName[previous.filePath.substringAfterLast('/')]?.singleOrNull()

    fun requireComplete(allowMoved: Boolean = false) {
        val mapped = old.map { previous ->
            val next = if (allowMoved) match(previous) else byUri[previous.uri] ?: byPath[previous.filePath]
            requireNotNull(next) { "Missing or ambiguous source track" }.trackIndex
        }
        require(mapped.distinct().size == old.size) { "Multiple tracks matched the same file" }
    }

    fun locate(index: Int, position: Long): Pair<Int, Long> {
        val track = requireNotNull(old.getOrNull(index)?.let(::match)) { "Unresolved track" }
        val end = track.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
        return track.trackIndex to position.coerceIn(0, end)
    }

    fun remap(mark: AudiobookBookmark): AudiobookBookmark {
        val (i, pos) = locate(mark.trackIndex, mark.positionMs)
        val absolute = tracks[i].startOffsetMs + pos
        return mark.copy(
            trackIndex = i, positionMs = pos, bookPositionMs = absolute,
            chapterTitle = chapters.getOrNull(AudiobookTimeline.chapterIndexAt(chapters, absolute))?.title
                ?: tracks[i].title
        )
    }
}

object ChapterMatch {
    private fun key(title: String) = title.lowercase().filter { it.isLetterOrDigit() }

    fun find(title: String, index: Int, titles: List<String>): Int? {
        val target = key(title)
        val exact = titles.indices.filter { target.isNotBlank() && key(titles[it]) == target }
        return exact.singleOrNull() ?: index.takeIf { it in titles.indices }
    }
}
