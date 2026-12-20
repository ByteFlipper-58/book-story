package com.byteflipper.everbook.data.parser.audiobook

import com.byteflipper.everbook.domain.audiobook.AudiobookCandidate
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.presentation.core.constants.isAudioFileName
import com.byteflipper.everbook.presentation.core.constants.isEbookFileName
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class AudiobookDiscovery(
    private val tags: (CachedFile) -> AudiobookFileParser.TrackMetadata
) {
    private val numbered = Regex("""^(?:глава|часть|track|chapter|part)?[\s._-]*\d+""", RegexOption.IGNORE_CASE)

    suspend fun scan(dir: CachedFile, emit: (SelectableFile) -> Unit) {
        visit(dir, mutableMapOf(), emit)
    }

    private suspend fun visit(
        dir: CachedFile,
        cache: MutableMap<CachedFile, AudiobookFileParser.TrackMetadata>,
        emit: (SelectableFile) -> Unit
    ) {
        currentCoroutineContext().ensureActive()
        val children = dir.listFiles().filterNot { it.name.startsWith('.') }
        val discs = mutableListOf<SelectableFile>()
        for (sub in children.filter { it.isDirectory }) {
            if (AudiobookFolderRules.isDiscSubfolderName(sub.name)) {
                visit(sub, cache) { if (it.audio != null) discs += it else emit(it) }
            } else visit(sub, cache, emit)
        }
        classify(dir, children.filterNot { it.isDirectory }, discs, cache, emit)
    }

    suspend fun selection(files: List<CachedFile>): List<SelectableFile> {
        val result = mutableListOf<SelectableFile>()
        classify(null, files, emptyList(), mutableMapOf()) { result += it }
        return result
    }

    private suspend fun classify(
        dir: CachedFile?,
        files: List<CachedFile>,
        discs: List<SelectableFile>,
        cache: MutableMap<CachedFile, AudiobookFileParser.TrackMetadata>,
        emit: (SelectableFile) -> Unit
    ) {
        fun relative(file: CachedFile) = if (dir == null) file.name
            else file.path.removePrefix(dir.path).replace('\\', '/').trimStart('/')
        val direct = files.filter { it.name.isAudioFileName() }
        val multiDisc = direct.isEmpty() && discs.flatMap { it.audio!!.tracks }
            .map { relative(it).substringBefore('/') }.distinct().size >= 2
        val tracks = if (multiDisc) discs.flatMap { it.audio!!.tracks } else direct
        if (!multiDisc) discs.forEach(emit)
        val ebooks = files.filter { it.name.isEbookFileName() }
        if (tracks.isEmpty()) {
            ebooks.forEach { emit(SelectableFile(it, false)) }
            return
        }
        val descriptions = files.filter { it.size <= 65536 && AudioSidecars.descriptionRank(it.name) >= 0 }
            .sortedBy { AudioSidecars.descriptionRank(it.name) }
        val sheets = files.filter {
            AudioSidecars.isSheet(it.name) && it.size <= 262144 &&
                (it.name.endsWith(".cue", true) || AudioSidecars.read(it)?.let { text ->
                    AudioSidecars.parse(text, false, null, Long.MAX_VALUE).isNotEmpty()
                } == true)
        }
        val notes = files.filter { AudioSidecars.isSheet(it.name) && it !in sheets && it.size <= 65536 }
        val books = ebooks - descriptions.toSet() - sheets.toSet() - notes.toSet()
        books.forEach { emit(SelectableFile(it, false)) }
        val covers = AudioSidecars.covers(files)
        val paths = tracks.map(::relative)
        val playlist = files.filter { it.name.substringAfterLast('.').lowercase() in setOf("m3u", "m3u8") }
            .firstNotNullOfOrNull { file -> AudioSidecars.read(file)?.let { AudioSidecars.playlist(it, paths) } }
        val sampled = tracks.size > 12
        val probes = if (sampled) {
            val sorted = tracks.sortedWith { a, b -> NaturalOrderComparator.compare(a.path, b.path) }
            List(5) { sorted[it * sorted.lastIndex / 4] }
        } else tracks
        val metadata = probes.associateWith {
            currentCoroutineContext().ensureActive()
            cache.getOrPut(it) { tags(it) }
        }
        val albums = metadata.values.mapNotNull { it.album?.takeIf(String::isNotBlank) }.distinctBy { it.lowercase() }
        val artists = metadata.values.mapNotNull { it.artist?.takeIf(String::isNotBlank) }.distinctBy { it.lowercase() }
        val numberedTracks = tracks.all { numbered.containsMatchIn(it.name) || metadata[it]?.track != null }
        val commonAlbum = albums.size == 1 && metadata.values.all { !it.album.isNullOrBlank() }
        val multipleBooks = tracks.count { it.name.endsWith(".m4b", true) } > 1
        var score = 0
        if (commonAlbum) score += 40
        if (numberedTracks || (sampled && metadata.values.all { it.track != null })) score += 25
        // Bare sequential chapter numbers are sufficient for a reviewable folder.
        val numbers = tracks.mapNotNull { it.name.substringBeforeLast('.').trim().toIntOrNull() }.sorted()
        if (numbers.size == tracks.size && numbers.first() in 0..1 &&
            numbers.zipWithNext().all { (a, b) -> b == a + 1 }) score += 15
        if (artists.size == 1 && metadata.values.all { !it.artist.isNullOrBlank() }) score += 15
        if (covers.isNotEmpty()) score += 10
        if (descriptions.isNotEmpty()) score += 10
        if (multiDisc) score += 30
        if (multipleBooks) score -= 40
        if (playlist != null) score = 100
        if (albums.size > 1) score -= 60

        if (tracks.size > 1 && (score < 40 || albums.size > 1 || (multipleBooks && !commonAlbum))) {
            if (multiDisc) discs.forEach(emit)
            else tracks.forEach { file ->
                val info = metadata[file]
                val title = info?.title?.takeIf { it.isNotBlank() } ?: file.name.substringBeforeLast('.')
                emit(SelectableFile(file, false, AudiobookCandidate(file, listOf(file), title, info?.artist,
                    covers = covers, descriptions = descriptions, separate = true)))
            }
            return
        }
        val ordered = playlist?.map { tracks[it] } ?: if (sampled) {
            tracks.sortedWith { a, b -> NaturalOrderComparator.compare(a.path, b.path) }
        } else orderedTracks(tracks, metadata, dir == null)
        val root = ordered.singleOrNull() ?: dir ?: ordered.first()
        val title = albums.singleOrNull() ?: metadata.values.singleOrNull()?.title?.takeIf { it.isNotBlank() }
            ?: if (root.isDirectory) root.name else root.name.substringBeforeLast('.')
        val companion = books.singleOrNull { file ->
            listOfNotNull(title, dir?.name, root.name.substringBeforeLast('.')).any {
                file.name.substringBeforeLast('.').equals(it, true)
            }
        }
        emit(SelectableFile(root, false, AudiobookCandidate(root, ordered, title, artists.singleOrNull(),
            if (ordered.size == 1) 100 else score, covers, descriptions + notes, sheets, companion,
            sampled = sampled, playlistOrder = playlist != null)))
    }

    // Only selected folders pay for all tags. Never silently merge a conflict missed by the probes.
    suspend fun resolve(plan: AudiobookCandidate): List<AudiobookCandidate> {
        if (!plan.sampled) return listOf(plan)
        val metadata = plan.tracks.associateWith {
            currentCoroutineContext().ensureActive()
            tags(it)
        }
        val albums = metadata.values.mapNotNull { it.album?.trim()?.lowercase()?.ifBlank { null } }.distinct()
        if (albums.size > 1) return if (plan.updateId == null) plan.split() else emptyList()
        val order = if (plan.playlistOrder || plan.updateId != null) plan.tracks
            else orderedTracks(plan.tracks, metadata, !plan.root.isDirectory)
        return listOf(plan.copy(tracks = order, sampled = false))
    }

    private fun orderedTracks(
        tracks: List<CachedFile>,
        metadata: Map<CachedFile, AudiobookFileParser.TrackMetadata>,
        external: Boolean
    ): List<CachedFile> {
        val discNumbers = metadata.values.all { it.disc != null }
        val trackNumbers = metadata.values.all { it.track != null }
        return tracks.sortedWith { a, b ->
            val x = metadata.getValue(a)
            val y = metadata.getValue(b)
            val disc = if (discNumbers) compareValues(x.disc, y.disc)
                else if (external) 0 else NaturalOrderComparator.compare(a.path.replace('\\', '/').substringBeforeLast('/', ""), b.path.replace('\\', '/').substringBeforeLast('/', ""))
            val track = if (trackNumbers) compareValues(x.track, y.track) else 0
            when {
                disc != 0 -> disc
                track != 0 -> track
                external -> NaturalOrderComparator.compare(a.name, b.name)
                else -> NaturalOrderComparator.compare(a.path, b.path)
            }
        }
    }
}
