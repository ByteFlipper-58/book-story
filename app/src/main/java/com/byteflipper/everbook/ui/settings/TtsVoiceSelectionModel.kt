/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.byteflipper.everbook.data.tts.FishAudioTtsProvider
import com.byteflipper.everbook.data.tts.SystemTtsProvider
import com.byteflipper.everbook.domain.tts.TtsController
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.domain.tts.TtsVoiceFilters
import com.byteflipper.everbook.domain.tts.TtsVoiceSort
import com.byteflipper.everbook.domain.tts.TtsPreferencesRepository
import kotlinx.coroutines.flow.collectLatest
import com.byteflipper.everbook.domain.use_case.data_store.GetDatastore
import com.byteflipper.everbook.presentation.core.constants.DataStoreConstants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class TtsVoiceSelectionModel @Inject constructor(
    private val fishAudioTtsProvider: FishAudioTtsProvider,
    private val systemTtsProvider: SystemTtsProvider,
    private val preferences: TtsPreferencesRepository,
    private val ttsController: TtsController,
    private val getDatastore: GetDatastore
) : ViewModel() {

    private val _state = MutableStateFlow(TtsVoiceSelectionState())
    val state = _state.asStateFlow()

    private var allSystemVoices: List<TtsVoice> = emptyList()
    private var refreshJob: Job? = null
    private var searchJob: Job? = null
    private var previewJob: Job? = null
    private var loadMoreJob: Job? = null
    private var providerJob: Job? = null

    init {
        viewModelScope.launch {
            val appLanguage = getDatastore.execute(DataStoreConstants.LANGUAGE)
                ?.take(2)
                ?.lowercase(Locale.ROOT)
                ?.takeIf { it.isNotBlank() }
                ?: Locale.getDefault().language.take(2).lowercase(Locale.ROOT)
            var initialized = false
            var lastApiKey: String? = null
            preferences.changes.collectLatest { settings ->
                val previous = _state.value
                val providerChanged = previous.providerId != settings.provider
                val needsRefresh = !initialized || providerChanged || lastApiKey != settings.fishApiKey
                val selectionChanged = !initialized || providerChanged || previous.selectedVoiceId != settings.voiceId
                if (providerChanged) {
                    stopPreviewInternal()
                    refreshJob?.cancel()
                    searchJob?.cancel()
                    loadMoreJob?.cancel()
                }
                val filters = if (!initialized || providerChanged) TtsVoiceFilters(language = appLanguage)
                    else previous.filters
                _state.update {
                    it.copy(
                        providerId = settings.provider, selectedVoiceId = settings.voiceId,
                        selectedVoiceName = if (selectionChanged) "" else it.selectedVoiceName,
                        apiKeyMissing = settings.provider == TtsProviderId.FISH_AUDIO && settings.fishApiKey.isBlank(),
                        appLanguageCode = appLanguage, filters = filters,
                        draftFilters = if (!initialized || providerChanged) filters else it.draftFilters,
                        voices = if (providerChanged) emptyList() else it.voices,
                        isLoading = if (providerChanged) false else it.isLoading,
                        isLoadingMore = if (providerChanged) false else it.isLoadingMore
                    )
                }
                initialized = true
                lastApiKey = settings.fishApiKey
                if (needsRefresh) refresh(resetPage = true)
                if (selectionChanged && settings.voiceId.isNotBlank()) {
                    val voice = try {
                        if (settings.provider == TtsProviderId.FISH_AUDIO)
                            fishAudioTtsProvider.resolveVoice(settings.voiceId)
                        else systemTtsProvider.resolveVoice(settings.voiceId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    _state.update { it.copy(selectedVoiceName = voice?.name.orEmpty()) }
                }
            }
        }
    }

    fun onEvent(event: TtsVoiceSelectionEvent) {
        when (event) {
            TtsVoiceSelectionEvent.OnRefresh -> refresh(resetPage = true)

            TtsVoiceSelectionEvent.OnLoadMore -> loadMore()

            is TtsVoiceSelectionEvent.OnChangeProvider -> {
                if (_state.value.providerId == event.providerId) return
                stopPreviewInternal()
                refreshJob?.cancel()
                searchJob?.cancel()
                loadMoreJob?.cancel()
                providerJob?.cancel()
                providerJob = viewModelScope.launch {
                    preferences.update { withProvider(event.providerId) }
                }
            }

            is TtsVoiceSelectionEvent.OnChangeQuery -> {
                _state.update { it.copy(query = event.query) }
                if (_state.value.providerId != TtsProviderId.FISH_AUDIO) {
                    applySystemFilters()
                    return
                }
                searchJob?.cancel()
                refreshJob?.cancel()
                loadMoreJob?.cancel()
                _state.update { it.copy(isLoading = false, isLoadingMore = false) }
                searchJob = viewModelScope.launch {
                    delay(350)
                    refresh(resetPage = true)
                }
            }

            TtsVoiceSelectionEvent.OnShowFilters -> {
                _state.update {
                    it.copy(
                        showFiltersSheet = true,
                        draftFilters = it.filters
                    )
                }
            }

            TtsVoiceSelectionEvent.OnDismissFilters -> {
                _state.update {
                    it.copy(
                        showFiltersSheet = false,
                        draftFilters = it.filters
                    )
                }
            }

            is TtsVoiceSelectionEvent.OnChangeDraftFilters -> {
                _state.update { it.copy(draftFilters = event.filters) }
            }

            TtsVoiceSelectionEvent.OnApplyFilters -> {
                stopPreviewInternal()
                val applied = _state.value.draftFilters
                if (_state.value.providerId != TtsProviderId.FISH_AUDIO) {
                    _state.update {
                        it.copy(
                            filters = applied,
                            showFiltersSheet = false,
                            errorMessage = null
                        )
                    }
                    applySystemFilters()
                    return
                }
                _state.update {
                    it.copy(
                        filters = applied,
                        showFiltersSheet = false,
                        voices = emptyList(),
                        pageNumber = 1,
                        hasMore = false,
                        errorMessage = null
                    )
                }
                refresh(resetPage = true)
            }

            TtsVoiceSelectionEvent.OnResetFilters -> {
                val reset = TtsVoiceFilters(language = _state.value.appLanguageCode)
                _state.update { it.copy(draftFilters = reset) }
            }

            is TtsVoiceSelectionEvent.OnPreview -> preview(event.voice)

            TtsVoiceSelectionEvent.OnStopPreview -> stopPreviewInternal()

            TtsVoiceSelectionEvent.OnClearSelection -> {
                stopPreviewInternal()
                viewModelScope.launch { preferences.update { copy(voiceId = "") } }
                _state.update {
                    it.copy(selectedVoiceId = "", selectedVoiceName = "")
                }
            }

            TtsVoiceSelectionEvent.OnDismissError -> {
                _state.update { it.copy(errorMessage = null) }
            }
        }
    }

    fun markSelected(voice: TtsVoice) {
        stopPreviewInternal()
        viewModelScope.launch { preferences.update { copy(voiceId = voice.id) } }
        _state.update {
            it.copy(
                selectedVoiceId = voice.id,
                selectedVoiceName = voice.name
            )
        }
    }

    override fun onCleared() {
        stopPreviewInternal()
        super.onCleared()
    }

    private fun refresh(resetPage: Boolean) {
        if (_state.value.providerId != TtsProviderId.FISH_AUDIO) {
            refreshSystemVoices()
            return
        }
        if (_state.value.apiKeyMissing) return
        refreshJob?.cancel()
        loadMoreJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    errorMessage = null,
                    pageNumber = if (resetPage) 1 else it.pageNumber,
                    voices = if (resetPage) emptyList() else it.voices
                )
            }
            val current = _state.value
            runCatching {
                fishAudioTtsProvider.fetchVoices(
                    query = current.query,
                    pageNumber = 1,
                    pageSize = PAGE_SIZE,
                    filters = current.filters
                )
            }.onSuccess { page ->
                _state.update {
                    it.copy(
                        voices = page.items,
                        pageNumber = page.pageNumber,
                        hasMore = page.hasMore,
                        isLoading = false
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to load voices"
                    )
                }
            }
        }
    }

    private fun refreshSystemVoices() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    hasMore = false,
                    errorMessage = null
                )
            }
            runCatching {
                systemTtsProvider.fetchVoices()
            }.onSuccess { voices ->
                allSystemVoices = voices
                val currentFilters = _state.value.filters
                val hasLanguageMatches = currentFilters.language.isNullOrBlank() ||
                    voices.any { matchesLanguage(it, currentFilters.language) }
                val effectiveFilters = if (hasLanguageMatches) {
                    currentFilters
                } else {
                    currentFilters.copy(language = null)
                }
                _state.update {
                    it.copy(
                        filters = effectiveFilters,
                        draftFilters = effectiveFilters,
                        isLoading = false
                    )
                }
                applySystemFilters()
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to load system voices"
                    )
                }
            }
        }
    }

    private fun applySystemFilters() {
        val current = _state.value
        val q = current.query.trim().lowercase(Locale.ROOT)
        val lang = current.filters.language
        val filtered = allSystemVoices
            .filter { voice ->
                (lang.isNullOrBlank() || matchesLanguage(voice, lang)) &&
                    (q.isBlank() ||
                        voice.name.lowercase(Locale.ROOT).contains(q) ||
                        voice.id.lowercase(Locale.ROOT).contains(q) ||
                        voice.localeTag.lowercase(Locale.ROOT).contains(q))
            }
            .let { list ->
                when (current.filters.sort) {
                    TtsVoiceSort.SCORE -> list.sortedWith(
                        compareByDescending<TtsVoice> { !it.isNetwork }
                            .thenByDescending { it.quality }
                            .thenBy { it.name }
                    )
                    TtsVoiceSort.POPULAR -> list.sortedWith(
                        compareByDescending<TtsVoice> { it.quality }
                            .thenBy { it.isNetwork }
                            .thenBy { it.name }
                    )
                    TtsVoiceSort.NEWEST -> list.sortedBy { it.name }
                }
            }
        _state.update {
            it.copy(
                voices = filtered,
                hasMore = false,
                isLoading = false,
                isLoadingMore = false
            )
        }
    }

    private fun matchesLanguage(voice: TtsVoice, languageCode: String): Boolean {
        val target = languageCode.trim().lowercase(Locale.ROOT).substringBefore('-')
        if (target.isBlank()) return true
        return voice.languages.any { it.lowercase(Locale.ROOT).substringBefore('-') == target } ||
            voice.localeTag.lowercase(Locale.ROOT).substringBefore('-') == target
    }

    private fun loadMore() {
        val current = _state.value
        if (current.providerId != TtsProviderId.FISH_AUDIO ||
            !current.hasMore ||
            current.isLoading ||
            current.isLoadingMore ||
            current.apiKeyMissing
        ) {
            return
        }
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            val nextPage = current.pageNumber + 1
            _state.update { it.copy(isLoadingMore = true, errorMessage = null) }
            runCatching {
                fishAudioTtsProvider.fetchVoices(
                    query = current.query,
                    pageNumber = nextPage,
                    pageSize = PAGE_SIZE,
                    filters = current.filters
                )
            }.onSuccess { page ->
                _state.update { state ->
                    val merged = LinkedHashMap<String, TtsVoice>()
                    state.voices.forEach { merged[it.id] = it }
                    page.items.forEach { merged[it.id] = it }
                    state.copy(
                        voices = merged.values.toList(),
                        pageNumber = page.pageNumber,
                        hasMore = page.hasMore,
                        isLoadingMore = false
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(
                        isLoadingMore = false,
                        errorMessage = error.message ?: "Failed to load more voices"
                    )
                }
            }
        }
    }

    private fun preview(voice: TtsVoice) {
        if (_state.value.previewVoiceId == voice.id) {
            stopPreviewInternal()
            return
        }
        ttsController.pause()
        previewJob?.cancel()
        fishAudioTtsProvider.stopPreview()
        systemTtsProvider.stopPreview()
        previewJob = viewModelScope.launch {
            _state.update { it.copy(previewVoiceId = voice.id, errorMessage = null) }
            runCatching {
                if (_state.value.providerId == TtsProviderId.FISH_AUDIO) {
                    fishAudioTtsProvider.playPreview(voice)
                } else {
                    systemTtsProvider.playPreview(voice)
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(
                        previewVoiceId = null,
                        errorMessage = error.message ?: "Preview failed"
                    )
                }
            }.onSuccess {
                _state.update { it.copy(previewVoiceId = null) }
            }
        }
    }

    private fun stopPreviewInternal() {
        previewJob?.cancel()
        previewJob = null
        fishAudioTtsProvider.stopPreview()
        systemTtsProvider.stopPreview()
        _state.update { it.copy(previewVoiceId = null) }
    }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
