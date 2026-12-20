/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.repository

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import androidx.room.withTransaction
import com.byteflipper.everbook.data.local.room.BookDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import com.byteflipper.everbook.data.cache.ReaderTextCache
import com.byteflipper.everbook.data.di.ApplicationScope
import com.byteflipper.everbook.data.local.room.BookDao
import com.byteflipper.everbook.data.local.room.BookCategoryDao
import com.byteflipper.everbook.data.mapper.book.BookMapper
import com.byteflipper.everbook.data.parser.FileParser
import com.byteflipper.everbook.data.parser.TextParser
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.reader.hasReadableReaderText
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import com.byteflipper.everbook.domain.repository.BookRepository
import com.byteflipper.everbook.domain.repository.BookTranslationRepository
import com.byteflipper.everbook.domain.repository.BookTranslationWorkScheduler
import com.byteflipper.everbook.domain.repository.DataStoreRepository
import com.byteflipper.everbook.domain.util.CoverImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val GET_TEXT = "GET TEXT, REPO"
private const val GET_BOOKS = "GET BOOKS, REPO"
private const val GET_BOOKS_BY_ID = "GET BOOKS, REPO"
private const val INSERT_BOOK = "INSERT BOOK, REPO"
private const val UPDATE_BOOK = "UPDATE BOOK, REPO"
private const val DELETE_BOOKS = "DELETE BOOKS, REPO"
private const val CAN_RESET_COVER = "CAN RESET COVER, REPO"
private const val RESET_COVER = "RESET COVER, REPO"

