/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.library

import android.net.Uri
import android.os.Parcelable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.byteflipper.everbook.presentation.audiobook.playerSwipe
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.SelectableBook
import com.byteflipper.everbook.domain.library.category.CategoryWithBooks
import com.byteflipper.everbook.domain.library.display.LibraryLayout
import com.byteflipper.everbook.domain.library.display.LibraryMediaFilter
import com.byteflipper.everbook.domain.library.display.LibrarySortOrder
import com.byteflipper.everbook.domain.library.display.LibraryTitlePosition
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.domain.ui.UIText
import com.byteflipper.everbook.presentation.library.LibraryContent
import com.byteflipper.everbook.presentation.reader.ReaderTtsMiniPlayer
import com.byteflipper.everbook.domain.audiobook.AudiobookPlaybackStatus
import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavEnabled
import com.byteflipper.everbook.presentation.navigator.LocalNavigator
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerScreen
import com.byteflipper.everbook.ui.audiobook.LocalOpenAudiobookSheet
import com.byteflipper.everbook.ui.book_info.BookInfoScreen
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.history.HistoryScreen
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.main.MainModel
import com.byteflipper.everbook.ui.reader.ReaderScreen

@Parcelize
object LibraryScreen : Screen, Parcelable {

    @IgnoredOnParcel
    const val MOVE_DIALOG = "move_dialog"

    @IgnoredOnParcel
    const val DELETE_DIALOG = "delete_dialog"

    @IgnoredOnParcel
    const val FILTER_BOTTOM_SHEET = "filter_bottom_sheet"

    @IgnoredOnParcel
    val refreshListChannel: Channel<Long> = Channel(Channel.CONFLATED)

