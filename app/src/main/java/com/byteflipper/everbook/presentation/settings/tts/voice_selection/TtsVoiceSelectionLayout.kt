/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.byteflipper.everbook.presentation.settings.tts.voice_selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsProviderId
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.domain.tts.TtsVoiceFilters
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeBottomScrim
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeTopScrim
import com.byteflipper.everbook.presentation.core.components.common.FloatingIslandOption
import com.byteflipper.everbook.presentation.core.components.common.FloatingSearchBar
import com.byteflipper.everbook.presentation.core.components.common.FloatingSegmentedIsland
import com.byteflipper.everbook.presentation.core.components.common.LocalEdgeToEdgeTopInset
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.core.components.common.horizontalEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.core.components.top_bar.collapsibleTopAppBarScrollBehavior
import com.byteflipper.everbook.ui.settings.TtsVoiceSelectionState

@Composable
fun TtsVoiceSelectionLayout(
    state: TtsVoiceSelectionState,
    navigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onChangeProvider: (TtsProviderId) -> Unit = {},
    onQueryChange: (String) -> Unit,
    onShowFilters: () -> Unit,
    onDismissFilters: () -> Unit,
    onDraftFiltersChange: (TtsVoiceFilters) -> Unit,
    onApplyFilters: () -> Unit,
    onResetFilters: () -> Unit,
    onPreview: (TtsVoice) -> Unit,
    onSelect: (TtsVoice) -> Unit,
    onClearSelection: () -> Unit
) {
    val (scrollBehavior, listState) = TopAppBarDefaults.collapsibleTopAppBarScrollBehavior()
    val density = LocalDensity.current
    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    var previousProviderId by remember { mutableStateOf(state.providerId) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = info.totalItemsCount
            total > 0 && lastVisible >= total - 4
        }
    }
    val activeFilterCount = state.filters.activeCount()

    LaunchedEffect(shouldLoadMore, state.hasMore, state.isLoading, state.isLoadingMore) {
        if (shouldLoadMore && state.hasMore && !state.isLoading && !state.isLoadingMore) {
            onLoadMore()
        }
    }

    LaunchedEffect(state.providerId) {
        if (previousProviderId != state.providerId) {
            previousProviderId = state.providerId
            listState.scrollToItem(0)
        }
    }

    val topContentPadding = if (topOverlayHeightPx > 0) {
        with(density) { topOverlayHeightPx.toDp() } + 4.dp
    } else {
        68.dp
    }
    val bottomContentPadding = if (bottomOverlayHeightPx > 0) {
        with(density) { bottomOverlayHeightPx.toDp() } + 8.dp
    } else {
        96.dp
    }
    val bottomSafeInsets = horizontalEdgeToEdgeInsets()
        .union(bottomEdgeToEdgeInsets(includeIme = true))

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TtsVoiceSelectionTopBar(
                    isLoading = state.isLoading,
                    apiKeyMissing = state.apiKeyMissing,
                    activeFilterCount = activeFilterCount,
                    scrollBehavior = scrollBehavior,
                    navigateBack = navigateBack,
                    onRefresh = onRefresh,
                    onOpenFilters = onShowFilters
                )
            }
        ) { paddingValues ->
            val topBarHeight = paddingValues.calculateTopPadding()
            val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = paddingValues)
            val totalTopInset = topBarHeight + topContentPadding
            CompositionLocalProvider(LocalEdgeToEdgeTopInset provides totalTopInset) {
                Box(modifier = Modifier.fillMaxSize()) {
                    TtsVoiceSelectionList(
                        state = state,
                        listState = listState,
                        topContentPadding = totalTopInset,
                        bottomContentPadding = bottomContentPadding,
                        onPreview = onPreview,
                        onSelect = onSelect,
                        onClearSelection = onClearSelection
                    )

                    EdgeToEdgeTopScrim(
                        topBarHeight = topBarHeight + (if (topOverlayHeightPx > 0) with(density) { topOverlayHeightPx.toDp() } else 64.dp)
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = topBarHeight)
                            .onSizeChanged { topOverlayHeightPx = it.height }
                            .padding(
                                start = edgeStart + 16.dp,
                                end = edgeEnd + 16.dp,
                                top = 8.dp,
                                bottom = 6.dp
                            )
                    ) {
                        FloatingSearchBar(
                            query = state.query,
                            onQueryChange = onQueryChange
                        )
                    }

                    EdgeToEdgeBottomScrim(
                        minHeight = bottomContentPadding.coerceAtMost(96.dp)
                    )

                    val providerOptions = listOf(
                        FloatingIslandOption(
                            value = TtsProviderId.SYSTEM,
                            label = stringResource(id = R.string.tts_provider_system)
                        ),
                        FloatingIslandOption(
                            value = TtsProviderId.FISH_AUDIO,
                            label = stringResource(id = R.string.tts_provider_fish_audio)
                        )
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { bottomOverlayHeightPx = it.height }
                            .windowInsetsPadding(bottomSafeInsets)
                            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 14.dp)
                    ) {
                        FloatingSegmentedIsland(
                            options = providerOptions,
                            selectedValue = state.providerId,
                            onSelect = onChangeProvider,
                            equalWidth = true
                        )
                    }
                }
            }
        }

        if (state.showFiltersSheet) {
            TtsVoiceFiltersBottomSheet(
                appLanguageCode = state.appLanguageCode,
                isSystemProvider = state.providerId != TtsProviderId.FISH_AUDIO,
                draft = state.draftFilters,
                onDraftChange = onDraftFiltersChange,
                onApply = onApplyFilters,
                onReset = onResetFilters,
                onDismiss = onDismissFilters
            )
        }
    }
}
