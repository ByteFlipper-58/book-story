/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.display.BrowseSortOrder
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.domain.use_case.file_system.GetFiles
import com.byteflipper.everbook.presentation.core.constants.provideAudioExtensions
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.ui.library.LibraryScreen
import javax.inject.Inject

@HiltViewModel
class BrowseModel @Inject constructor(
    private val importer: BrowseImporter,
    private val getFiles: GetFiles
) : ViewModel() {

    private val _state = MutableStateFlow(BrowseState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            onEvent(
                BrowseEvent.OnRefreshList(
                    loading = true,
                    hideSearch = true
                )
            )
        }

        /* Observe channel - - - - - - - - - - - */
        viewModelScope.launch(Dispatchers.IO) {
            BrowseScreen.refreshListChannel.receiveAsFlow().collectLatest {
                onEvent(
                    BrowseEvent.OnRefreshList(
                        loading = false,
                        hideSearch = false
                    )
                )
            }
        }
        /* - - - - - - - - - - - - - - - - - - - */
    }

    private var refreshJob: Job? = null
    private var changeSearchQueryJob: Job? = null
    private var getAddDialogBooksJob: Job? = null

    fun onEvent(event: BrowseEvent) {
        when (event) {
            is BrowseEvent.OnRefreshList -> {
                refreshJob?.cancel()
                refreshJob = viewModelScope.launch(Dispatchers.IO) {
                    _state.update {
                        it.copy(
                            isRefreshing = true,
                            isLoading = event.loading,
                            showSearch = if (event.hideSearch) false else it.showSearch
                        )
                    }

                    yield()
                    getFilesFromDownloads()

                    delay(500)
                    _state.update {
                        it.copy(
                            isRefreshing = false,
                            isLoading = false
                        )
                    }
                }
            }

            is BrowseEvent.OnSearchVisibility -> {
                viewModelScope.launch(Dispatchers.IO) {
                    if (!event.show) {
                        onEvent(
                            BrowseEvent.OnRefreshList(
                                loading = false,
                                hideSearch = true
                            )
                        )
                    } else {
                        _state.update {
                            it.copy(
                                searchQuery = "",
                                hasFocused = false
                            )
                        }
                    }

                    _state.update {
                        it.copy(
                            showSearch = event.show
                        )
                    }
                }
            }

            is BrowseEvent.OnRequestFocus -> {
                viewModelScope.launch(Dispatchers.Main) {
                    if (!_state.value.hasFocused) {
                        event.focusRequester.requestFocus()
                        _state.update {
                            it.copy(
                                hasFocused = true
                            )
                        }
                    }
                }
            }

            is BrowseEvent.OnSearchQueryChange -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            searchQuery = event.query
                        )
                    }
                    changeSearchQueryJob?.cancel()
                    changeSearchQueryJob = launch(Dispatchers.IO) {
                        delay(500)
                        yield()
                        onEvent(BrowseEvent.OnSearch)
                    }
                }
            }

            is BrowseEvent.OnSearch -> {
                viewModelScope.launch(Dispatchers.IO) {
                    onEvent(
                        BrowseEvent.OnRefreshList(
                            loading = false,
                            hideSearch = false
                        )
                    )
                }
            }

            is BrowseEvent.OnClearSelectedFiles -> {
                viewModelScope.launch(Dispatchers.IO) {
                    _state.update {
                        it.copy(
                            files = it.files.map { file -> file.copy(selected = false) },
                            hasSelectedItems = false
                        )
                    }
                }
            }

            is BrowseEvent.OnSelectFiles -> {
                viewModelScope.launch(Dispatchers.IO) {
                    val editedList = _state.value.files.map { file ->
                        if (
                            event.files.any {
                                file.data.path == it.data.path
                            } && event.includedFileFormats.run {
                                if (isEmpty()) return@run true
                                if (file.data.isDirectory) {
                                    any { it in provideAudioExtensions() }
                                } else {
                                    any {
                                        file.data.path.endsWith(it, ignoreCase = true)
                                    }
                                }
                            }
                        ) {
                            file.copy(selected = true)
                        } else {
                            file
                        }
                    }

                    _state.update {
                        it.copy(
                            files = editedList,
                            selectedItemsCount = editedList.filter { file ->
                                file.selected
                            }.size.run {
                                if (this == 0) return@run it.selectedItemsCount
                                this
                            },
                            hasSelectedItems = editedList.any { file ->
                                file.selected
                            }
                        )
                    }
                }
            }

            is BrowseEvent.OnSelectFile -> {
                viewModelScope.launch(Dispatchers.IO) {
                    val editedList = _state.value.files.map { file ->
                        if (event.file.data.path == file.data.path) {
                            file.copy(
                                selected = !file.selected
                            )
                        } else {
                            file
                        }
                    }

                    _state.update {
                        it.copy(
                            files = editedList,
                            selectedItemsCount = editedList.filter { file ->
                                file.selected
                            }.size.run {
                                if (this == 0) return@run it.selectedItemsCount
                                this
                            },
                            hasSelectedItems = editedList.any { file ->
                                file.selected
                            }
                        )
                    }
                }
            }

            is BrowseEvent.OnShowFilterBottomSheet -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            bottomSheet = BrowseScreen.FILTER_BOTTOM_SHEET
                        )
                    }
                }
            }

            is BrowseEvent.OnDismissBottomSheet -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            bottomSheet = null
                        )
                    }
                }
            }

            is BrowseEvent.OnShowAddDialog -> {
                val files = _state.value.files.filter { it.selected }
                if (files.isEmpty() || _state.value.dialog != null) return
                prepareImport {
                    files.flatMap { file ->
                        yield()
                        importer.prepare(file)
                    }
                }
            }

            is BrowseEvent.OnDismissAddDialog -> {
                if (_state.value.bookImport.phase == ImportPhase.SAVING) return
                getAddDialogBooksJob?.cancel()
                _state.update { it.copy(dialog = null, bookImport = BookImportState()) }
            }

            is BrowseEvent.OnActionAddDialog -> {
                viewModelScope.launch {
                    val current = _state.value.bookImport
                    if (!current.canSave) return@launch
                    val booksToInsert = current.selected
                    _state.update { it.copy(bookImport = current.copy(phase = ImportPhase.SAVING)) }
                    val importedLargePdf =
                        try {
                            withContext(Dispatchers.IO) { importer.importBooks(booksToInsert) }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            android.util.Log.e("Browse", "Import failed", e)
                            _state.update { it.copy(bookImport = BookImportState(), dialog = null) }
                            event.context
                                .getString(R.string.error_something_went_wrong)
                                .showToast(context = event.context)
                            LibraryScreen.refreshListChannel.trySend(0)
                            onEvent(BrowseEvent.OnRefreshList(loading = false, hideSearch = false))
                            return@launch
                        }

                    LibraryScreen.refreshListChannel.trySend(0)
                    LibraryScreen.scrollToPageCompositionChannel.trySend(0)

                    event.navigateToLibrary()
                    withContext(Dispatchers.Main) {
                        event.context
                            .getString(R.string.books_added)
                            .showToast(context = event.context)

                        // A large PDF was imported as native-only — explain why text view is off.
                        if (importedLargePdf) {
                            event.context
                                .getString(R.string.pdf_too_large_native_only)
                                .showToast(context = event.context)
                        }
                    }

                    _state.update { it.copy(dialog = null, bookImport = BookImportState()) }
                    onEvent(BrowseEvent.OnRefreshList(loading = false, hideSearch = false))
                    onEvent(BrowseEvent.OnClearSelectedFiles)
                }
            }

            is BrowseEvent.OnSelectAddDialog -> {
                val current = _state.value.bookImport
                if (current.phase != ImportPhase.READY || event.book !in current.books) return
                if (event.edit == null) {
                    _state.update { it.copy(bookImport = it.bookImport.toggle(event.book)) }
                } else {
                    prepareImport { importer.edit(current, event.book, event.edit) }
                }
            }
        }
    }

    private fun prepareImport(load: suspend () -> List<SelectableNullableBook>) {
        val previous = _state.value.bookImport
        _state.update {
            it.copy(
                dialog = BrowseScreen.ADD_DIALOG,
                bookImport = previous.copy(phase = ImportPhase.PREPARING),
            )
        }
        getAddDialogBooksJob =
            viewModelScope.launch {
                val books =
                    try {
                        withContext(Dispatchers.IO) { load() }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.e("Browse", "Cannot prepare books", e)
                        previous.books
                    }
                _state.update {
                    it.copy(
                        dialog = BrowseScreen.ADD_DIALOG.takeIf { books.isNotEmpty() },
                        bookImport = BookImportState(books),
                    )
                }
            }
    }

    private suspend fun getFilesFromDownloads(
        query: String = if (_state.value.showSearch) _state.value.searchQuery else ""
    ) {
        getFiles.execute(query).apply {
            yield()
            _state.update {
                it.copy(
                    files = this,
                    hasSelectedItems = false,
                    isLoading = false
                )
            }
        }
    }

    fun filterList(
        files: List<SelectableFile>,
        sortOrderDescending: Boolean,
        includedFilterItems: List<String>,
        sortOrder: BrowseSortOrder
    ): List<SelectableFile> {
        fun <T> compareByWithOrder(
            selector: (T) -> Comparable<*>?
        ): Comparator<T> {
            return if (sortOrderDescending) {
                compareByDescending(selector)
            } else {
                compareBy(selector)
            }
        }

        fun List<SelectableFile>.filterFiles(): List<SelectableFile> {
            if (includedFilterItems.isEmpty()) {
                return this
            }

            return filter { file ->
                if (file.data.isDirectory) {
                    includedFilterItems.any { it in provideAudioExtensions() }
                } else {
                    includedFilterItems.any {
                        file.data.path.endsWith(
                            it, ignoreCase = true
                        )
                    }
                }
            }
        }

        return files
            .filterFiles()
            .sortedWith(
                compareByWithOrder {
                    when (sortOrder) {
                        BrowseSortOrder.NAME -> {
                            (it.audio?.title ?: it.data.name).trim()
                        }

                        BrowseSortOrder.FILE_FORMAT -> {
                            if (it.data.isDirectory) "audiobook"
                            else it.data.path.substringAfterLast(".").lowercase().trimEnd()
                        }

                        BrowseSortOrder.FILE_SIZE -> {
                            it.data.size
                        }

                        else -> {
                            it.data.lastModified
                        }
                    }
                }
            )
    }
}