    @IgnoredOnParcel
    val scrollToPageCompositionChannel: Channel<Int> = Channel(Channel.CONFLATED)

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @OptIn(ExperimentalMaterialApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current

        val screenModel = hiltViewModel<LibraryModel>()
        val mainModel = hiltViewModel<MainModel>()

        val state = screenModel.state.collectAsStateWithLifecycle()
        val mainState = mainModel.state.collectAsStateWithLifecycle()
        val openAudiobookSheet = LocalOpenAudiobookSheet.current
        val selectedPair = remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
        selectedPair.value?.let { id ->
            val audio = state.value.books.find { it.data.id == id }?.data
            val text = state.value.books.find { it.data.id == state.value.pairs[id] }?.data
            if (audio != null && text != null) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { selectedPair.value = null },
                    title = { androidx.compose.material3.Text(audio.title) },
                    text = {
                        androidx.compose.foundation.layout.Column {
                            androidx.compose.material3.TextButton(onClick = {
                                selectedPair.value = null
                                HistoryScreen.insertHistoryChannel.trySend(text.id)
                                navigator.push(ReaderScreen(text.id))
                            }) {
                                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(
                                    R.string.audio_read_progress, (text.progress * 100).toInt()))
                            }
                            androidx.compose.material3.TextButton(onClick = {
                                selectedPair.value = null
                                HistoryScreen.insertHistoryChannel.trySend(audio.id)
                                val req = AudiobookPlayerScreen(audio.id, true)
                                openAudiobookSheet?.invoke(req) ?: navigator.push(req)
                            }) {
                                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(
                                    R.string.audio_listen_progress, (audio.progress * 100).toInt()))
                            }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            selectedPair.value = null
                            navigator.push(BookInfoScreen(bookId = id))
                        }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.audio_details)) }
                    }
                )
            }
        }

        val categoriesModel = hiltViewModel<CategoriesModel>()
        val lifecycleOwner = LocalLifecycleOwner.current
        val categoriesState = categoriesModel.categories.collectAsStateWithLifecycle(
            initialValue = emptyList(),
            lifecycle = lifecycleOwner.lifecycle
        )
        val settings = mainState.value
        val allCategories = remember(categoriesState.value) {
            categoriesState.value
                .sortedBy { it.position }
        }
        val visibleNonDefaultCategories = remember(allCategories) {
            allCategories
                .filter { it.id != 0 && it.isVisible }
                .sortedBy { it.position }
        }
        val visibleCategoryIds = remember(visibleNonDefaultCategories) {
            visibleNonDefaultCategories.map { it.id }.toSet()
        }
        val fallbackAllCategory = remember {
            com.byteflipper.everbook.domain.library.custom_category.Category(
                id = 0,
                name = "All",
                kind = "SYSTEM_MAIN",
                isVisible = true,
                position = -1,
                isDefault = true,
                title = UIText.StringResource(R.string.all_tab)
            )
        }
        val allCategory = remember(allCategories, fallbackAllCategory) {
            allCategories.firstOrNull { it.id == 0 } ?: fallbackAllCategory
        }
        val showDefaultCategory = remember(
            settings.libraryShowDefaultTab,
            visibleNonDefaultCategories,
            allCategory,
            state.value.books,
            visibleCategoryIds
        ) {
            val allCategoryVisible = allCategory.isVisible || settings.libraryShowDefaultTab
            // Keep the "All" tab only when hiding it would actually orphan books — i.e. there are no
            // other tabs at all, or some book isn't in any visible category. Merely having a hidden
            // category no longer forces "All" to stay (that made the hide setting feel broken).
            val hasBooksOutsideVisibleCategories = state.value.books.any { book ->
                book.data.categoryIds.none { it in visibleCategoryIds }
            }
            allCategoryVisible && (
                settings.libraryShowDefaultTab ||
                    visibleNonDefaultCategories.isEmpty() ||
                    hasBooksOutsideVisibleCategories
            )
        }
        val tabCategories = remember(showDefaultCategory, allCategory, visibleNonDefaultCategories) {
            if (showDefaultCategory) {
                listOf(allCategory) + visibleNonDefaultCategories
            } else {
                visibleNonDefaultCategories
            }
        }
        val filterActive = remember(settings, state.value.mediaFilter) {
            state.value.mediaFilter != LibraryMediaFilter.ALL ||
                settings.libraryLayout != LibraryLayout.GRID ||
                settings.libraryAutoGridSize != true ||
                settings.libraryGridSize != 0 ||
                settings.libraryTitlePosition != LibraryTitlePosition.BELOW ||
                !settings.libraryShowReadButton ||
                !settings.libraryShowProgress ||
                !settings.libraryShowBookCount ||
                !settings.libraryShowCategoryTabs ||
                !settings.libraryShowDefaultTab ||
                settings.librarySortOrder != LibrarySortOrder.LAST_READ ||
                !settings.librarySortOrderDescending ||
                settings.libraryPerCategorySort
        }
        val activeMediaFilter = state.value.mediaFilter
        val filteredBooks = remember(state.value.books, activeMediaFilter) {
            when (activeMediaFilter) {
                LibraryMediaFilter.ALL -> state.value.books
                LibraryMediaFilter.EBOOKS -> state.value.books.filterNot { it.data.isAudiobook }
                LibraryMediaFilter.AUDIOBOOKS -> state.value.books.filter { it.data.isAudiobook }
            }
        }
        val categories = remember(
            filteredBooks,
            tabCategories,
            settings.librarySortOrder,
            settings.librarySortOrderDescending,
            settings.libraryPerCategorySort, state.value.pairs, activeMediaFilter, state.value.hasSelectedItems
        ) {
            val mapped = tabCategories.map { cat ->
                val booksForCategory = if (cat.id == 0) {
                    filteredBooks
                } else {
                    filteredBooks.filter { it.data.categoryIds.contains(cat.id) }
                }

                val sortOrder = if (settings.libraryPerCategorySort) {
                    cat.sortOrder
                } else {
                    settings.librarySortOrder
                }
                val sortDescending = if (settings.libraryPerCategorySort) {
                    cat.sortOrderDescending
                } else {
                    settings.librarySortOrderDescending
                }

                val visible = if (activeMediaFilter == LibraryMediaFilter.ALL && !state.value.hasSelectedItems) {
                    val byId = booksForCategory.associateBy { it.data.id }
                    val pairs = state.value.pairs.filter { (audio, text) ->
                        byId[audio]?.data?.isAudiobook == true && byId[text]?.data?.isAudiobook == false
                    }
                    booksForCategory.filterNot { it.data.id in pairs.values }.map { item ->
                        val text = byId[pairs[item.data.id]]?.data
                        if (text == null) item else item.copy(data = item.data.copy(
                            title = item.data.title + " · 📖",
                            lastOpened = listOfNotNull(text.lastOpened, item.data.lastOpened).maxOrNull()
                        ))
                    }
                } else booksForCategory
                CategoryWithBooks(
                    id = cat.id,
                    title = cat.title,
                    books = sortBooks(visible, sortOrder, sortDescending)
                )
            }

            if (mapped.isEmpty()) {
                val allTitle = UIText.StringResource(R.string.all_tab)
                return@remember listOf(
                    CategoryWithBooks(
                        id = 0,
                        title = allTitle,
                        books = sortBooks(
                            filteredBooks,
                            settings.librarySortOrder,
                            settings.librarySortOrderDescending
                        )
                    )
                )
            }

            mapped
        }

        val focusRequester = remember { FocusRequester() }
        val refreshState = rememberPullRefreshState(
            refreshing = state.value.isRefreshing,
            onRefresh = {
                screenModel.onEvent(
                    LibraryEvent.OnRefreshList(
                        loading = false,
                        hideSearch = true
                    )
                )
            }
        )

        val pageCount = categories.size.coerceAtLeast(1)
        // Stabilize by *content*: a library refresh rebuilds `categories` with a fresh list instance
        // even when the set of tabs is unchanged. Keying the tab-sync effects on a new instance every
        // refresh made them re-run mid-interaction and fight the pager (tap → bounce back → tap again).
        // `remember(rawCategoryIds)` keeps the same instance while the ids are structurally equal.
        val rawCategoryIds = categories.map { it.id }
        val categoryIds = remember(rawCategoryIds) { rawCategoryIds }
        val resolvedTabId = remember(categoryIds, settings.libraryLastTabId) {
            if (settings.libraryLastTabId in categoryIds) {
                settings.libraryLastTabId
            } else {
                categoryIds.firstOrNull() ?: 0
            }
        }
        val savedPage = categoryIds.indexOf(resolvedTabId)
            .let { if (it >= 0) it else 0 }
        val pagerState = rememberPagerState(
            initialPage = savedPage.coerceIn(0, pageCount - 1)
        ) { pageCount }

        var suppressTabSync by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            scrollToPageCompositionChannel.receiveAsFlow().collectLatest {
                pagerState.animateScrollToPage(it)
            }
        }

        LaunchedEffect(resolvedTabId, categoryIds, pageCount) {
            if (categoryIds.isEmpty()) return@LaunchedEffect
            // Don't fight a user-driven tap/swipe — the pager animation will settle and the
            // pager→setting effect will record the chosen tab. Programmatic sync is only for
            // external changes (restored last tab, tab list changes).
            if (pagerState.isScrollInProgress) return@LaunchedEffect
            val targetPage = categoryIds.indexOf(resolvedTabId)
                .let { if (it >= 0) it else 0 }
                .coerceIn(0, pageCount - 1)
            if (pagerState.currentPage == targetPage) return@LaunchedEffect
            suppressTabSync = true
            pagerState.scrollToPage(targetPage)
            suppressTabSync = false
        }

        LaunchedEffect(pagerState, categoryIds, settings.libraryLastTabId) {
            if (categoryIds.isEmpty()) return@LaunchedEffect
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { page ->
                    if (suppressTabSync) return@collect
                    val categoryId = categoryIds.getOrNull(page) ?: return@collect
                    if (categoryId != settings.libraryLastTabId) {
                        mainModel.onEvent(
                            MainEvent.OnChangeLibraryLastTabId(categoryId)
                        )
                    }
                }
        }

        LibraryContent(
            playbackBar = {},
            books = state.value.books,
            selectedItemsCount = state.value.selectedItemsCount,
            hasSelectedItems = state.value.hasSelectedItems,
            titlePosition = settings.libraryTitlePosition,
            readButton = settings.libraryShowReadButton,
            showProgress = settings.libraryShowProgress,
            showBookCount = settings.libraryShowBookCount,
            showCategoryTabs = settings.libraryShowCategoryTabs,
            showSearch = state.value.showSearch,
            searchQuery = state.value.searchQuery,
            bookCount = filteredBooks.count(),
            mediaFilter = activeMediaFilter,
            changeMediaFilter = screenModel::onEvent,
            focusRequester = focusRequester,
            pagerState = pagerState,
            isLoading = state.value.isLoading,
            isRefreshing = state.value.isRefreshing,
            doublePressExit = mainState.value.doublePressExit,
            categories = categories,
            layout = settings.libraryLayout,
            gridSize = settings.libraryGridSize,
            autoGridSize = settings.libraryAutoGridSize,
            refreshState = refreshState,
            dialog = state.value.dialog,
            bottomSheet = state.value.bottomSheet,
            filterActive = filterActive,
            selectBook = screenModel::onEvent,
            searchVisibility = screenModel::onEvent,
            requestFocus = screenModel::onEvent,
            searchQueryChange = screenModel::onEvent,
            search = screenModel::onEvent,
            clearSelectedBooks = screenModel::onEvent,
            showCategoriesDialog = screenModel::onEvent,
            actionSetCategoriesDialog = screenModel::onEvent,
            actionDeleteDialog = screenModel::onEvent,
            showDeleteDialog = screenModel::onEvent,
            dismissDialog = screenModel::onEvent,
            showFilterBottomSheet = screenModel::onEvent,
            dismissBottomSheet = screenModel::onEvent,
            navigateToBrowse = {
                navigator.push(BrowseScreen)
            },
            navigateToReader = {
                HistoryScreen.insertHistoryChannel.trySend(it)
                val target = state.value.books.firstOrNull { item -> item.data.id == it }?.data
                if (target?.isAudiobook == true) {
                    val req = AudiobookPlayerScreen(bookId = it, autoPlay = true)
                    openAudiobookSheet?.invoke(req) ?: navigator.push(req)
                } else {
                    navigator.push(ReaderScreen(it))
                }
            },
            navigateToBookInfo = { id ->
                if (activeMediaFilter == LibraryMediaFilter.ALL &&
                    state.value.books.any { it.data.id == state.value.pairs[id] }
                ) selectedPair.value = id else navigator.push(BookInfoScreen(bookId = id))
            }
        )
    }
}

