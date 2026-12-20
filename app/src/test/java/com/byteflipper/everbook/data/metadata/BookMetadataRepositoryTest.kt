/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import android.app.Application
import com.byteflipper.everbook.BuildConfig
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import com.byteflipper.everbook.data.repository.BookCoverFiles
import com.byteflipper.everbook.data.local.room.BookDatabase
import com.byteflipper.everbook.data.local.room.DatabaseHelper
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.library.book.BookMediaType
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.domain.metadata.BookMetadataApplyOptions
import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchQuery
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.repository.BookRepository
import com.byteflipper.everbook.domain.ui.UIText
import com.byteflipper.everbook.domain.use_case.metadata.AppliedMetadataField
import com.byteflipper.everbook.domain.use_case.metadata.ApplyBookMetadata
import com.byteflipper.everbook.domain.util.CoverImage
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class BookMetadataRepositoryTest {

    private fun buildRepo(transport: MetadataHttpTransport): BookMetadataRepositoryImpl =
        BookMetadataRepositoryImpl(
            googleBooksProvider = GoogleBooksMetadataProvider(transport),
            openLibraryProvider = OpenLibraryMetadataProvider(transport),
            itunesProvider = ItunesMetadataProvider(transport),
            audibleProvider = AudibleMetadataProvider(transport),
            fantLabProvider = FantLabMetadataProvider(transport),
            internetArchiveProvider = InternetArchiveMetadataProvider(transport),
            transport = transport
        )

    @Test
    fun liveCatalogSmokeTest() {
        org.junit.Assume.assumeTrue(System.getenv("EVERBOOK_LIVE_METADATA") == "1")
        runBlocking {
            val repo = buildRepo(HttpUrlMetadataTransport())
            for (query in listOf(
                BookMetadataSearchQuery("Dune", authorHint = "Frank Herbert"),
                BookMetadataSearchQuery("\u0414\u044e\u043d\u0430", authorHint = "\u0424\u0440\u044d\u043d\u043a \u0413\u0435\u0440\u0431\u0435\u0440\u0442")
            )) {
                val result = repo.searchProgressive(query).toList().last()
                assertTrue(result.isComplete)
                assertEquals(BookMetadataSource.enabled.toSet(), result.completedSources)
                for (source in result.completedSources) {
                    val hits = result.candidates.filter { it.source == source }
                    val top = hits.firstOrNull()
                    println("LIVE ${query.query} $source failed=${source in result.failedSources} hits=${hits.size} top=${top?.title} / ${top?.author}")
                }
            }
        }
    }

    @Test
    fun googleBooksFilterOnlySendsRequestsInDebug() = runBlocking {
        var requested = false
        val repo = buildRepo(object : MetadataHttpTransport {
            override suspend fun getText(url: String, headers: Map<String, String>): String {
                requested = true
                return "{}"
            }

            override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray? = null
        })
        val google = BookMetadataSource.GOOGLE_BOOKS
        val result = repo.searchProgressive(
            BookMetadataSearchQuery("Dune", sourceFilter = google)
        ).toList().single()
        assertTrue(result.isComplete)
        assertEquals(BuildConfig.DEBUG, requested)
        assertEquals(BuildConfig.DEBUG, google in result.completedSources)
        assertEquals(if (BuildConfig.DEBUG) 6 else 5, BookMetadataSource.enabled.size)
    }

    @Test
    fun sourceTimeoutCompletesSearchAsFailure() = runBlocking {
        val repo = buildRepo(object : MetadataHttpTransport {
            override suspend fun getText(url: String, headers: Map<String, String>): String =
                kotlinx.coroutines.awaitCancellation()

            override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray? = null
        })
        val source = BookMetadataSource.FANTLAB
        val result = repo.searchProgressive(
            BookMetadataSearchQuery(query = "Timeout", sourceFilter = source)
        ).toList().single()
        assertTrue(result.isComplete)
        assertTrue(result.allSourcesFailed)
        assertEquals(setOf(source), result.completedSources)
        assertEquals(setOf(source), result.failedSources)
    }

    @Test
    fun searchAggregatesSourcesSurvivesPartialFailureAndBoostsAudiobooks() = runBlocking {
        val transport = object : MetadataHttpTransport {
            override suspend fun getText(url: String, headers: Map<String, String>): String {
                return when {
                    url.contains("googleapis.com") -> throw IOException("Rate limited")
                    url.contains("openlibrary.org/search.json") -> """
                        {
                          "docs": [{
                            "key": "/works/OL1W",
                            "title": "Dune",
                            "author_name": ["Frank Herbert"],
                            "cover_i": 42
                          }]
                        }
                    """.trimIndent()
                    url.contains("itunes.apple.com") -> """
                        {
                          "results": [{
                            "wrapperType": "audiobook",
                            "collectionId": 99,
                            "collectionName": "Dune (Dune Chronicles, Book 1)",
                            "artistName": "Frank Herbert",
                            "description": "Full audiobook description with lots of details about Arrakis and Paul Atreides.",
                            "artworkUrl100": "https://example.com/100x100bb.jpg"
                          }]
                        }
                    """.trimIndent()
                    url.contains("api.audible.com") -> """
                        {
                          "products": [{
                            "asin": "B002V1OF70",
                            "title": "Dune",
                            "authors": [{"name": "Frank Herbert"}],
                            "publisher_summary": "Audible summary.",
                            "series": [{"title": "Dune", "sequence": "1"}],
                            "product_images": {"1024": "https://example.com/audible1024.jpg"}
                          }]
                        }
                    """.trimIndent()
                    url.contains("api.fantlab.ru") -> """{"matches": []}"""
                    url.contains("archive.org") -> """{"response": {"docs": []}}"""
                    else -> error("Unexpected url $url")
                }
            }

            override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray? = null
        }

        val repo = buildRepo(transport)

        val emissions = repo.searchProgressive(
            BookMetadataSearchQuery(
                query = "Dune",
                authorHint = "Frank Herbert",
                preferAudiobooks = true
            )
        ).toList()

        assertEquals((1..BookMetadataSource.enabled.size).toList(), emissions.map { it.completedSources.size })
        assertFalse(emissions.first().isComplete)
        val result = emissions.last()
        assertTrue(result.isComplete)
        assertFalse(result.allSourcesFailed)
        val expectedFailures = if (BuildConfig.DEBUG) setOf(BookMetadataSource.GOOGLE_BOOKS) else emptySet()
        assertEquals(expectedFailures, result.failedSources)
        assertEquals(3, result.candidates.size)
        assertTrue(result.candidates.first().isAudiobookResult)
        assertTrue(result.candidates.first().matchConfidence >= 0.70f)
    }

    @Test
    fun rankingDemotesSummariesPrefersMatchingScriptAndFoldsYoAndDeduplicates() {
        val unusedTransport = object : MetadataHttpTransport {
            override suspend fun getText(url: String, headers: Map<String, String>): String = ""
            override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray? = null
        }
        val repo = buildRepo(unusedTransport)

        val candidates = listOf(
            BookMetadataCandidate(
                id = "gb:summary",
                source = BookMetadataSource.GOOGLE_BOOKS,
                title = "Мёртвые души: краткое содержание и анализ произведения",
                author = "Николай Гоголь",
                description = "Шпаргалка для школьников.",
                coverHdUrls = listOf("https://example.com/1.jpg")
            ),
            BookMetadataCandidate(
                id = "gb:unrelated_title",
                source = BookMetadataSource.GOOGLE_BOOKS,
                title = "Другая случайная книга",
                author = "Николай Гоголь",
                coverHdUrls = listOf("https://example.com/unrelated.jpg")
            ),
            BookMetadataCandidate(
                id = "gb:dup_poor",
                source = BookMetadataSource.GOOGLE_BOOKS,
                title = "Мертвые души",
                author = "Николай Гоголь"
            ),
            BookMetadataCandidate(
                id = "gb:dup_rich",
                source = BookMetadataSource.GOOGLE_BOOKS,
                title = "Мёртвые души",
                author = "Николай Гоголь",
                description = "Классическая поэма Н. В. Гоголя о приключениях Чичикова в губернском городе NN и поисках мёртвых душ.",
                coverHdUrls = listOf("https://example.com/hd.jpg")
            ),
            BookMetadataCandidate(
                id = "ol:wrong_author",
                source = BookMetadataSource.OPEN_LIBRARY,
                title = "Мертвые души",
                author = "Иван Иванов",
                coverHdUrls = listOf("https://example.com/wrong.jpg")
            )
        )

        val ranked = repo.rankCandidates(
            candidates = candidates,
            request = BookMetadataSearchQuery(
                query = "Мертвые души",
                authorHint = "Гоголь"
            )
        )

        // Wrong author ("Иван Иванов"), derivative summary, and unrelated title are strictly filtered out;
        // same-source duplicate collapses to the richer HD entry.
        assertEquals(1, ranked.size)
        assertEquals("gb:dup_rich", ranked.single().id)
        assertTrue(ranked.single().matchConfidence >= 0.70f)

        // Cross-script phonetic matching keeps Frank Herbert for Cyrillic query "Фрэнк Герберт"
        // while rejecting Stephen King's "The Dune".
        val crossScript = repo.rankCandidates(
            candidates = listOf(
                BookMetadataCandidate(
                    id = "audible:herbert",
                    source = BookMetadataSource.AUDIBLE,
                    title = "Dune",
                    author = "Frank Herbert",
                    coverHdUrls = listOf("https://example.com/dune.jpg")
                ),
                BookMetadataCandidate(
                    id = "fantlab:king",
                    source = BookMetadataSource.FANTLAB,
                    title = "Дюна",
                    author = "Стивен Кинг",
                    coverHdUrls = listOf("https://example.com/king.jpg")
                )
            ),
            request = BookMetadataSearchQuery(
                query = "Дюна",
                authorHint = "Фрэнк Герберт"
            )
        )
        assertEquals(listOf("audible:herbert"), crossScript.map { it.id })
    }

    @Test
    fun downloadBestCoverSkipsTinyPlaceholderAndUsesNextValidHdUrl() = runBlocking {
        val tinyBytes = encodePng(32, 32)
        val hdBytes = encodePng(600, 900)

        val transport = object : MetadataHttpTransport {
            override suspend fun getText(url: String, headers: Map<String, String>): String = ""
            override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray? {
                return when (url) {
                    "https://example.com/broken.jpg" -> null
                    "https://example.com/tiny.jpg" -> tinyBytes
                    "https://example.com/hd.jpg" -> hdBytes
                    else -> null
                }
            }
        }

        val repo = buildRepo(transport)

        val candidate = BookMetadataCandidate(
            id = "test:1",
            source = BookMetadataSource.GOOGLE_BOOKS,
            title = "Dune",
            coverHdUrls = listOf(
                "https://example.com/broken.jpg",
                "https://example.com/tiny.jpg",
                "https://example.com/hd.jpg"
            )
        )

        val bitmap = repo.downloadBestCover(candidate)
        assertNotNull(bitmap)
        assertEquals(600, bitmap!!.width)
        assertEquals(900, bitmap.height)
        bitmap.recycle()
    }

    @Test
    fun applyBookMetadataEnrichesOpenLibraryAndPreservesExistingFieldsWhenDisabled() = runBlocking {
        val hdBytes = encodePng(400, 600)
        val transport = object : MetadataHttpTransport {
            override suspend fun getText(url: String, headers: Map<String, String>): String {
                assertTrue(url.endsWith("/works/OL893415W.json"))
                return """{"description": {"value": "Full OpenLibrary annotation for Dune."}}"""
            }

            override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray {
                return hdBytes
            }
        }

        val metadataRepo = buildRepo(transport)

        val fakeBookRepo = FakeBookRepository(
            initial = Book(
                id = 7,
                title = "01_dune_custom",
                author = UIText.StringValue("Old Author"),
                description = null,
                series = null,
                seriesNumber = null,
                filePath = "/books/dune.txt",
                coverImage = null,
                scrollIndex = 0,
                scrollOffset = 0,
                progress = 0f,
                lastOpened = null
            )
        )

        val applyUseCase = ApplyBookMetadata(metadataRepo, fakeBookRepo)
        val candidate = BookMetadataCandidate(
            id = "ol:/works/OL893415W",
            source = BookMetadataSource.OPEN_LIBRARY,
            title = "Dune",
            author = "Frank Herbert",
            description = "Short.",
            series = "Dune Chronicles",
            seriesNumber = "1",
            coverHdUrls = listOf("https://covers.openlibrary.org/b/id/1-L.jpg?default=false"),
            openLibraryWorkKey = "/works/OL893415W"
        )

        val result = applyUseCase.execute(
            currentBook = fakeBookRepo.stored,
            candidate = candidate,
            options = BookMetadataApplyOptions(
                applyCover = true,
                applyTitle = false, // keep user's existing title
                applyAuthor = true,
                applyDescription = true,
                applySeries = true
            )
        )

        assertFalse(result.coverDownloadFailed)
        assertEquals("01_dune_custom", result.updatedBook.title)
        assertEquals("Frank Herbert", result.updatedBook.author.getAsString())
        assertEquals("Full OpenLibrary annotation for Dune.", result.updatedBook.description)
        assertEquals("Dune Chronicles", result.updatedBook.series)
        assertEquals("1", result.updatedBook.seriesNumber)
        assertNotNull(result.updatedBook.coverImage)
        assertEquals(
            setOf(
                AppliedMetadataField.AUTHOR,
                AppliedMetadataField.DESCRIPTION,
                AppliedMetadataField.SERIES,
                AppliedMetadataField.COVER
            ),
            result.appliedFields
        )
    }

    @Test
    fun roomMigration16To17PreservesBooksAndStoresSeriesForEbooksAndAudiobooks() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val name = "metadata-migration-16-17.db"
        app.deleteDatabase(name)
        val schema = File("schemas/com.byteflipper.everbook.data.local.room.BookDatabase/16.json")
        val entities = JsonParser.parseString(schema.readText())
            .asJsonObject["database"].asJsonObject["entities"].asJsonArray

        app.openOrCreateDatabase(name, 0, null).use { db ->
            entities.forEach { el ->
                val entity = el.asJsonObject
                val table = entity["tableName"].asString
                db.execSQL(entity["createSql"].asString.replace("\${TABLE_NAME}", table))
                entity.getAsJsonArray("indices")?.forEach { idx ->
                    db.execSQL(idx.asJsonObject["createSql"].asString.replace("\${TABLE_NAME}", table))
                }
            }
            db.execSQL(
                "INSERT INTO BookEntity VALUES " +
                    "(1,'Dune','Frank Herbert',NULL,'dune.txt',0,0,0.0,NULL,0,'PARSED_TEXT',1,0,0,'AUDIOBOOK',0,5000,10000,1.0,0,0)"
            )
            db.version = 16
        }

        val db = Room.databaseBuilder(app, BookDatabase::class.java, name)
            .addMigrations(DatabaseHelper.MIGRATION_16_17)
            .allowMainThreadQueries()
            .build()
        try {
            val migrated = db.dao.findBookById(1)
            assertNull(migrated.series)
            assertNull(migrated.seriesNumber)
            assertEquals(5000L, migrated.audioPositionMs)

            db.dao.updateBookDetails(
                bookId = 1,
                title = "Dune",
                author = "Frank Herbert",
                description = "Desert planet Arrakis",
                filePath = "dune.txt",
                series = "Dune Chronicles",
                seriesNumber = "1"
            )
            val updated = db.dao.findBookById(1)
            assertEquals("Dune Chronicles", updated.series)
            assertEquals("1", updated.seriesNumber)
            assertEquals("Desert planet Arrakis", updated.description)
            // Audio progress must remain intact.
            assertEquals(5000L, updated.audioPositionMs)

            assertEquals(1, db.dao.updateMetadata(1, "New title", null, null, null, null))
            val renamed = db.dao.findBookById(1)
            assertEquals(updated.copy(title = "New title"), renamed)
            db.dao.replaceMetadata(1, null, null, null, "Another series", null, null)
            val next = renamed.copy(series = "Another series", seriesNumber = null)
            assertEquals(next, db.dao.findBookById(1))
            val oldCover = db.dao.replaceMetadata(1, "Combined", null, null, null, null, "new.webp")
            assertEquals(next.image, oldCover)
            val combined = next.copy(title = "Combined", image = "new.webp")
            assertEquals(combined, db.dao.findBookById(1))

            db.openHelper.writableDatabase.execSQL("""
                CREATE TRIGGER reject_metadata BEFORE UPDATE ON bookentity
                BEGIN SELECT RAISE(ABORT, 'metadata write rejected'); END
            """.trimIndent())
            val bitmap = Bitmap.createBitmap(120, 180, Bitmap.Config.ARGB_8888)
            var staged: File? = null
            try {
                BookCoverFiles(app).replaceForMetadata(bitmap) { image ->
                    staged = File(requireNotNull(Uri.parse(requireNotNull(image)).path))
                    assertTrue(staged!!.exists())
                    db.dao.replaceMetadata(1, "Rejected", null, null, null, null, image)
                }
                org.junit.Assert.fail("Expected SQLite to reject the update")
            } catch (_: android.database.sqlite.SQLiteException) {
                assertFalse(requireNotNull(staged).exists())
                assertEquals(combined, db.dao.findBookById(1))
            } finally {
                bitmap.recycle()
            }
        } finally {
            db.close()
            app.deleteDatabase(name)
        }
    }

    private fun encodePng(width: Int, height: Int): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            bmp.recycle()
        }
    }

    private class FakeBookRepository(initial: Book) : BookRepository {
        var stored: Book = initial

        override suspend fun getBooks(query: String): List<Book> = listOf(stored)
        override suspend fun getBooksById(ids: List<Int>): List<Book> =
            if (stored.id in ids) listOf(stored) else emptyList()
        override suspend fun getBookText(bookId: Int, onChunk: (suspend (List<ReaderText>) -> Unit)?): List<ReaderText> =
            emptyList()
        override suspend fun insertBook(bookWithCover: BookWithCover): Int = stored.id
        override suspend fun updateMetadata(
            bookId: Int,
            title: String?,
            author: String?,
            description: String?,
            series: String?,
            seriesNumber: String?,
            cover: CoverImage?
        ) {
            check(stored.id == bookId)
            if (cover != null) updateCoverImageOfBook(stored, cover)
            stored = stored.copy(
                title = title ?: stored.title,
                author = author?.let { UIText.StringValue(it) } ?: stored.author,
                description = description ?: stored.description,
                series = series ?: stored.series,
                seriesNumber = if (series == null) stored.seriesNumber else seriesNumber
            )
        }

        override suspend fun updateBook(book: Book) {
            stored = book
        }
        override suspend fun updateCoverImageOfBook(
            bookWithOldCover: Book,
            newCoverImage: CoverImage?
        ) {
            stored = stored.copy(
                coverImage = if (newCoverImage != null) Uri.parse("file:///covers/hd-cover.webp") else null
            )
        }
        override suspend fun deleteBooks(books: List<Book>) = Unit
        override fun cancelReaderCacheWarmUps() = Unit
        override suspend fun canResetCover(bookId: Int): Boolean = false
        override suspend fun resetCoverImage(bookId: Int): Boolean = false
        override suspend fun setCategories(bookId: Int, categoryIds: List<Int>) = Unit
        override suspend fun addBookToCategory(bookId: Int, categoryId: Int) = Unit
        override suspend fun removeBookFromCategory(bookId: Int, categoryId: Int) = Unit
        override suspend fun getLastOpenedByBookInCategory(categoryId: Int): Map<Int, Long> = emptyMap()
        override suspend fun setCategoryForBooks(bookIds: List<Int>, categoryId: Int) = Unit
    }
}
