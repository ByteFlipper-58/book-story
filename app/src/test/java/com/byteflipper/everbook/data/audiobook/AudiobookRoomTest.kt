package com.byteflipper.everbook.data.audiobook

import android.app.Application
import com.byteflipper.everbook.data.repository.insertWithContents
import com.byteflipper.everbook.data.mapper.book.BookMapperImpl
import com.byteflipper.everbook.domain.library.book.BookWithCover
import android.net.Uri
import androidx.room.Room
import com.byteflipper.everbook.data.local.data_store.DataStoreImpl
import com.byteflipper.everbook.data.local.dto.BookEntity
import com.byteflipper.everbook.data.local.room.BookDatabase
import com.byteflipper.everbook.data.local.room.DatabaseHelper
import com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser
import com.byteflipper.everbook.data.repository.AudiobookRepositoryImpl
import com.byteflipper.everbook.domain.audiobook.*
import com.google.gson.JsonParser
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class AudiobookRoomTest {
    @Test fun repeatedExternalDocumentResolvesToContainingBook() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(app, BookDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = AudiobookPlaybackStore(DataStoreImpl(app))
            val storage = object : com.byteflipper.everbook.domain.repository.FileSystemRepository {
                override suspend fun getFiles(query: String) = error("Unexpected scan")
                override suspend fun getBookFromFile(cachedFile: com.byteflipper.everbook.domain.file.CachedFile) =
                    error("Unexpected parse")
                override suspend fun copyExternalBookToPrivateStorage(uri: Uri) = error("Unexpected copy")
            }
            val imports = com.byteflipper.everbook.domain.use_case.file_system.ImportBookFromUri(storage, db, store)
            val entity = BookEntity(id = 43, title = "Audio", author = null, description = null,
                filePath = "book", scrollIndex = 0, scrollOffset = 0, progress = 0f, categoryId = 0,
                mediaType = "AUDIOBOOK")
            db.dao.insertBook(entity)
            val direct = Uri.parse("content://books/document/primary%3ABook%2F01.mp3")
            val viaTree = Uri.parse("content://books/tree/primary%3ABook/document/primary%3ABook%2F01.mp3")
            val copy = Uri.parse("content://inbox/932")
            val repo = AudiobookRepositoryImpl(db.audiobookDao, db.dao)
            repo.saveTracksAndChapters(43, listOf(AudiobookTrack(trackIndex = 0, title = "Track",
                uri = viaTree.toString(), filePath = "book/01.mp3", durationMs = 400, startOffsetMs = 0)), emptyList())
            imports.remember(listOf(copy), 43)
            val sources = listOf(copy, direct, viaTree)
            assertEquals(sources.associateWith { 43 to true }, imports.existing(sources))
            db.dao.deleteBooks(listOf(entity))
            assertTrue(imports.existing(sources).isEmpty())
            store.forget(setOf(43))
        } finally {
            db.close()
        }
    }

    @Test fun incompleteImportRollsBackBookAndCategories() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(app, BookDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = AudiobookRepositoryImpl(db.audiobookDao, db.dao)
            val entity = BookEntity(id = 77, title = "Incomplete", author = null, description = null,
                filePath = "book", scrollIndex = 0, scrollOffset = 0, progress = 0f, categoryId = 0,
                mediaType = "AUDIOBOOK")
            val empty = BookWithCover(BookMapperImpl().toBook(entity), null)
            val failure = runCatching { db.insertWithContents(entity, empty, repo) }.exceptionOrNull()
            assertTrue(failure.toString(), failure is IllegalArgumentException)
            assertTrue(db.dao.searchBooks("").isEmpty())
            assertTrue(db.bookCategoryDao.getCategoriesForBook(77).isEmpty())
            val track = AudiobookTrack(trackIndex = 0, title = "Part", uri = "file:///part",
                filePath = "part", durationMs = 1000, startOffsetMs = 0)
            val id = db.insertWithContents(entity, empty.copy(audiobookTracks = listOf(track)), repo)
            assertEquals(1, repo.getTracks(id).size)
            assertEquals(listOf(0), db.bookCategoryDao.getCategoriesForBook(id))
        } finally {
            db.close()
        }
    }

    @Test fun migrateImportReopenRestoreAndDelete() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val name = "audio-regression.db"
        app.deleteDatabase(name)
        val schema = File("schemas/com.byteflipper.everbook.data.local.room.BookDatabase/15.json")
        val entities = JsonParser.parseString(schema.readText()).asJsonObject["database"].asJsonObject["entities"].asJsonArray
        app.openOrCreateDatabase(name, 0, null).use { db ->
            entities.forEach {
                val entity = it.asJsonObject
                val table = entity["tableName"].asString
                db.execSQL(entity["createSql"].asString.replace("\${TABLE_NAME}", table))
                entity.getAsJsonArray("indices")?.forEach { index ->
                    db.execSQL(index.asJsonObject["createSql"].asString.replace("\${TABLE_NAME}", table))
                }
            }
            db.execSQL("INSERT INTO BookEntity VALUES (1,'Old',NULL,NULL,'test.epub',7,0,0.5,NULL,0,'PARSED_TEXT',1,0,0)")
            db.version = 15
        }
        fun open() = Room.databaseBuilder(app, BookDatabase::class.java, name)
            .addMigrations(DatabaseHelper.MIGRATION_15_16).build()

        suspend fun <T> withDatabase(block: suspend (BookDatabase) -> T): T {
            val db = open()
            return try {
                block(db)
            } finally {
                db.close()
            }
        }

        val id = withDatabase { db ->
            val original = db.dao.findBookById(1)
            assertEquals(16, db.openHelper.readableDatabase.version)
            assertEquals(7, original.scrollIndex)
            assertEquals(0.5f, original.progress, 0f)
            assertEquals("EBOOK", original.mediaType)
            assertEquals(0L, original.audioPositionMs)
            assertNull(original.series)
            assertNull(original.seriesNumber)
            db.dao.updateMetadata(1, null, null, null, "Old series", "2")
            assertEquals(original.copy(series = "Old series", seriesNumber = "2"), db.dao.findBookById(1))
            val id = db.dao.insertBook(BookEntity(
                title = "Audio", author = null, description = null, filePath = "book",
                scrollIndex = 0, scrollOffset = 0, progress = 0f, categoryId = 0,
                mediaType = "AUDIOBOOK", audioDurationMs = 1000
            )).toInt()
            val repo = AudiobookRepositoryImpl(db.audiobookDao, db.dao)
            val tracks = listOf(0L, 1000L).mapIndexed { i, length ->
                AudiobookTrack(trackIndex = i, title = "part$i", uri = Uri.fromFile(
                    File(app.cacheDir, "part$i").apply { writeText("audio-$i") }).toString(),
                    filePath = "part$i", durationMs = length, startOffsetMs = 0)
            }
            repo.saveTracksAndChapters(id, tracks, tracks.map {
                AudiobookChapter(chapterIndex = it.trackIndex, trackIndex = it.trackIndex, title = it.title,
                    startMs = 0, endMs = it.durationMs, bookStartMs = 0, bookEndMs = it.durationMs)
            })
            repo.upsertBookmark(AudiobookBookmark(bookId = id, trackIndex = 1, positionMs = 200,
                bookPositionMs = 200, chapterTitle = "part1", note = "mark"))
            repeat(2) { repo.resolveDuration(id, 0, 1000) }
            val form = db.dao.findBookById(id)
            repo.updatePlaybackPosition(id, 1, 200, .6f)
            repo.updateAudioSettings(id, 1.5f, true, 3)
            db.dao.updateBookDetails(id, "Renamed", form.author, form.description, form.filePath)
            db.dao.updateCover(id, "file:///cover")
            db.dao.updateCategoryForBooks(listOf(id), 2)
            val edited = db.dao.findBookById(id)
            assertEquals("Renamed", edited.title)
            assertEquals("file:///cover", edited.image)
            assertEquals(2, edited.categoryId)
            assertEquals(.6f, edited.progress, .0001f)
            assertEquals(1.5f, edited.audioPlaybackSpeed, .0001f)
            assertEquals(1, edited.audioTrackIndex)
            assertEquals(200L, edited.audioPositionMs)
            id
        }
        withDatabase { db ->
            val reopened = db.dao.findBookById(1)
            assertEquals("Old series", reopened.series)
            assertEquals("2", reopened.seriesNumber)
            assertEquals(7, reopened.scrollIndex)
            val repo = AudiobookRepositoryImpl(db.audiobookDao, db.dao)
            val files = AudiobookFiles(app, db, repo, AudiobookFileParser(app), AudiobookPlaybackStore(DataStoreImpl(app)))
            assertEquals(2000L, db.dao.findBookById(id).audioDurationMs)
            assertEquals(1000L, repo.getChapters(id)[1].bookStartMs)
            assertEquals(1200L, repo.observeBookmarks(id).first().single().bookPositionMs)
            assertEquals(200L, db.dao.findBookById(id).audioPositionMs)
            val archive = Uri.fromFile(File(app.cacheDir, "audio.json"))
            files.export(id, archive)
            val second = File(app.cacheDir, "part1")
            second.writeText("other-1")
            val mismatch = runCatching { files.restore(id, archive) }.exceptionOrNull()
            assertTrue(mismatch is IllegalArgumentException)
            assertEquals("mark", repo.observeBookmarks(id).first().single().note)
            assertEquals(200L, db.dao.findBookById(id).audioPositionMs)
            second.writeText("audio-1")
            files.applyLayout(id, null, listOf(1, 0))
            assertEquals(0, db.dao.findBookById(id).audioTrackIndex)
            db.audiobookDao.deleteBookmarksForBook(id)
            files.restore(id, archive)
            assertEquals(1, db.dao.findBookById(id).audioTrackIndex)
            assertEquals("mark", repo.observeBookmarks(id).first().single().note)
            val stored = BookMapperImpl().toBook(db.dao.findBookById(id))
            val bitmap = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
            files.applyLayout(id, null, null, BookWithCover(stored.copy(description = "Fresh"), bitmap,
                repo.getTracks(id), repo.getChapters(id)))
            val updated = db.dao.findBookById(id)
            assertEquals("Fresh", updated.description)
            assertNotEquals("file:///cover", updated.image)
            assertEquals(200L, updated.audioPositionMs)
            val store = AudiobookPlaybackStore(DataStoreImpl(app))
            store.link(id, 1)
            store.setPitchSemitones(id, 3)
            store.rememberSources(mapOf("source" to id))
            store.rememberBook(id)
            store.forget(setOf(1))
            assertNull(store.links()[id])
            assertEquals(3, store.getPitchSemitones(id))
            store.forget(setOf(id))
            assertNull(store.importedSource("source"))
            assertNull(store.lastBookId())
            assertEquals(0, store.getPitchSemitones(id))
            db.dao.deleteBooks(listOf(db.dao.findBookById(id)))
            assertTrue(repo.getTracks(id).isEmpty())
            assertTrue(repo.getChapters(id).isEmpty())
            assertTrue(repo.observeBookmarks(id).first().isEmpty())
        }
        app.deleteDatabase(name)
        Unit
    }
}