private data class MiniPlaybackBarSnapshot(
    val bookId: Int,
    val bookTitle: String,
    val author: String,
    val coverUri: Uri?,
    val isAudiobook: Boolean,
    val playing: Boolean,
    val loading: Boolean,
    val currentPositionMs: Long,
    val totalDurationMs: Long
)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun LibraryPlaybackBar(
    model: LibraryModel,
    openReader: (Int) -> Unit,
    openAudiobook: (Int) -> Unit,
    includeAudiobook: Boolean = true
) {
    val libraryState = model.state.collectAsStateWithLifecycle().value
    val audioSession = model.audiobookPlayback.collectAsStateWithLifecycle().value
    val ttsSession = model.playback.collectAsStateWithLifecycle().value
    val context = LocalContext.current

    val activeBar: MiniPlaybackBarSnapshot? = when {
        includeAudiobook && audioSession.isSessionActive && (audioSession.isPlaying ||
            ttsSession.status == TtsPlaybackStatus.Idle || ttsSession.status == TtsPlaybackStatus.Paused ||
            ttsSession.status == TtsPlaybackStatus.Error) -> {
            val statusLabel = when (audioSession.status) {
                AudiobookPlaybackStatus.Playing -> audioSession.currentChapterTitle.ifBlank {
                    stringResource(R.string.tts_fullscreen_now_playing)
                }
                AudiobookPlaybackStatus.Paused -> stringResource(R.string.tts_library_paused)
                AudiobookPlaybackStatus.Loading -> stringResource(R.string.tts_library_loading)
                AudiobookPlaybackStatus.Idle, AudiobookPlaybackStatus.Error -> null
            }
            if (statusLabel == null) {
                null
            } else {
                val book = libraryState.books.firstOrNull { it.data.id == audioSession.bookId }?.data
                val resolvedAuthor = audioSession.bookAuthor
                    .ifBlank { book?.author?.asString().orEmpty() }
                    .ifBlank { statusLabel }
                MiniPlaybackBarSnapshot(
                    bookId = audioSession.bookId,
                    bookTitle = audioSession.bookTitle,
                    author = resolvedAuthor,
                    coverUri = book?.coverImage,
                    isAudiobook = true,
                    playing = audioSession.isPlaying,
                    loading = audioSession.isLoading,
                    currentPositionMs = audioSession.bookPositionMs,
                    totalDurationMs = audioSession.totalDurationMs
                )
            }
        }

        ttsSession.status == TtsPlaybackStatus.Playing ||
            ttsSession.status == TtsPlaybackStatus.Paused ||
            ttsSession.status == TtsPlaybackStatus.Preparing ||
            ttsSession.status == TtsPlaybackStatus.Buffering -> {
            val statusRes = when (ttsSession.status) {
                TtsPlaybackStatus.Playing -> R.string.tts_fullscreen_now_playing
                TtsPlaybackStatus.Paused -> R.string.tts_library_paused
                TtsPlaybackStatus.Preparing, TtsPlaybackStatus.Buffering -> R.string.tts_library_loading
                TtsPlaybackStatus.Idle, TtsPlaybackStatus.Error -> R.string.tts_fullscreen_now_playing
            }
            val book = libraryState.books.firstOrNull { it.data.id == ttsSession.bookId }?.data
            val resolvedAuthor = ttsSession.bookAuthor
                .ifBlank { book?.author?.asString().orEmpty() }
                .ifBlank { stringResource(statusRes) }
            MiniPlaybackBarSnapshot(
                bookId = ttsSession.bookId,
                bookTitle = ttsSession.bookTitle,
                author = resolvedAuthor,
                coverUri = book?.coverImage,
                isAudiobook = false,
                playing = ttsSession.status != TtsPlaybackStatus.Paused,
                loading = ttsSession.status == TtsPlaybackStatus.Preparing ||
                    ttsSession.status == TtsPlaybackStatus.Buffering,
                currentPositionMs = ttsSession.currentPositionMs,
                totalDurationMs = ttsSession.totalDurationMs
            )
        }

        else -> null
    }

    var renderedBar by remember { mutableStateOf<MiniPlaybackBarSnapshot?>(null) }
    if (activeBar != null) {
        renderedBar = activeBar
    }

    AnimatedVisibility(
        visible = activeBar != null,
        enter = expandVertically(
            expandFrom = Alignment.Bottom,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
        ) + fadeIn(tween(180)),
        exit = shrinkVertically(
            shrinkTowards = Alignment.Bottom,
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(160))
    ) {
        val bar = activeBar ?: renderedBar ?: return@AnimatedVisibility
        val floatingNavEnabled = LocalFloatingNavEnabled.current
        ReaderTtsMiniPlayer(
            modifier = if (bar.isAudiobook) {
                Modifier.playerSwipe(expand = true) { openAudiobook(bar.bookId) }
            } else Modifier,
            bookTitle = bar.bookTitle,
            author = bar.author,
            coverUri = bar.coverUri,
            isAudiobook = bar.isAudiobook,
            playing = bar.playing,
            loading = bar.loading,
            currentPositionMs = bar.currentPositionMs,
            totalDurationMs = bar.totalDurationMs,
            floating = floatingNavEnabled,
            onExpand = {
                if (bar.isAudiobook) openAudiobook(bar.bookId) else openReader(bar.bookId)
            },
            onPlay = {
                if (bar.isAudiobook) model.resumeAudiobookPlayback() else model.resumePlayback(context)
            },
            onPause = {
                if (bar.isAudiobook) model.pauseAudiobookPlayback() else model.pausePlayback()
            },
            onStop = {
                if (bar.isAudiobook) model.stopAudiobookPlayback() else model.stopPlayback(context)
            }
        )
    }
}

private fun sortBooks(
    books: List<SelectableBook>,
    sortOrder: LibrarySortOrder,
    descending: Boolean
): List<SelectableBook> {
    if (books.isEmpty()) return books

    fun key(book: SelectableBook): Comparable<*> {
        return when (sortOrder) {
            LibrarySortOrder.NAME -> book.data.title.trim().lowercase()
            LibrarySortOrder.LAST_READ -> book.data.lastOpened ?: 0L
            LibrarySortOrder.PROGRESS -> book.data.progress
            LibrarySortOrder.AUTHOR -> book.data.author.getAsString()?.lowercase() ?: ""
        }
    }

    val comparator = if (descending) {
        compareByDescending<SelectableBook> { key(it) }
    } else {
        compareBy { key(it) }
    }.thenBy { it.data.title.trim().lowercase() }

    return books.sortedWith(comparator)
}
