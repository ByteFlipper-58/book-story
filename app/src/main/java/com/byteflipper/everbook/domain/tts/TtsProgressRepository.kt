package com.byteflipper.everbook.domain.tts

interface TtsProgressRepository {
    suspend fun save(bookId: Int, readerIndex: Int, totalReaderEntries: Int)
}