@Suppress("DEPRECATION")
@Singleton
class BookRepositoryImpl @Inject constructor(
    private val application: Application,
    private val room: BookDatabase,
    private val audioPrefs: com.byteflipper.everbook.data.audiobook.AudiobookPlaybackStore,
    private val audioParser: com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser,
    private val database: BookDao,
    private val bookCategoryDao: BookCategoryDao,

    private val bookMapper: BookMapper,

    private val fileParser: FileParser,
    private val textParser: TextParser,
    private val readerTextCache: ReaderTextCache,
    private val bookTranslationRepository: BookTranslationRepository,
    private val bookTranslationWorkScheduler: BookTranslationWorkScheduler,
    private val audiobookRepository: AudiobookRepository,
    private val dataStoreRepository: DataStoreRepository,
    @ApplicationScope
    private val applicationScope: CoroutineScope
) : BookRepository {

    /**
     * Get all books matching [query] from database.
     * Empty [query] equals to all books.
     */
    override suspend fun getBooks(query: String): List<Book> = withContext(Dispatchers.IO) {
        Log.i(GET_BOOKS, "Searching for books with query: \"$query\".")
        val entities = database.searchBooks(query)

        Log.i(GET_BOOKS, "Found ${entities.size} books.")
        val ids = entities.map { it.id }
        // Batch the category and last-opened lookups (one query each) instead of two queries per
        // book — this loop runs on every library refresh, which the reader triggers frequently.
        val categoriesByBook = bookCategoryDao.getRefsForBooks(ids)
            .groupBy({ it.bookId }, { it.categoryId })
        val lastOpenedByBook = database.getLatestHistoryTimes(ids)
            .associate { it.bookId to it.time }

        entities.map { entity ->
            val book = bookMapper.toBook(entity)
            book.copy(
                lastOpened = lastOpenedByBook[book.id],
                categoryIds = categoriesByBook[book.id] ?: emptyList()
            )
        }
    }

    /**
     * Get all books that match given [ids].
     */
    override suspend fun getBooksById(ids: List<Int>): List<Book> = withContext(Dispatchers.IO) {
        Log.i(GET_BOOKS_BY_ID, "Getting books with ids: $ids.")
        val entities = database.findBooksById(ids)

        val entityIds = entities.map { it.id }
        val categoriesByBook = bookCategoryDao.getRefsForBooks(entityIds)
            .groupBy({ it.bookId }, { it.categoryId })
        val lastOpenedByBook = database.getLatestHistoryTimes(entityIds)
            .associate { it.bookId to it.time }

        entities.map { entity ->
            val book = bookMapper.toBook(entity)
            book.copy(
                lastOpened = lastOpenedByBook[book.id],
                categoryIds = categoriesByBook[book.id] ?: emptyList()
            )
        }
    }

    /**
     * Loads text from the book. Already formatted.
     */
    override suspend fun getBookText(
        bookId: Int,
        onChunk: (suspend (List<ReaderText>) -> Unit)?
    ): List<ReaderText> {
        if (bookId == -1) return emptyList()

        val book = database.findBookById(bookId)
        val cachedFile = getCachedFile(book.filePath)

        if (cachedFile == null || !cachedFile.canAccess()) {
            Log.e(GET_TEXT, "File [$bookId] does not exist")
            return emptyList()
        }

        readerTextCache.cancelWarmUp(bookId)

        readerTextCache.read(bookId, cachedFile, onChunk)
            ?.takeIf { it.hasReadableReaderText() }
            ?.let { readerText ->
                Log.i(GET_TEXT, "Successfully loaded cached text of [$bookId].")
                return readerText
            }

        val readerText = textParser.parse(cachedFile) { chunk ->
            if (chunk.isNotEmpty()) {
                onChunk?.invoke(chunk)
            }
        }

        if (!readerText.hasReadableReaderText()) {
            Log.e(GET_TEXT, "Could not load text from [$bookId].")
            return emptyList()
        }

        applicationScope.launch {
            readerTextCache.write(bookId, cachedFile, readerText)
        }

        Log.i(GET_TEXT, "Successfully loaded text of [$bookId] with markdown.")
        return readerText
    }

    /**
     * Inserts book in database.
     * Creates covers folder, which contains cover.
     */
    override suspend fun insertBook(
        bookWithCover: BookWithCover
    ): Int {
        Log.i(INSERT_BOOK, "Inserting ${bookWithCover.book.title}.")

        val covers = BookCoverFiles(application)
        val cover = withContext(Dispatchers.IO) { bookWithCover.coverImage?.let(covers::write) }
        val updatedBook = bookWithCover.book.copy(coverImage = cover)
        val generatedId = try {
            room.insertWithContents(bookMapper.toBookEntity(updatedBook), bookWithCover, audiobookRepository)
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) covers.discard(cover?.toString())
            throw e
        }
        Log.i(INSERT_BOOK, "Successfully inserted book.")

        if (!updatedBook.isAudiobook) {
            applicationScope.launch {
                if (!dataStoreRepository.getAllSettings().readerCacheWarmUp) return@launch
                val cachedFile = getCachedFile(updatedBook.filePath) ?: return@launch
                readerTextCache.warmUp(generatedId, cachedFile) {
                    textParser.parse(cachedFile)
                }
            }
        }

        return generatedId
    }

    override suspend fun updateMetadata(
        bookId: Int,
        title: String?,
        author: String?,
        description: String?,
        series: String?,
        seriesNumber: String?,
        cover: CoverImage?
    ) {
        // Finish the file handoff even if the screen closes while Room commits.
        withContext(Dispatchers.IO + NonCancellable) {
            val covers = BookCoverFiles(application)
            covers.replaceForMetadata(cover) { staged ->
                database.replaceMetadata(bookId, title, author, description, series, seriesNumber, staged)
            }
        }
    }

    override suspend fun updateBook(book: Book) {
        // A form can stay open while the player writes progress, settings and category changes.
        if (book.isAudiobook) {
            val details = bookMapper.toBookEntity(book)
            database.updateBookDetails(
                details.id,
                details.title,
                details.author,
                details.description,
                details.filePath,
                details.series,
                details.seriesNumber
            )
            return
        }
        val entity = database.findBookById(book.id)
        database.updateBooks(
            listOf(
                bookMapper.toBookEntity(
                    book.copy(
                        coverImage = if (entity.image != null) entity.image.toUri() else null
                    )
                )
            )
        )

        // Переписываем связи категорий ТОЛЬКО когда основная категория действительно изменилась.
        // Ридер вызывает updateBook на каждое изменение прогресса при прокрутке, а categoryId при
        // чтении не меняется — безусловный deleteByBook + insertAll на каждый такой сейв был чистым
        // write-amplification (и инвалидировал Room-обсерверы BookCategoryCrossRef на каждый скролл).
        // entity здесь — состояние ДО обновления, поэтому сравнение корректно. Для plural-модели
        // по-прежнему используется setCategories().
        if (entity.categoryId != book.categoryId) {
            bookCategoryDao.deleteByBook(book.id)
            val refs = mutableListOf<com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef>()
            refs.add(com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(book.id, 0))
            if (book.categoryId != 0) refs.add(com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(book.id, book.categoryId))
            bookCategoryDao.insertAll(refs)
        }
    }

    /**
     * Update cover image of the book. Deletes old cover and replaces with new.
     */
    override suspend fun updateCoverImageOfBook(
        bookWithOldCover: Book,
        newCoverImage: CoverImage?
    ) {
        Log.i(UPDATE_BOOK, "Updating cover image: ${bookWithOldCover.title}.")

        val book = database.findBookById(bookWithOldCover.id)
        val covers = BookCoverFiles(application)
        val uri = withContext(Dispatchers.IO) {
            newCoverImage?.let { covers.write(it) }
        }
        database.updateCover(bookWithOldCover.id, uri?.toString())
        covers.discard(book.image)
        Log.i(UPDATE_BOOK, "Successfully updated cover image.")
    }

    /**
     * Delete books.
     * Also deletes cover image and text from internal storage.
     */
    override suspend fun deleteBooks(books: List<Book>) {
        Log.i(DELETE_BOOKS, "Deleting books.")

        val filesDir = application.filesDir
        val coversDir = File(filesDir, "covers")

        if (!coversDir.exists()) {
            Log.i(DELETE_BOOKS, "Created covers folder.")
            coversDir.mkdirs()
        }

        for (b in books) {
            bookCategoryDao.deleteByBook(b.id)
            readerTextCache.delete(b.id)
            bookTranslationRepository.getTranslations(b.id).forEach { translation ->
                bookTranslationWorkScheduler.cancel(translation.id)
            }
            bookTranslationRepository.deleteTranslationsForBook(b.id)
            database.deleteBookmarksForBook(b.id)
            if (b.isAudiobook) {
                audiobookRepository.deleteAllForBook(b.id)
            }

            if (b.coverImage != null) {
                try {
                    val fileToDelete = File(
                        "$coversDir${File.separator}${b.coverImage?.path?.substringAfterLast(File.separator)}"
                    )

                    if (fileToDelete.exists()) {
                        fileToDelete.delete()
                    }
                } catch (e: Exception) {
                    Log.e(DELETE_BOOKS, "Could not delete cover image.")
                    e.printStackTrace()
                }
            }
        }

        database.deleteBooks(
            books.map {
                val book = database.findBookById(it.id)
                book
            }
        )

        audioPrefs.forget(books.mapTo(hashSetOf()) { it.id })
        Log.i(DELETE_BOOKS, "Successfully deleted books.")
    }

    override fun cancelReaderCacheWarmUps() {
        readerTextCache.cancelWarmUps()
    }

    /**
     * @return Whether can reset cover image (restore default).
     */
    private suspend fun originalCover(book: com.byteflipper.everbook.data.local.dto.BookEntity,
                                      source: CachedFile): Bitmap? {
        if (book.mediaType != "AUDIOBOOK") return fileParser.parse(source)?.coverImage
        return audioParser.coverOnly(source, audiobookRepository.getTracks(book.id))
    }

    override suspend fun canResetCover(bookId: Int): Boolean {
        val book = database.findBookById(bookId)

        val cachedFile = getCachedFile(book.filePath)

        if (cachedFile == null || !cachedFile.canAccess()) {
            return false
        }

        val defaultCoverUncompressed = originalCover(book, cachedFile)
            ?: return false

        if (book.image == null) {
            Log.i(CAN_RESET_COVER, "Can reset cover image. (current is null)")
            return true
        }

        val stream = ByteArrayOutputStream()
        defaultCoverUncompressed.copy(Bitmap.Config.RGB_565, false).compress(
            Bitmap.CompressFormat.WEBP,
            20,
            stream
        )
        val byteArray = stream.toByteArray()
        val defaultCover = BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)

        val currentCover = try {
            MediaStore.Images.Media.getBitmap(
                application.contentResolver,
                book.image.toUri()
            )
        } catch (e: Exception) {
            Log.i(CAN_RESET_COVER, "Can reset cover image. (could not get current)")
            e.printStackTrace()
            return true
        }

        return !defaultCover.sameAs(currentCover)
    }

    /**
     * Reset cover image to default.
     * If there is no default cover, returns false.
     */
    override suspend fun resetCoverImage(bookId: Int): Boolean {
        val book = database.findBookById(bookId)
        val cachedFile = getCachedFile(book.filePath)

        if (cachedFile == null || !cachedFile.canAccess()) {
            return false
        }

        val defaultCover = originalCover(book, cachedFile)
            ?: return false
        updateCoverImageOfBook(bookMapper.toBook(book), defaultCover)

        Log.i(RESET_COVER, "Successfully reset cover image.")
        return true
    }


    override suspend fun setCategories(bookId: Int, categoryIds: List<Int>) {
        val finalIds = (categoryIds + 0).distinct()

        bookCategoryDao.deleteByBook(bookId)
        val refs = finalIds.map { cid -> com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(bookId, cid) }
        bookCategoryDao.insertAll(refs)

        val primaryCategoryId = finalIds.firstOrNull { it != 0 } ?: 0
        database.updateCategoryForBooks(listOf(bookId), primaryCategoryId)
    }

    override suspend fun addBookToCategory(bookId: Int, categoryId: Int) {
        if (categoryId == 0) return // already ensured
        bookCategoryDao.insertAll(
            listOf(
                com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(bookId, categoryId)
            )
        )

        database.updateCategoryIfUnchanged(bookId, expected = 0, next = categoryId)
    }

    override suspend fun removeBookFromCategory(bookId: Int, categoryId: Int) {
        if (categoryId == 0) return
        bookCategoryDao.delete(bookId, categoryId)

        database.updateCategoryIfUnchanged(bookId, expected = categoryId, next = 0)
    }

    override suspend fun getLastOpenedByBookInCategory(categoryId: Int): Map<Int, Long> =
        withContext(Dispatchers.IO) {
            database.getLatestHistoryTimesByCategory(categoryId)
                .associate { it.bookId to it.time }
        }

    override suspend fun setCategoryForBooks(bookIds: List<Int>, categoryId: Int) =
        withContext(Dispatchers.IO) {
            if (bookIds.isEmpty()) return@withContext

            val finalIds = if (categoryId == 0) listOf(0) else listOf(0, categoryId)
            val refs = bookIds.flatMap { bookId ->
                finalIds.map { cid ->
                    com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(bookId, cid)
                }
            }

            bookCategoryDao.deleteByBooks(bookIds)
            bookCategoryDao.insertAll(refs)
            database.updateCategoryForBooks(bookIds, categoryId)
        }

    private fun getCachedFile(path: String): CachedFile? {
        val localFile = File(path)
        val builder = if (localFile.exists() && localFile.canRead()) {
            CachedFileCompat.build(
                name = localFile.name,
                path = localFile.absolutePath,
                size = localFile.length(),
                lastModified = localFile.lastModified(),
                isDirectory = localFile.isDirectory
            )
        } else {
            CachedFileCompat.build(
                name = path.substringAfterLast(File.separator),
                path = path,
                isDirectory = false
            )
        }

        return CachedFileCompat.fromFullPath(
            context = application,
            path = path,
            builder = builder
        )
    }

}

internal suspend fun BookDatabase.insertWithContents(
    bookToInsert: com.byteflipper.everbook.data.local.dto.BookEntity,
    bookWithCover: BookWithCover,
    audiobookRepository: AudiobookRepository
): Int = withTransaction {
    val generatedId = dao.insertBook(bookToInsert).toInt()

    val refs = mutableListOf<com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef>()
    refs.add(com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(generatedId, 0))
    if (bookToInsert.categoryId != 0) {
        refs.add(com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef(generatedId, bookToInsert.categoryId))
    }
    bookCategoryDao.insertAll(refs)
    if (bookToInsert.mediaType == "AUDIOBOOK") {
        require(bookWithCover.audiobookTracks.isNotEmpty())
        audiobookRepository.saveTracksAndChapters(
            bookId = generatedId,
            tracks = bookWithCover.audiobookTracks,
            chapters = bookWithCover.audiobookChapters
        )
    }
    generatedId
}
