/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.history

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.history.GroupedHistory
import com.byteflipper.everbook.domain.history.History
import com.byteflipper.everbook.domain.use_case.book.GetBooksById
import com.byteflipper.everbook.domain.use_case.history.DeleteHistory
import com.byteflipper.everbook.domain.use_case.history.DeleteWholeHistory
import com.byteflipper.everbook.domain.use_case.history.GetHistory
import com.byteflipper.everbook.domain.use_case.history.GetLatestAvailableHistoryBook
import com.byteflipper.everbook.domain.use_case.history.InsertHistory
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.ui.library.LibraryScreen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.collections.component1
import kotlin.collections.component2

@HiltViewModel
class HistoryModel @Inject constructor(
    private val getHistory: GetHistory,
    private val getBooksById: GetBooksById,
    private val getLatestAvailableHistoryBook: GetLatestAvailableHistoryBook,
    private val insertHistory: InsertHistory,
    private val deleteHistory: DeleteHistory,
    private val deleteWholeHistory: DeleteWholeHistory
) : ViewModel() {

    private val mutex = Mutex()

    private val _state = MutableStateFlow(HistoryState())
    val state = _state.asStateFlow()

    val openLatestBookChannel: Channel<Pair<Int, Boolean>> = Channel(Channel.CONFLATED)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            onEvent(
                HistoryEvent.OnRefreshList(
                    loading = true,
                    hideSearch = true
                )
            )
        }

        /* Observe channel - - - - - - - - - - - */
        viewModelScope.launch(Dispatchers.IO) {
            HistoryScreen.refreshListChannel.receiveAsFlow().collectLatest {
                delay(it)
                yield()

                onEvent(
                    HistoryEvent.OnRefreshList(
                        loading = false,
                        hideSearch = false
                    )
                )
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            HistoryScreen.insertHistoryChannel.receiveAsFlow().collectLatest {
                insertHistory.execute(
                    History(
                        bookId = it,
                        book = null,
                        time = Date().time
                    )
                )

                delay(500)
                yield()

                onEvent(
                    HistoryEvent.OnRefreshList(
                        loading = false,
                        hideSearch = false
                    )
                )
                LibraryScreen.refreshListChannel.trySend(0)
            }
        }
        /* - - - - - - - - - - - - - - - - - - - */
    }

    private val deleteMutex = Mutex()
    private var refreshJob: Job? = null
    private var searchQueryChange: Job? = null
    private var snackbarJob: Job? = null

    fun onEvent(event: HistoryEvent) {
        when (event) {
            is HistoryEvent.OnRefreshList -> {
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
                    getHistoryFromDatabase()

                    delay(500)
                    _state.update {
                        it.copy(
                            isRefreshing = false,
                            isLoading = false
                        )
                    }
                }
            }

            is HistoryEvent.OnSearchVisibility -> {
                viewModelScope.launch(Dispatchers.IO) {
                    if (!event.show) {
                        onEvent(
                            HistoryEvent.OnRefreshList(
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

            is HistoryEvent.OnRequestFocus -> {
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

            is HistoryEvent.OnSearchQueryChange -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            searchQuery = event.query
                        )
                    }
                    searchQueryChange?.cancel()
                    searchQueryChange = launch(Dispatchers.IO) {
                        delay(500)
                        yield()
                        onEvent(HistoryEvent.OnSearch)
                    }
                }
            }

            is HistoryEvent.OnSearch -> {
                viewModelScope.launch(Dispatchers.IO) {
                    onEvent(
                        HistoryEvent.OnRefreshList(
                            loading = false,
                            hideSearch = false
                        )
                    )
                }
            }

            is HistoryEvent.OnOpenLatestBookFromHistory -> {
                viewModelScope.launch(Dispatchers.IO) {
                    getLatestAvailableHistoryBook.execute()?.let { bookId ->
                        val book = getBooksById.execute(listOf(bookId)).firstOrNull()
                        openLatestBookChannel.trySend(bookId to (book?.isAudiobook == true))
                    }
                }
            }

            is HistoryEvent.OnDeleteHistoryEntry -> {
                val targetDayKey = historyDayKey(event.history.time)
                val targetBookId = event.history.bookId

                viewModelScope.launch {
                    val deletedEntries = withContext(Dispatchers.IO) {
                        deleteMutex.withLock {
                            val matching = getHistory.execute().filter { entry ->
                                entry.bookId == targetBookId &&
                                    historyDayKey(entry.time) == targetDayKey
                            }
                            val toDelete = matching.ifEmpty { listOf(event.history) }
                            toDelete.forEach { entry ->
                                deleteHistory.execute(entry)
                            }
                            getHistoryFromDatabase()
                            LibraryScreen.refreshListChannel.trySend(0)
                            toDelete
                        }
                    }

                    snackbarJob?.cancel()
                    event.snackbarState.currentSnackbarData?.dismiss()
                    snackbarJob = viewModelScope.launch {
                        val autoDismissJob = launch {
                            delay(6_000)
                            event.snackbarState.currentSnackbarData?.dismiss()
                        }
                        val snackbarResult = try {
                            event.snackbarState.showSnackbar(
                                message = event.context.getString(R.string.history_element_deleted),
                                actionLabel = event.context.getString(R.string.undo),
                                duration = SnackbarDuration.Indefinite
                            )
                        } finally {
                            autoDismissJob.cancel()
                        }

                        if (snackbarResult == SnackbarResult.ActionPerformed) {
                            withContext(Dispatchers.IO) {
                                deleteMutex.withLock {
                                    deletedEntries.forEach { entry ->
                                        insertHistory.execute(entry)
                                    }
                                    getHistoryFromDatabase()
                                    LibraryScreen.refreshListChannel.trySend(0)
                                }
                            }
                        }
                    }
                }
            }

            is HistoryEvent.OnShowDeleteWholeHistoryDialog -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            dialog = HistoryScreen.DELETE_WHOLE_HISTORY_DIALOG
                        )
                    }
                }
            }

            is HistoryEvent.OnActionDeleteWholeHistoryDialog -> {
                snackbarJob?.cancel()
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            dialog = null,
                            isLoading = true
                        )
                    }

                    deleteWholeHistory.execute()
                    LibraryScreen.refreshListChannel.trySend(0)
                    onEvent(
                        HistoryEvent.OnRefreshList(
                            loading = true,
                            hideSearch = true
                        )
                    )

                    withContext(Dispatchers.Main) {
                        event.context
                            .getString(R.string.history_deleted)
                            .showToast(context = event.context)
                    }
                }
            }

            is HistoryEvent.OnDismissDialog -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            dialog = null
                        )
                    }
                }
            }
        }
    }

    private fun historyDayKey(time: Long): String {
        fun isSameDay(historyTime: Calendar, nowTime: Calendar): Boolean {
            return historyTime.get(Calendar.YEAR) == nowTime.get(Calendar.YEAR) &&
                historyTime.get(Calendar.DAY_OF_YEAR) == nowTime.get(Calendar.DAY_OF_YEAR)
        }

        val historyTime = Calendar.getInstance().apply {
            timeInMillis = time
        }
        val nowTime = Calendar.getInstance()

        return when {
            isSameDay(historyTime, nowTime) -> "today"
            isSameDay(
                historyTime,
                nowTime.apply { add(Calendar.DAY_OF_YEAR, -1) }
            ) -> "yesterday"

            else -> SimpleDateFormat(
                "dd.MM.yy",
                Locale.getDefault()
            ).format(time)
        }
    }

    private suspend fun getHistoryFromDatabase(
        query: String = if (_state.value.showSearch) _state.value.searchQuery else ""
    ) {
        fun filterMaxElementsById(elements: List<History>): List<History> {
            return elements
                .groupBy { it.bookId }
                .values
                .mapNotNull { values -> values.maxByOrNull { it.time } }
                .sortedByDescending { it.time }
        }

        val history = getHistory.execute().sortedByDescending {
            it.time
        }.run {
            val books = getBooksById.execute(
                this.map { it.bookId }.distinct()
            ).toMutableList()

            mapNotNull {
                val book = books.find { book -> book.id == it.bookId } ?: return@mapNotNull null
                if (!book.title.lowercase().trim().contains(query.lowercase().trim())) {
                    return@mapNotNull null
                }

                it.copy(book = book)
            }
        }.ifEmpty {
            _state.update {
                it.copy(
                    history = emptyList(),
                    isLoading = false
                )
            }
            return
        }.groupBy { item ->
            historyDayKey(item.time)
        }.map { (day, history) -> GroupedHistory(day, filterMaxElementsById(history)) }

        _state.update {
            it.copy(
                history = history,
                isLoading = false,
            )
        }
    }

    private suspend inline fun <T> MutableStateFlow<T>.update(function: (T) -> T) {
        mutex.withLock {
            yield()
            this.value = function(this.value)
        }
    }
}
