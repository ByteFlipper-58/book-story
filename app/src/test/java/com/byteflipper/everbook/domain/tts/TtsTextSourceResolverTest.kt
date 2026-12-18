package com.byteflipper.everbook.domain.tts

import androidx.compose.ui.text.AnnotatedString
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.repository.BookTranslationRepository
import com.byteflipper.everbook.domain.translation.BookTranslation
import com.byteflipper.everbook.domain.translation.BookTranslationEntry
import com.byteflipper.everbook.domain.translation.BookTranslationEntryType
import com.byteflipper.everbook.domain.translation.BookTranslationStatus
import com.byteflipper.everbook.domain.translation.TranslationProviderMode
import com.byteflipper.everbook.domain.use_case.translation.BookTranslationPlanner
import java.lang.reflect.Proxy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsTextSourceResolverTest {
    private val planner = BookTranslationPlanner()
    private val original = listOf<ReaderText>(ReaderText.Text(AnnotatedString("Original.")))
    private val translated = listOf<ReaderText>(ReaderText.Text(AnnotatedString("Перевод."), source = "Перевод."))
    private var translation: BookTranslation? = BookTranslation(
        id = 42L, bookId = 7, providerMode = TranslationProviderMode.GOOGLE_TRANSLATE,
        sourceLanguageCode = "en", detectedSourceLanguageCode = "en", targetLanguageCode = "ru",
        requireWifi = false, status = BookTranslationStatus.COMPLETED,
        sourceFingerprint = planner.fingerprint(original), totalUnits = 1, completedUnits = 1,
        failedUnits = 0, errorMessage = null, createdAt = 1, updatedAt = 1,
        queuedAt = null, startedAt = null, lastAttemptAt = null, retryCount = 0, completedAt = 1
    )
    private var entries = listOf(BookTranslationEntry(
        42L, 0, BookTranslationEntryType.TEXT, "Original.", "Перевод.", "en", "ru", 1
    ))
    private val requestedIds = mutableListOf<Long>()
    private val repository = Proxy.newProxyInstance(
        BookTranslationRepository::class.java.classLoader,
        arrayOf(BookTranslationRepository::class.java)
    ) { _, method, args ->
        requestedIds += args[0] as Long
        when (method.name) {
            "getTranslation" -> translation
            "getEntries" -> entries
            else -> error("Unexpected repository call ${method.name}")
        }
    } as BookTranslationRepository
    private val resolver = TtsTextSourceResolver(repository, planner)

    @Test fun originalRestoresWithoutConsultingSelectedTranslation() = runTest {
        assertEquals(original, resolver.resolve(7, original,
            TtsTextSource(fingerprint = ttsSourceFingerprint(original))))
        assertTrue(requestedIds.isEmpty())
    }

    @Test fun exactSavedTranslationIdAndTextAreRestored() = runTest {
        val result = resolver.resolve(7, original, TtsTextSource(42, ttsSourceFingerprint(translated)))
        assertEquals(translated, result)
        assertEquals(listOf(42L, 42L), requestedIds)
    }

    @Test fun missingTranslationDoesNotSilentlyBecomeOriginal() = runTest {
        translation = null
        assertTrue(runCatching { resolver.resolve(7, original, TtsTextSource(42)) }.isFailure)
    }

    @Test fun translationForAnotherBookIsRejected() = runTest {
        translation = translation!!.copy(bookId = 99)
        assertTrue(runCatching { resolver.resolve(7, original, TtsTextSource(42)) }.isFailure)
    }

    @Test fun staleSourceOrEditedTranslationRejectsSavedCoordinates() = runTest {
        val source = TtsTextSource(42, ttsSourceFingerprint(translated))
        entries = entries.map { it.copy(translatedText = "Другой перевод.") }
        assertTrue(runCatching { resolver.resolve(7, original, source) }.isFailure)
        translation = translation!!.copy(sourceFingerprint = "changed")
        assertTrue(runCatching { resolver.resolve(7, original, source) }.isFailure)
    }

    @Test fun whitespaceChangesInvalidateUtf16Offsets() = runTest {
        val changed = listOf<ReaderText>(ReaderText.Text(AnnotatedString(" Original.")))
        assertTrue(ttsSourceFingerprint(original) != ttsSourceFingerprint(changed))
        assertTrue(runCatching { resolver.resolve(7, changed,
            TtsTextSource(fingerprint = ttsSourceFingerprint(original))) }.isFailure)
    }
}
