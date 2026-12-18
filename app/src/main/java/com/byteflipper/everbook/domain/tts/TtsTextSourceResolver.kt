package com.byteflipper.everbook.domain.tts

import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.repository.BookTranslationRepository
import com.byteflipper.everbook.domain.use_case.translation.BookTranslationPlanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class TtsTextSourceResolver @Inject constructor(
    private val translations: BookTranslationRepository,
    private val planner: BookTranslationPlanner
) {
    /** Fail closed: a deleted/stale/changed translation must not silently become original. */
    suspend fun resolve(
        bookId: Int, original: List<ReaderText>, source: TtsTextSource
    ): List<ReaderText> = withContext(Dispatchers.Default) {
        val text = source.translationId?.let { id ->
            val translation = checkNotNull(translations.getTranslation(id)) {
                "Saved TTS translation is unavailable"
            }
            check(translation.bookId == bookId &&
                translation.sourceFingerprint == planner.fingerprint(original)) {
                "Saved TTS translation no longer matches this book"
            }
            planner.applyTranslation(original, translations.getEntries(id))
        } ?: original
        check(source.fingerprint.isEmpty() || source.fingerprint == ttsSourceFingerprint(text)) {
            "Saved TTS text has changed; start a new session"
        }
        text
    }
}
