/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshState
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.browse.display.BrowseLayout
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.top_bar.FloatingTopBarHost
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavBottomInset
import com.byteflipper.everbook.ui.browse.BrowseEvent
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.theme.DefaultTransition

@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseScaffold(
    files: List<SelectableFile>,
    refreshState: PullRefreshState,
    listState: LazyListState,
    gridState: LazyGridState,
    layout: BrowseLayout,
    gridSize: Int,
    autoGridSize: Boolean,
    includedFilterItems: List<String>,
    pinnedPaths: List<String>,
    canScrollBackList: Boolean,
    canScrollBackGrid: Boolean,
    hasSelectedItems: Boolean,
    selectedItemsCount: Int,
    isRefreshing: Boolean,
    isLoading: Boolean,
    dialogHidden: Boolean,
    filesEmpty: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    focusRequester: FocusRequester,
    searchVisibility: (BrowseEvent.OnSearchVisibility) -> Unit,
    searchQueryChange: (BrowseEvent.OnSearchQueryChange) -> Unit,
    search: (BrowseEvent.OnSearch) -> Unit,
    requestFocus: (BrowseEvent.OnRequestFocus) -> Unit,
    clearSelectedFiles: (BrowseEvent.OnClearSelectedFiles) -> Unit,
    selectFiles: (BrowseEvent.OnSelectFiles) -> Unit,
    selectFile: (BrowseEvent.OnSelectFile) -> Unit,
    showFilterBottomSheet: (BrowseEvent.OnShowFilterBottomSheet) -> Unit,
    showAddDialog: (BrowseEvent.OnShowAddDialog) -> Unit,
    changePinnedPaths: (MainEvent.OnChangeBrowsePinnedPaths) -> Unit,
    navigateToBrowseSettings: () -> Unit,
) {
    var showGuide by rememberSaveable { mutableStateOf(false) }
    val floatingBottomInset = LocalFloatingNavBottomInset.current
    if (showGuide) {
        AddBookGuide(onDismiss = { showGuide = false })
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .pullRefresh(refreshState),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            AnimatedVisibility(
                visible = !showSearch && !hasSelectedItems && dialogHidden && !isLoading,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.88f),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.88f)
            ) {
                val guideInteraction = remember { MutableInteractionSource() }
                val guidePressed by guideInteraction.collectIsPressedAsState()
                val guideCorner by animateDpAsState(
                    targetValue = if (guidePressed) 14.dp else 28.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "GuideFabCorner"
                )
                ExtendedFloatingActionButton(
                    modifier = Modifier.padding(bottom = floatingBottomInset),
                    onClick = { showGuide = true },
                    interactionSource = guideInteraction,
                    shape = RoundedCornerShape(guideCorner),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_help_outline_24),
                            contentDescription = null
                        )
                    },
                    text = {
                        StyledText(
                            text = stringResource(R.string.book_guide_label),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                )
            }
        }
    ) { _ ->
        FloatingTopBarHost(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                BrowseTopBar(
                    files = files,
                    layout = layout,
                    includedFilterItems = includedFilterItems,
                    canScrollBackList = canScrollBackList,
                    canScrollBackGrid = canScrollBackGrid,
                    hasSelectedItems = hasSelectedItems,
                    selectedItemsCount = selectedItemsCount,
                    showSearch = showSearch,
                    searchQuery = searchQuery,
                    focusRequester = focusRequester,
                    searchVisibility = searchVisibility,
                    searchQueryChange = searchQueryChange,
                    search = search,
                    requestFocus = requestFocus,
                    clearSelectedFiles = clearSelectedFiles,
                    selectFiles = selectFiles,
                    showFilterBottomSheet = showFilterBottomSheet,
                    showAddDialog = showAddDialog
                )
            }
        ) {
            DefaultTransition(visible = !isLoading) {
                BrowseLayout(
                    files = files,
                    pinnedPaths = pinnedPaths,
                    layout = layout,
                    gridSize = gridSize,
                    autoGridSize = autoGridSize,
                    listState = listState,
                    gridState = gridState,
                    headerContent = { header, pinned, fileCount, isFirst ->
                        BrowseLayoutHeader(
                            header = header,
                            pinned = pinned,
                            fileCount = fileCount,
                            isFirst = isFirst,
                            compactBottom = layout == BrowseLayout.GRID,
                            pin = {
                                changePinnedPaths(
                                    MainEvent.OnChangeBrowsePinnedPaths(
                                        value = header
                                    )
                                )
                            }
                        )
                    },
                    itemContent = { file, listShape, bottomSpacing ->
                        BrowseItem(
                            file = file,
                            layout = layout,
                            listShape = listShape,
                            bottomSpacing = bottomSpacing,
                            hasSelectedItems = hasSelectedItems,
                            onLongClick = {
                                if (!file.selected) {
                                    selectFile(
                                        BrowseEvent.OnSelectFile(
                                            includedFileFormats = includedFilterItems,
                                            file = file
                                        )
                                    )
                                }
                            },
                            onClick = {
                                selectFile(
                                    BrowseEvent.OnSelectFile(
                                        includedFileFormats = includedFilterItems,
                                        file = file
                                    )
                                )
                            }
                        )
                    }
                )
            }

            BrowseEmptyPlaceholder(
                filesEmpty = filesEmpty,
                dialogHidden = dialogHidden,
                isLoading = isLoading,
                isRefreshing = isRefreshing,
                navigateToBrowseSettings = navigateToBrowseSettings
            )

            BrowseRefreshIndicator(
                isRefreshing = isRefreshing,
                refreshState = refreshState
            )
        }
    }
}