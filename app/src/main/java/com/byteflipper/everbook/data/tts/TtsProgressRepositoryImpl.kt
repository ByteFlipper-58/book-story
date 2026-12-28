package com.byteflipper.everbook.data.tts

import com.byteflipper.everbook.data.local.room.BookDao
import com.byteflipper.everbook.domain.tts.TtsProgressRepository
import com.byteflipper.everbook.domain.library.category.CategoryDefaults
import javax.inject.Inject

class TtsProgressRepositoryImpl @Inject constructor(private val books: BookDao) : TtsProgressRepository {
    override suspend fun save(bookId: Int, readerIndex: Int, totalReaderEntries: Int) {
        if (bookId < 0 || totalReaderEntries <= 1) return
        val progress = (readerIndex.toFloat() / (totalReaderEntries - 1)).coerceIn(0f, 1f)
        books.updateReadingPosition(bookId, readerIndex, progress)
        val book = books.findBookById(bookId)
        val status = CategoryDefaults.computeAutoStatus(
            current = book.categoryId, progress = progress, isOpening = false
        )
        if (status != book.categoryId) books.updateCategoryIfUnchanged(bookId, book.categoryId, status)
    }
}
