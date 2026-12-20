/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.book_info

import com.byteflipper.everbook.data.metadata.MetadataQuerySanitizer
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchQuery
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.byteflipper.everbook.domain.use_case.metadata.SearchBookMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class MetadataSearchController(
    private val state: MutableStateFlow<BookInfoState>,
    private val searchBookMetadata: SearchBookMetadata
) {
    private var searchJob: Job? = null

    fun cancel() {
        searchJob?.cancel()
        searchJob = null
    }

    fun onEvent(event: BookInfoEvent.MetadataSearch, scope: CoroutineScope) {
        when (event) {
            is BookInfoEvent.OnShowMetadataSearchBottomSheet -> {
                val currentBook = state.value.book
                val sanitized = MetadataQuerySanitizer.buildInitialQuery(
                    rawTitle = currentBook.title,
                    rawAuthor = currentBook.author.getAsString(),
                    rawDescription = currentBook.description
                )
                state.update {
                    it.copy(
                        bottomSheet = BookInfoScreen.METADATA_SEARCH_BOTTOM_SHEET,
                        metadataSearch = it.metadataSearch.copy(
                            query = sanitized.titleQuery,
                            authorQuery = sanitized.authorQuery.orEmpty(),
                            isbnHint = sanitized.isbnHint,
                            sourceFilter = null,
                            isSearching = sanitized.titleQuery.isNotBlank() || !sanitized.authorQuery.isNullOrBlank(),
                            hasSearched = false,
                            results = emptyList(),
                            queriedSources = emptySet(),
                            failedSources = emptySet(),
                            allSourcesFailed = false,
                            applyingCandidateId = null
                        )
                    )
                }
                if (state.value.metadataSearch.hasValidQuery) {
                    search(scope, targetSource = null)
                }
            }

            is BookInfoEvent.OnMetadataSearchQueryChange -> {
                changeMetadataQuery {
                    copy(query = event.query, isbnHint = MetadataQuerySanitizer.extractIsbn(event.query))
                }
            }

            is BookInfoEvent.OnMetadataAuthorQueryChange -> {
                changeMetadataQuery { copy(authorQuery = event.author) }
            }

            is BookInfoEvent.OnMetadataClearAuthor -> {
                changeMetadataQuery { copy(authorQuery = "") }
                if (state.value.metadataSearch.hasValidQuery) {
                    search(scope, targetSource = state.value.metadataSearch.sourceFilter)
                }
            }

            is BookInfoEvent.OnMetadataSearchSourceFilterChange -> {
                val prev = state.value.metadataSearch
                val nextSource = event.source
                state.update {
                    it.copy(
                        metadataSearch = it.metadataSearch.copy(sourceFilter = nextSource)
                    )
                }
                // Instant local filtering when we already queried the selected source successfully;
                // otherwise fetch missing/failed source(s) seamlessly.
                val needsFetch = when (nextSource) {
                    null -> !prev.queriedSources.containsAll(BookMetadataSource.enabled)
                    else -> nextSource !in prev.queriedSources || nextSource in prev.failedSources
                }
                if (needsFetch && state.value.metadataSearch.hasValidQuery) {
                    search(scope, targetSource = nextSource, mergeWithExisting = nextSource != null)
                }
            }

            is BookInfoEvent.OnMetadataSearchSubmit -> {
                if (state.value.metadataSearch.hasValidQuery) {
                    search(scope, targetSource = state.value.metadataSearch.sourceFilter)
                }
            }

            is BookInfoEvent.OnMetadataApplyOptionsChange -> {
                state.update {
                    it.copy(
                        metadataSearch = it.metadataSearch.copy(applyOptions = event.options)
                    )
                }
            }
        }
    }

    private fun changeMetadataQuery(change: BookMetadataSearchUiState.() -> BookMetadataSearchUiState) {
        searchJob?.cancel()
        state.update { state ->
            val search = state.metadataSearch.change()
            state.copy(
                metadataSearch = search.copy(
                    isSearching = false,
                    hasSearched = false,
                    results = emptyList(),
                    queriedSources = emptySet(),
                    failedSources = emptySet(),
                    allSourcesFailed = false
                )
            )
        }
    }

    private fun search(
        scope: CoroutineScope,
        targetSource: BookMetadataSource? = null,
        mergeWithExisting: Boolean = false
    ) {
        searchJob?.cancel()
        searchJob = scope.launch(Dispatchers.Main.immediate) {
            val snapshot = state.value
            val search = snapshot.metadataSearch
            if (!search.hasValidQuery) return@launch

            state.update {
                it.copy(
                    metadataSearch = it.metadataSearch.copy(
                        isSearching = true,
                        allSourcesFailed = false
                    )
                )
            }

            searchBookMetadata.stream(
                BookMetadataSearchQuery(
                    query = search.query.trim(),
                    authorHint = search.authorQuery.trim().takeIf { it.isNotBlank() },
                    isbnHint = search.isbnHint,
                    preferAudiobooks = snapshot.book.isAudiobook,
                    sourceFilter = targetSource
                )
            ).collect { result ->
                state.update { state ->
                    val current = state.metadataSearch
                    val mergedResults = if (mergeWithExisting && targetSource != null) {
                        val kept = current.results.filterNot { it.source == targetSource }
                        (kept + result.candidates).sortedByDescending { it.matchConfidence }
                    } else {
                        result.candidates
                    }
                    val mergedQueried = if (mergeWithExisting) {
                        current.queriedSources + result.completedSources
                    } else {
                        result.completedSources
                    }
                    val mergedFailed = if (mergeWithExisting) {
                        (current.failedSources - result.completedSources) + result.failedSources
                    } else {
                        result.failedSources
                    }
                    val effectiveAllFailed = if (mergeWithExisting) {
                        result.isComplete && mergedResults.isEmpty() && mergedFailed.containsAll(mergedQueried)
                    } else {
                        result.allSourcesFailed
                    }

                    state.copy(
                        metadataSearch = current.copy(
                            isSearching = !result.isComplete,
                            hasSearched = current.hasSearched || result.isComplete || mergedResults.isNotEmpty(),
                            results = mergedResults,
                            queriedSources = mergedQueried,
                            failedSources = mergedFailed,
                            allSourcesFailed = effectiveAllFailed
                        )
                    )
                }
            }
        }
    }
}
