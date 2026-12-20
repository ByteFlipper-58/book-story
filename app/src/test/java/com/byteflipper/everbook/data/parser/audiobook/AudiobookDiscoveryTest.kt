package com.byteflipper.everbook.data.parser.audiobook

import android.app.Application
import android.net.Uri
import android.content.res.Resources
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Implementation
import org.robolectric.shadows.ShadowResources
import android.media.MediaMetadataRetriever
import com.byteflipper.everbook.data.local.dto.AudiobookTrackEntity
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.file.CachedFileCompat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaMetadataRetriever

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class AudiobookDiscoveryTest {
    @Implements(Resources::class)
    class DemoResources : ShadowResources() {
        @Implementation
        fun getString(id: Int, vararg args: Any): String {
            check(id == com.byteflipper.everbook.R.string.audiobook_narrator_format)
            return "Narrator " + args.single()
        }
    }

    private val app get() = RuntimeEnvironment.getApplication()
    private val root by lazy { kotlin.io.path.createTempDirectory().toFile() }
    private val parser by lazy { AudiobookFileParser(app) }

    private fun tag(file: File, album: String, seconds: Int = 30) {
        fun add(key: Int, value: String) =
            ShadowMediaMetadataRetriever.addMetadata(Uri.fromFile(file).path!!, key, value)
        add(MediaMetadataRetriever.METADATA_KEY_DURATION, (seconds * 1000).toString())
        add(MediaMetadataRetriever.METADATA_KEY_ARTIST, "EverBook Demo")
        add(MediaMetadataRetriever.METADATA_KEY_ALBUM, album)
    }

    private fun file(path: String, album: String? = null, text: String = "") {
        val file = File(root, path)
        file.parentFile!!.mkdirs()
        file.writeText(text)
        if (album != null) tag(file, album)
    }

    private suspend fun scan(dir: File = root): List<SelectableFile> {
        val result = mutableListOf<SelectableFile>()
        parser.discovery.scan(CachedFileCompat.fromFullPath(app, dir.absolutePath)!!) { result += it }
        return result
    }

    @Test fun bareSequentialTracksAreReviewableWithoutTags() = runBlocking {
        listOf("03", "01", "02").forEach { file("Plain/$it.mp3") }
        val plan = scan().single().audio!!
        assertEquals(listOf("01.mp3", "02.mp3", "03.mp3"), plan.tracks.map { it.name })
        assertTrue(plan.confidence in 40..69)
    }

    @Test fun scanSamplesLargeFolderButFullCheckFindsConflictingAlbum() = runBlocking {
        repeat(100) { file("Long/" + (it + 1) + ".mp3") }
        var calls = 0
        val discovery = AudiobookDiscovery {
            calls++
            AudiobookFileParser.TrackMetadata(null, if (it.name == "13.mp3") "Other" else "Long",
                null, 30000L, null)
        }
        val results = mutableListOf<SelectableFile>()
        discovery.scan(CachedFileCompat.fromFullPath(app, root.absolutePath)!!) { results += it }
        assertEquals(5, calls)
        val candidate = results.single().audio!!
        assertTrue(candidate.sampled)
        assertEquals(100, discovery.resolve(candidate).size)
        assertTrue(discovery.resolve(candidate.copy(updateId = 1)).isEmpty())
    }

    @Test fun singleAndGroupedParsingAgree() = runBlocking {
        file("Single.mp3", "Book")
        val plan = scan().single().audio!!
        val direct = parser.parse(plan.root)!!
        val preview = parser.parse(plan)!!
        assertEquals(direct.book.title, preview.book.title)
        assertEquals(direct.audiobookChapters, preview.audiobookChapters)
    }

    @Test fun externalSelectionGroupsOnlyMatchingAudio() = runBlocking {
        file("10.mp3", "Audio")
        file("02.mp3", "Audio")
        file("description.txt", text = "Selected notes")
        file("Book.epub")
        val files = CachedFileCompat.fromFullPath(app, root.absolutePath)!!.listFiles()
        val items = parser.discovery.selection(files)
        assertEquals(2, items.size)
        val audio = items.single { it.audio != null }.audio!!
        assertEquals(listOf("02.mp3", "10.mp3"), audio.tracks.map { it.name })
        assertEquals("Selected notes", parser.parse(audio)?.book?.description)
        assertEquals("Book.epub", items.single { it.audio == null }.data.name)
    }

    @Test fun booksAndSidecars() = runBlocking {
        file("Standalone.m4b", "Single")
        file("Audio/10.mp3", "Audio")
        file("Audio/2.mp3", "Audio")
        file("Audio/1.mp3", "Audio")
        file("Audio/описание.txt", text = "Аннотация")
        file("Audio/Audio.epub")
        file("Audio/novel.txt")
        file("Discs/CD2/1.m4a", "Discs")
        file("Discs/CD1/2.mp3", "Discs")
        file("Discs/CD1/1.mp3", "Discs")
        file("Discs/description.txt", text = "Test")
        file("Other/description.txt")
        val results = scan()
        val plans = results.mapNotNull { it.audio }.associateBy { it.title }
        assertEquals(3, plans.size)
        assertEquals(setOf("Audio.epub", "novel.txt", "description.txt"),
            results.filter { it.audio == null }.map { it.data.name }.toSet())
        val audio = plans.getValue("Audio")
        assertEquals(listOf("1.mp3", "2.mp3", "10.mp3"), audio.tracks.map { it.name })
        assertEquals("Audio.epub", audio.companionBook?.name)
        assertEquals("Аннотация", parser.parse(audio)?.book?.description)
        assertEquals(listOf("1.mp3", "2.mp3", "1.m4a"), plans.getValue("Discs").tracks.map { it.name })
        assertEquals(3, audio.split().size)
    }

    @Test fun rescanSkipsKnownTracksAndPreservesCustomOrder() = runBlocking {
        file("Book/01.mp3", "Book")
        file("Book/02.mp3", "Book")
        val plan = scan().single().audio!!
        val old = plan.tracks.reversed().mapIndexed { i, file ->
            AudiobookTrackEntity(bookId = 7, trackIndex = i, title = file.name, uri = file.uri.toString(),
                filePath = file.path, durationMs = 30000, startOffsetMs = i * 30000L)
        }
        val index = AudioImportIndex(mapOf(plan.root.path.lowercase() to 7), old)
        assertTrue(index.pending(plan).isEmpty())
        assertTrue(plan.split().all { index.pending(it).isEmpty() })
        file("Book/03.mp3", "Book")
        val expanded = scan().single().audio!!
        val update = index.pending(expanded).single()
        assertEquals(7, update.updateId)
        assertEquals(listOf("02.mp3", "01.mp3", "03.mp3"), update.tracks.map { it.name })
        val partial = index.pending(expanded.copy(tracks = expanded.tracks.drop(1))).single()
        assertNull(partial.updateId)
        assertEquals("03.mp3", partial.root.name)
    }

    @Test fun conflictingAlbumsAndPlaylist() = runBlocking {
        file("Mixed/1.mp3", "Book A")
        file("Mixed/2.mp3", "Book B")
        file("Mixed/cover.jpg")
        file("Mixed/info.txt")
        file("Ordered/1.mp3", "")
        file("Ordered/2.mp3", "")
        file("Ordered/book.m3u8", text = "#EXTM3U\n2.mp3\n1.mp3")
        val books = scan().mapNotNull { it.audio }
        assertEquals(3, books.size)
        assertEquals("2.mp3", books.single { it.tracks.size > 1 }.tracks.first().name)
        assertNull(AudioSidecars.playlist("../1.mp3", listOf("1.mp3")))
        assertNull(AudioSidecars.playlist("1.mp3\n1.mp3", listOf("1.mp3", "2.mp3")))
    }

    @Test fun externalChapterTimes() = runBlocking {
        file("book.mp3", "Book")
        file("главы.txt", text = "00:00 Начало\n00:10.500 Финал")
        val book = parser.parse(scan().single().audio!!)!!
        assertEquals(listOf(0L, 10500L), book.audiobookChapters.map { it.startMs })
        val cue = "FILE \"book.mp3\" MP3\n TRACK 01 AUDIO\n TITLE \"Intro\"\n INDEX 01 00:00:00\n TRACK 02 AUDIO\n INDEX 01 00:11:15"
        assertEquals(11200L, AudioSidecars.parse(cue, true, "book.mp3", 30000).last().startMs)
        assertTrue(AudioSidecars.parse("00:00 Start\n00:35 End", false, null, 30000).isEmpty())
    }

    // Optional real files under the ignored build directory. Android codec tags are supplied by the shadow.
    @Config(shadows = [DemoResources::class])
    @Test fun demoBooks() = runBlocking {
        val dir = File("build/demo-import")
        org.junit.Assume.assumeTrue(dir.isDirectory)
        dir.walkTopDown().filter { it.extension in listOf("mp3", "m4a", "m4b") }.forEach { file ->
            val album = when (file.relativeTo(dir).path.take(2)) {
                "01" -> "Демо 1: Одиночный M4B с главами"
                "02" -> "Демо 2: Папка с MP3-главами"
                else -> "Демо 3: Многодисковая (CD1 + CD2)"
            }
            file.name.substringBefore(" -").toIntOrNull()?.let { track ->
                ShadowMediaMetadataRetriever.addMetadata(Uri.fromFile(file).path!!,
                    MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER, track.toString())
            }
            val seconds = when {
                file.extension == "m4b" -> 150
                file.extension == "m4a" -> 60
                file.name.startsWith("02 -") -> 35
                file.name.startsWith("03 -") -> 40
                file.name.startsWith("10 -") -> 25
                else -> 30
            }
            tag(file, album, seconds)
        }
        val results = scan(dir)
        assertEquals(3, results.size)
        val books = results.map { parser.parse(it.audio!!)!! }.sortedBy { it.book.title }
        assertEquals(listOf(1, 4, 3), books.map { it.audiobookTracks.size })
        assertEquals(listOf("01", "02", "03", "10"), books[1].audiobookTracks.map {
            File(it.filePath).name.take(2)
        })
        assertEquals(listOf(4, 4, 4), books.map { it.audiobookChapters.size })
        assertEquals(400000L, books.sumOf { it.book.audioDurationMs })
        assertEquals(listOf(0L, 30000L, 70000L, 115000L), books.first().audiobookChapters.map { it.bookStartMs })
        assertEquals(listOf(0L, 30000L, 60000L, 90000L), books.last().audiobookChapters.map { it.bookStartMs })
        assertTrue(books.drop(1).all { it.coverImage != null && !it.book.description.isNullOrBlank() })
    }
}
