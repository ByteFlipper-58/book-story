/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.main

import android.app.Application
import com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser
import com.byteflipper.everbook.ui.browse.BrowseImporter
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.ui.UIText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.domain.use_case.file_system.ImportBookFromUri
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ExternalImportModel @Inject constructor(
    private val application: Application,
    private val importer: BrowseImporter,
    private val parser: AudiobookFileParser,
    private val importBookFromUri: ImportBookFromUri
) : ViewModel() {

    private val _state = MutableStateFlow(ExternalImportState())
    val state = _state.asStateFlow()

    val openBookChannel = Channel<Pair<Int, Boolean>>(Channel.CONFLATED)
    val booksAddedChannel = Channel<Unit>(Channel.CONFLATED)
    val importFailedChannel = Channel<Unit>(Channel.CONFLATED)

    /** Emitted when an imported PDF was too large for text extraction and opens in page mode. */
    val largePdfNoticeChannel = Channel<Unit>(Channel.CONFLATED)

    private val lock = Mutex()
    private val sources = mutableMapOf<String, Uri>()
    private val temporary = mutableSetOf<File>()

    fun onEvent(event: ExternalImportEvent) {
        viewModelScope.launch(Dispatchers.IO) {
            lock.withLock {
                try {
                    when (event) {
                        is ExternalImportEvent.OnHandleUris -> prepare(event.uris.distinctBy(importBookFromUri::identity))
                        ExternalImportEvent.OnDismissAddDialog -> finish()
                        ExternalImportEvent.OnActionAddDialog -> commit(single = false)
                        is ExternalImportEvent.OnSelectAddDialog -> {
                            if (event.edit == null) selectAddDialog(event.book)
                            else {
                                val state = _state.value
                                _state.value = state.copy(loadingAddDialog = true)
                                _state.value = state.copy(booksAddDialog =
                                    importer.edit(state.booksAddDialog, event.book, event.edit))
                            }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("ExternalImport", "Import failed", e)
                    finish()
                    importFailedChannel.trySend(Unit)
                }
            }
        }
    }

    private suspend fun prepare(uris: List<Uri>) {
        if (uris.isEmpty()) return
        finish()
        val known = importBookFromUri.existing(uris)
        val pending = uris.filterNot(known::containsKey)
        if (pending.isEmpty()) {
            openBookChannel.trySend(known.getValue(uris.first()))
            return
        }
        val single = uris.size == 1
        if (!single) _state.value = ExternalImportState(showAddDialog = true, loadingAddDialog = true)
        val files = mutableListOf<CachedFile>()
        val books = mutableListOf<SelectableNullableBook>()
        for (uri in pending) {
            val file = importBookFromUri.copy(uri)
            if (file == null) {
                books += SelectableNullableBook(NullableBook.Null(uri.lastPathSegment.orEmpty(),
                    UIText.StringResource(R.string.error_something_went_wrong)), false)
                continue
            }
            sources[file.path] = uri
            if (file.uri != uri && file.uri.scheme == "file") {
                val copy = File(file.path).canonicalFile
                if (copy.parentFile == File(application.filesDir, "imports").canonicalFile) temporary += copy
            }
            files += file
        }
        for (item in parser.discovery.selection(files)) books += importer.prepare(item)
        _state.value = ExternalImportState(showAddDialog = !single, booksAddDialog = books)
        if (single) commit(single = true)
    }

    private suspend fun commit(single: Boolean) {
        val selected = _state.value.booksAddDialog.filter { it.selected && it.data is NullableBook.NotNull }
        if (selected.isEmpty()) {
            if (single) importFailedChannel.trySend(Unit)
            finish()
            return
        }
        _state.value = _state.value.copy(loadingAddDialog = true)
        var opened: Pair<Int, Boolean>? = null
        val large = importer.importBooks(selected) { parsed, id ->
            val paths = parsed.audiobookTracks.map { it.filePath }.ifEmpty { listOf(parsed.book.filePath) }
            paths.forEach { temporary.remove(File(it)) }
            importBookFromUri.remember(paths.mapNotNull(sources::get), id)
            opened = id to parsed.book.isAudiobook
        }
        finish()
        if (large) largePdfNoticeChannel.trySend(Unit)
        if (single) opened?.let { openBookChannel.trySend(it) } else booksAddedChannel.trySend(Unit)
    }

    private fun finish() {
        temporary.forEach { it.delete() }
        temporary.clear()
        sources.clear()
        _state.value = ExternalImportState()
    }

    private fun selectAddDialog(book: SelectableNullableBook) {
        val books = _state.value.booksAddDialog
        val index = books.indexOf(book)
        if (index == -1) return

        val editedBooks = books.toMutableList()
        editedBooks[index] = book.copy(selected = !book.selected)

        if (!editedBooks.filter { it.data is NullableBook.NotNull }.any { it.selected }) {
            return
        }

        _state.value = _state.value.copy(booksAddDialog = editedBooks)
    }
}
