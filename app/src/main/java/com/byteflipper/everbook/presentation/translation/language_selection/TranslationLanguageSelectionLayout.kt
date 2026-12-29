/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.byteflipper.everbook.presentation.translation.language_selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.translation.isConnectedToValidatedWifi
import com.byteflipper.everbook.domain.translation.TranslationProviderMode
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
import com.byteflipper.everbook.presentation.translation.TranslationWifiRequiredBottomSheet
import com.byteflipper.everbook.ui.settings.TranslationModelFilter
import com.byteflipper.everbook.ui.settings.TranslatorSettingsState
import java.util.Locale

@Composable
fun TranslationLanguageSelectionLayout(
    role: TranslationLanguageSelectionRole,
    providerMode: TranslationProviderMode,
    selectedLanguageCode: String,
    requireWifi: Boolean,
    translatorState: TranslatorSettingsState,
    navigateBack: () -> Unit,
    onRefreshModels: () -> Unit,
    onDownloadModel: (String) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit
) {
    val (scrollBehavior, listState) = TopAppBarDefaults.collapsibleTopAppBarScrollBehavior()
    val density = LocalDensity.current
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(TranslationModelFilter.ALL) }
    var previousFilter by remember { mutableStateOf(selectedFilter) }
    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    var pendingSelection by remember { mutableStateOf<PendingLanguageSelection?>(null) }
    var wifiBlockedDownloadCode by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val showSearchBar = providerMode != TranslationProviderMode.IN_APP ||
            translatorState.modelManagerAvailable
    val showFilterIsland = providerMode == TranslationProviderMode.IN_APP &&
            translatorState.modelManagerAvailable
    val items = translationLanguageSelectionItems(
        role = role,
        providerMode = providerMode,
        selectedLanguageCode = selectedLanguageCode,
        requireWifi = requireWifi,
        translatorState = translatorState
    )
    val filteredItems = remember(query, selectedFilter, showFilterIsland, items) {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        items.filter { item ->
            val matchesFilter = if (!showFilterIsland) {
                true
            } else {
                when (selectedFilter) {
                    TranslationModelFilter.ALL -> true
                    TranslationModelFilter.DOWNLOADED -> item.downloaded == true
                    TranslationModelFilter.NOT_DOWNLOADED -> item.downloaded == false
                }
            }
            val matchesQuery = normalizedQuery.isBlank() ||
                    item.code.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                    item.title.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                    item.subtitle.orEmpty().lowercase(Locale.ROOT).contains(normalizedQuery)
            matchesFilter && matchesQuery
        }
    }

    LaunchedEffect(selectedFilter) {
        if (previousFilter != selectedFilter) {
            previousFilter = selectedFilter
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(pendingSelection, translatorState.models, translatorState.busyLanguageCodes) {
        val pending = pendingSelection ?: return@LaunchedEffect
        val model = translatorState.models.firstOrNull {
            it.language.code == pending.downloadLanguageCode
        }
        if (model?.downloaded == true) {
            onSelectLanguage(pending.selectedLanguageCode)
            pendingSelection = null
            navigateBack()
        }
    }

    val bottomSafeInsets = horizontalEdgeToEdgeInsets()
        .union(bottomEdgeToEdgeInsets(includeIme = true))

    val topContentPadding = if (!showSearchBar) {
        0.dp
    } else if (topOverlayHeightPx > 0) {
        with(density) { topOverlayHeightPx.toDp() } + 4.dp
    } else {
        68.dp
    }
    val bottomContentPadding = if (!showFilterIsland) {
        bottomEdgeToEdgeInsets(includeIme = true)
            .asPaddingValues()
            .calculateBottomPadding() + 16.dp
    } else if (bottomOverlayHeightPx > 0) {
        with(density) { bottomOverlayHeightPx.toDp() } + 8.dp
    } else {
        96.dp
    }

    wifiBlockedDownloadCode?.let { languageCode ->
        TranslationWifiRequiredBottomSheet(
            wifiOnly = requireWifi,
            onWifiOnlyChange = onWifiOnlyChange,
            onContinue = {
                pendingSelection = PendingLanguageSelection(
                    selectedLanguageCode = items.firstOrNull {
                        it.downloadLanguageCode == languageCode
                    }?.code ?: languageCode,
                    downloadLanguageCode = languageCode
                )
                onDownloadModel(languageCode)
                wifiBlockedDownloadCode = null
            },
            onDismiss = { wifiBlockedDownloadCode = null }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TranslationLanguageSelectionTopBar(
                role = role,
                providerMode = providerMode,
                modelManagerAvailable = translatorState.modelManagerAvailable,
                isLoadingModels = translatorState.isLoadingModels,
                scrollBehavior = scrollBehavior,
                navigateBack = navigateBack,
                refreshModels = onRefreshModels
            )
        }
    ) { paddingValues ->
        val topBarHeight = paddingValues.calculateTopPadding()
        val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = paddingValues)
        val totalTopInset = topBarHeight + topContentPadding
        val topScrimHeight = topBarHeight + if (showSearchBar) {
            if (topOverlayHeightPx > 0) with(density) { topOverlayHeightPx.toDp() } else 64.dp
        } else {
            0.dp
        }
        CompositionLocalProvider(LocalEdgeToEdgeTopInset provides totalTopInset) {
            Box(modifier = Modifier.fillMaxSize()) {
                TranslationLanguageSelectionList(
                    providerMode = providerMode,
                    modelManagerAvailable = translatorState.modelManagerAvailable,
                    errorMessage = translatorState.errorMessage,
                    items = filteredItems,
                    listState = listState,
                    topContentPadding = totalTopInset,
                    bottomContentPadding = bottomContentPadding,
                    onItemClick = { item ->
                        if (providerMode == TranslationProviderMode.IN_APP &&
                            item.downloadLanguageCode != null &&
                            item.downloaded == false
                        ) {
                            if (requireWifi && !context.isConnectedToValidatedWifi()) {
                                wifiBlockedDownloadCode = item.downloadLanguageCode
                            } else {
                                pendingSelection = PendingLanguageSelection(
                                    selectedLanguageCode = item.code,
                                    downloadLanguageCode = item.downloadLanguageCode
                                )
                                onDownloadModel(item.downloadLanguageCode)
                            }
                        } else {
                            onSelectLanguage(item.code)
                            navigateBack()
                        }
                    }
                )

                EdgeToEdgeTopScrim(topBarHeight = topScrimHeight)

                if (showSearchBar) {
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
                            query = query,
                            onQueryChange = { query = it }
                        )
                    }
                }

                EdgeToEdgeBottomScrim(
                    minHeight = if (showFilterIsland) bottomContentPadding.coerceAtMost(96.dp) else 0.dp
                )

                if (showFilterIsland) {
                    val filterOptions = listOf(
                        FloatingIslandOption(
                            value = TranslationModelFilter.ALL,
                            label = stringResource(id = R.string.translation_models_filter_all)
                        ),
                        FloatingIslandOption(
                            value = TranslationModelFilter.DOWNLOADED,
                            label = stringResource(id = R.string.translation_models_filter_downloaded)
                        ),
                        FloatingIslandOption(
                            value = TranslationModelFilter.NOT_DOWNLOADED,
                            label = stringResource(id = R.string.translation_models_filter_not_downloaded)
                        )
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { bottomOverlayHeightPx = it.height }
                            .windowInsetsPadding(bottomSafeInsets)
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
                    ) {
                        FloatingSegmentedIsland(
                            options = filterOptions,
                            selectedValue = selectedFilter,
                            onSelect = { selectedFilter = it },
                            equalWidth = false
                        )
                    }
                }
            }
        }
    }
}
