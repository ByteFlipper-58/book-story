/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.book_info

import android.graphics.BitmapFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import androidx.media3.common.util.UnstableApi
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.audiobook.AudiobookController
import com.byteflipper.everbook.domain.use_case.book.CanResetCover
import com.byteflipper.everbook.domain.use_case.book.DeleteBooks
import com.byteflipper.everbook.domain.use_case.book.GetBookById
import com.byteflipper.everbook.domain.use_case.book.ResetCoverImage
import com.byteflipper.everbook.domain.use_case.book.UpdateBook
import com.byteflipper.everbook.domain.use_case.book.UpdateCoverImageOfBook
import com.byteflipper.everbook.domain.use_case.metadata.ApplyBookMetadata
import com.byteflipper.everbook.domain.use_case.metadata.SearchBookMetadata
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.history.HistoryScreen
import com.byteflipper.everbook.ui.library.LibraryScreen
import com.byteflipper.everbook.domain.use_case.category.ObserveCategories
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

@UnstableApi
@HiltViewModel
class BookInfoModel @Inject constructor(
    private val getBookById: GetBookById,
    private val updateBook: UpdateBook,
    private val canResetCover: CanResetCover,
    private val updateCoverImageOfBook: UpdateCoverImageOfBook,
    private val resetCoverImage: ResetCoverImage,
    private val deleteBooks: DeleteBooks,
    private val audiobookController: AudiobookController,
    searchBookMetadata: SearchBookMetadata,
    private val applyBookMetadata: ApplyBookMetadata,
    observeCategories: ObserveCategories,
    private val setBookCategories: com.byteflipper.everbook.domain.use_case.book.SetBookCategories
) : ViewModel() {

    private val _state = MutableStateFlow(BookInfoState())
    val state = _state.asStateFlow()

    private var eventJob = SupervisorJob(viewModelScope.coroutineContext[Job])
    private var resetJob: Job? = null
    private val metadataSearch = MetadataSearchController(_state, searchBookMetadata)

    val categories = observeCategories()

    fun onEvent(event: BookInfoEvent) {
        viewModelScope.launch(eventJob + Dispatchers.Main) {
            when (event) {
                is BookInfoEvent.OnShowDetailsBottomSheet -> {
                    _state.update {
                        it.copy(
                            bottomSheet = BookInfoScreen.DETAILS_BOTTOM_SHEET
                        )
                    }
                }

                is BookInfoEvent.OnShowChangeCoverBottomSheet -> {
                    _state.update {
                        it.copy(
                            bottomSheet = BookInfoScreen.CHANGE_COVER_BOTTOM_SHEET
                        )
                    }
                }

                is BookInfoEvent.OnChangeCover -> {
                    launch {
                        val image = event.context.contentResolver?.openInputStream(event.uri)?.use {
                            BitmapFactory.decodeStream(it)
                        } ?: return@launch

                        updateCoverImageOfBook.execute(
                            _state.value.book,
                            image
                        )

                        val newCoverImage = getBookById.execute(
                            _state.value.book.id
                        )?.coverImage ?: return@launch

                        val canReset = canResetCover.execute(_state.value.book.id)
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    coverImage = newCoverImage
                                ),
                                bottomSheet = null,
                                canResetCover = canReset
                            )
                        }

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.cover_image_changed)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnResetCover -> {
                    launch {
                        val result = resetCoverImage.execute(_state.value.book.id)

                        if (!result) {
                            withContext(Dispatchers.Main) {
                                event.context.getString(R.string.error_could_not_reset_cover)
                                    .showToast(context = event.context)
                            }
                            return@launch
                        }

                        val book = getBookById.execute(_state.value.book.id)

                        if (book == null) {
                            withContext(Dispatchers.Main) {
                                event.context.getString(R.string.error_something_went_wrong)
                                    .showToast(context = event.context)
                            }
                            return@launch
                        }

                        _state.update {
                            it.copy(
                                book = book,
                                bottomSheet = null,
                                canResetCover = false
                            )
                        }

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.cover_reset)
                                .showToast(context = event.context)
                        }

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)
                    }
                }

                is BookInfoEvent.OnDeleteCover -> {
                    launch {
                        if (_state.value.book.coverImage == null) {
                            return@launch
                        }

                        updateCoverImageOfBook.execute(
                            bookWithOldCover = _state.value.book,
                            newCoverImage = null
                        )
                        val canReset = canResetCover.execute(_state.value.book.id)
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    coverImage = null
                                ),
                                bottomSheet = null,
                                canResetCover = canReset
                            )
                        }

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.cover_image_deleted)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnCheckCoverReset -> {
                    launch(Dispatchers.IO) {
                        if (_state.value.book.id == -1) return@launch
                        canResetCover.execute(_state.value.book.id).apply {
                            _state.update {
                                it.copy(
                                    canResetCover = this
                                )
                            }
                        }
                    }
                }

                is BookInfoEvent.OnDismissBottomSheet -> {
                    metadataSearch.cancel()
                    _state.update {
                        it.copy(
                            bottomSheet = null,
                            metadataSearch = it.metadataSearch.copy(
                                isSearching = false,
                                applyingCandidateId = null
                            )
                        )
                    }
                }

                is BookInfoEvent.OnShowTitleDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.TITLE_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionTitleDialog -> {
                    launch {
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    title = event.title
                                )
                            )
                        }
                        updateBook.execute(_state.value.book)

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.title_changed)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnShowAuthorDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.AUTHOR_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionAuthorDialog -> {
                    launch {
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    author = event.author
                                )
                            )
                        }
                        updateBook.execute(_state.value.book)

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.author_changed)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnShowDescriptionDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.DESCRIPTION_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionDescriptionDialog -> {
                    launch {
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    description = event.description
                                )
                            )
                        }
                        updateBook.execute(_state.value.book)

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.description_changed)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnShowPathDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.PATH_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionPathDialog -> {
                    launch {
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    filePath = event.path
                                )
                            )
                        }
                        updateBook.execute(_state.value.book)

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.path_changed)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnShowDeleteDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.DELETE_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionDeleteDialog -> {
                    launch {
                        _state.update {
                            it.copy(
                                dialog = null,
                                bottomSheet = null
                            )
                        }

                        if (_state.value.book.isAudiobook) {
                            audiobookController.onBookDeleted(_state.value.book.id)
                        }
                        deleteBooks.execute(listOf(_state.value.book))

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)
                        BrowseScreen.refreshListChannel.trySend(Unit)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.book_deleted)
                                .showToast(context = event.context)
                        }

                        event.navigateBack()
                    }
                }

                is BookInfoEvent.OnShowCategoriesDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.CATEGORIES_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionSetCategoriesDialog -> {
                    launch {
                        _state.update {
                            it.copy(dialog = null)
                        }

                        setBookCategories(_state.value.book.id, event.categoryIds)

                        // refresh library lists
                        com.byteflipper.everbook.ui.library.LibraryScreen.refreshListChannel.trySend(0)
                        com.byteflipper.everbook.ui.history.HistoryScreen.refreshListChannel.trySend(0)
                    }
                }

                is BookInfoEvent.OnDismissDialog -> {
                    _state.update {
                        it.copy(
                            dialog = null
                        )
                    }
                }

                is BookInfoEvent.OnShowSeriesDialog -> {
                    _state.update {
                        it.copy(
                            dialog = BookInfoScreen.SERIES_DIALOG
                        )
                    }
                }

                is BookInfoEvent.OnActionSeriesDialog -> {
                    launch {
                        val cleanSeries = event.series?.trim()?.takeIf { it.isNotBlank() }
                        val cleanNumber = if (cleanSeries != null) {
                            event.seriesNumber?.trim()?.takeIf { it.isNotBlank() }
                        } else {
                            null
                        }
                        _state.update {
                            it.copy(
                                book = it.book.copy(
                                    series = cleanSeries,
                                    seriesNumber = cleanNumber
                                )
                            )
                        }
                        updateBook.execute(_state.value.book)

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        withContext(Dispatchers.Main) {
                            event.context.getString(R.string.series_changed)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.MetadataSearch -> metadataSearch.onEvent(event, this)

                is BookInfoEvent.OnApplyMetadataCandidate -> {
                    launch {
                        val currentSearch = _state.value.metadataSearch
                        if (currentSearch.applyingCandidateId != null) return@launch
                        if (!currentSearch.applyOptions.hasAnySelected) {
                            withContext(Dispatchers.Main) {
                                event.context.getString(R.string.metadata_select_at_least_one_field)
                                    .showToast(context = event.context)
                            }
                            return@launch
                        }

                        _state.update {
                            it.copy(
                                metadataSearch = it.metadataSearch.copy(
                                    applyingCandidateId = event.candidate.id
                                )
                            )
                        }

                        val result = try {
                            withContext(Dispatchers.IO) {
                                applyBookMetadata.execute(
                                    currentBook = _state.value.book,
                                    candidate = event.candidate,
                                    options = currentSearch.applyOptions
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }

                        if (result == null) {
                            _state.update {
                                it.copy(
                                    metadataSearch = it.metadataSearch.copy(
                                        applyingCandidateId = null
                                    )
                                )
                            }
                            withContext(Dispatchers.Main) {
                                event.context.getString(R.string.error_something_went_wrong)
                                    .showToast(context = event.context)
                            }
                            return@launch
                        }

                        val canReset = withContext(Dispatchers.IO) {
                            canResetCover.execute(result.updatedBook.id)
                        }

                        _state.update {
                            it.copy(
                                book = result.updatedBook,
                                canResetCover = canReset,
                                bottomSheet = null,
                                metadataSearch = it.metadataSearch.copy(
                                    applyingCandidateId = null
                                )
                            )
                        }

                        LibraryScreen.refreshListChannel.trySend(0)
                        HistoryScreen.refreshListChannel.trySend(0)

                        val messageRes = when {
                            result.appliedFields.isEmpty() -> R.string.metadata_nothing_to_apply
                            result.coverDownloadFailed -> R.string.metadata_applied_without_cover
                            else -> R.string.metadata_applied
                        }
                        withContext(Dispatchers.Main) {
                            event.context.getString(messageRes)
                                .showToast(context = event.context)
                        }
                    }
                }

                is BookInfoEvent.OnShowMoveDialog -> { /* deprecated, ignore */ }
                is BookInfoEvent.OnActionMoveDialog -> { /* deprecated */ }
            }
        }
    }

    fun init(
        bookId: Int,
        changePath: Boolean,
        navigateBack: () -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val book = getBookById.execute(bookId)

            if (book == null) {
                navigateBack()
                return@launch
            }

            eventJob.cancel()
            metadataSearch.cancel()
            resetJob?.cancel()
            eventJob.join()
            resetJob?.join()
            eventJob = SupervisorJob(viewModelScope.coroutineContext[Job])

            _state.update {
                BookInfoState(
                    book = book
                )
            }

            if (changePath) {
                onEvent(BookInfoEvent.OnShowPathDialog)
            }
            onEvent(BookInfoEvent.OnCheckCoverReset)
        }
    }

    fun resetScreen() {
        resetJob = viewModelScope.launch(Dispatchers.Main) {
            metadataSearch.cancel()
            eventJob.cancel()
            eventJob = SupervisorJob(viewModelScope.coroutineContext[Job])

            yield()
            _state.update { BookInfoState() }
        }
    }
}
