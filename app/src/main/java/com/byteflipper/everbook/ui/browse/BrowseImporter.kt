package com.byteflipper.everbook.ui.browse

import com.byteflipper.everbook.data.audiobook.AudiobookFiles
import com.byteflipper.everbook.data.audiobook.AudiobookController
import com.byteflipper.everbook.data.audiobook.AudiobookPlaybackStore
import com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser
import com.byteflipper.everbook.domain.ui.UIText
import com.byteflipper.everbook.domain.use_case.book.InsertBook
import com.byteflipper.everbook.domain.use_case.data_store.GetAllSettings
import com.byteflipper.everbook.data.parser.audiobook.NaturalOrderComparator
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookCandidate
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.domain.use_case.file_system.GetBookFromFile
import javax.inject.Inject
import com.byteflipper.everbook.data.parser.audiobook.AudioSidecars
import com.byteflipper.everbook.domain.file.CachedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BrowseImporter @Inject constructor(
    private val parser: AudiobookFileParser,
    private val audioFiles: AudiobookFiles,
    private val controller: dagger.Lazy<AudiobookController>,
    private val prefs: AudiobookPlaybackStore,
    private val getBookFromFile: GetBookFromFile,
    private val insertBook: InsertBook,
    private val getAllSettings: GetAllSettings
) {
    suspend fun prepare(file: SelectableFile): List<SelectableNullableBook> {
        val audio = file.audio ?: return listOf(SelectableNullableBook(getBookFromFile.execute(file.data), true))
        return parser.discovery.resolve(audio).map { preview(it) }.ifEmpty {
            listOf(SelectableNullableBook(NullableBook.Null(audio.title,
                UIText.StringResource(R.string.audio_failed)), false))
        }
    }

    suspend fun edit(
        original: List<SelectableNullableBook>,
        item: SelectableNullableBook,
        edit: AudioEdit
    ): List<SelectableNullableBook> {
        val plan = item.audio ?: return original
        val selected = original.filter { it.selected && it.audio != null && it.audio.updateId == null }
        val replace = if (edit == AudioEdit.Merge) selected else listOf(item)
        val plans = when (edit) {
            is AudioEdit.Apply -> listOf(edit.plan)
            AudioEdit.Split -> plan.split()
            AudioEdit.Merge -> {
                if (selected.size < 2) return original
                val parts = selected.mapNotNull { it.audio }
                val tracks = parts.flatMap { it.tracks }.sortedWith { a, b ->
                    NaturalOrderComparator.compare(a.path, b.path)
                }
                listOf(plan.copy(root = tracks.first(), tracks = tracks, separate = false,
                    covers = parts.flatMap { it.covers }.distinctBy { it.path },
                    descriptions = parts.flatMap { it.descriptions }.distinctBy { it.path },
                    sheets = emptyList(), companionBook = null, linkText = false, confidence = 100))
            }
        }
        val replacements = plans.map { preview(it).copy(selected = item.selected) }
        return original.flatMap {
            when (it) {
                replace.first() -> replacements
                in replace -> emptyList()
                else -> listOf(it)
            }
        }
    }

    suspend fun importBooks(
        booksToInsert: List<SelectableNullableBook>,
        onInserted: suspend (com.byteflipper.everbook.domain.library.book.BookWithCover, Int) -> Unit = { _, _ -> }
    ): Boolean {
        val ids = mutableMapOf<String, Int>()
        val linked = booksToInsert.mapNotNull { it.audio }.filter { it.linkText }
        val additional = linked.mapNotNull { it.companionBook }.distinctBy { it.path }
            .filter { file -> booksToInsert.none { it.data.bookWithCover?.book?.filePath == file.path } }
            .map { file -> SelectableNullableBook(getBookFromFile.execute(file), true) }
        if (additional.any { it.data.bookWithCover == null }) {
            error("Cannot import companion book")
        }

        val settings = getAllSettings.execute()
        var importedLargePdf = false
        for (book in booksToInsert + additional) {
            val bookWithCover = book.data.bookWithCover!!
            val isPdf = bookWithCover.book.filePath
                .endsWith(".pdf", ignoreCase = true)
            val resolvedBookWithCover = if (
                isPdf && bookWithCover.book.pdfTextModeAvailable
            ) {
                // Only text-capable PDFs follow the user's default mode. Native-only
                // PDFs (too large for text extraction) keep the parser's ORIGINAL_PDF.
                bookWithCover.copy(
                    book = bookWithCover.book.copy(
                        pdfReadingMode = settings.pdfDefaultReadingMode
                    )
                )
            } else {
                bookWithCover
            }
            if (isPdf && !bookWithCover.book.pdfTextModeAvailable) {
                importedLargePdf = true
            }
            val updateId = book.audio?.updateId
            ids[bookWithCover.book.filePath] = if (updateId == null) {
                insertBook.execute(resolvedBookWithCover)
            } else {
                withContext(Dispatchers.Main.immediate) {
                    controller.get().detachForEdit(updateId)
                }
                audioFiles.applyLayout(updateId, null, null, resolvedBookWithCover)
                updateId
            }
            onInserted(bookWithCover, ids.getValue(bookWithCover.book.filePath))
        }
        for (plan in linked) {
            val audioId = ids[plan.root.path] ?: continue
            val textId = ids[plan.companionBook?.path] ?: continue
            prefs.link(audioId, textId)
        }
        return importedLargePdf
    }

    suspend fun preview(plan: AudiobookCandidate): SelectableNullableBook {
        val parsed = try {
            parser.parse(plan)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("Browse", "Cannot read audiobook", e)
            null
        }
        val result = parsed?.let { NullableBook.NotNull(it) }
            ?: NullableBook.Null(plan.title, UIText.StringResource(R.string.error_something_went_wrong))
        return SelectableNullableBook(result, true, plan)
    }
}

internal object BrowsePreview {
    suspend fun cover(file: CachedFile?) = withContext(Dispatchers.IO) { file?.let(AudioSidecars::cover) }
    suspend fun description(file: CachedFile?) = withContext(Dispatchers.IO) { file?.let(AudioSidecars::description) }
}
