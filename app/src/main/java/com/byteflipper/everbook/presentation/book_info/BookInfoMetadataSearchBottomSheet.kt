/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.byteflipper.everbook.presentation.core.components.common.FloatingIslandOption
import com.byteflipper.everbook.presentation.core.components.common.FloatingSegmentedIsland
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.components.progress_indicator.CircularProgressIndicator
import com.byteflipper.everbook.ui.book_info.BookInfoEvent
import com.byteflipper.everbook.ui.book_info.BookMetadataSearchUiState

private const val HERO_CONFIDENCE_THRESHOLD = 0.66f

@Composable
fun BookInfoMetadataSearchBottomSheet(
    book: Book,
    searchState: BookMetadataSearchUiState,
    changeQuery: (BookInfoEvent.OnMetadataSearchQueryChange) -> Unit,
    changeAuthor: (BookInfoEvent.OnMetadataAuthorQueryChange) -> Unit,
    clearAuthor: (BookInfoEvent.OnMetadataClearAuthor) -> Unit,
    changeSource: (BookInfoEvent.OnMetadataSearchSourceFilterChange) -> Unit,
    submitSearch: (BookInfoEvent.OnMetadataSearchSubmit) -> Unit,
    changeApplyOptions: (BookInfoEvent.OnMetadataApplyOptionsChange) -> Unit,
    applyCandidate: (BookInfoEvent.OnApplyMetadataCandidate) -> Unit,
    dismissBottomSheet: (BookInfoEvent.OnDismissBottomSheet) -> Unit
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp >= 560 &&
        configuration.screenWidthDp > configuration.screenHeightDp

    val isBusy = searchState.applyingCandidateId != null
    val visibleResults = remember(searchState.results, searchState.sourceFilter) {
        searchState.visibleResults
    }
    val listState = rememberLazyListState()
    var expandedCandidateId by remember { mutableStateOf<String?>(null) }
    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var islandHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchState.sourceFilter) {
        listState.scrollToItem(0)
    }

    // Isolate inner vertical scroll so flinging the results never accidentally drags down the sheet.
    val blockSheetVerticalNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = Velocity(0f, available.y)
        }
    }

    val sourceAllLabel = stringResource(id = R.string.metadata_source_all)
    val sourceIslandOptions = remember(sourceAllLabel) {
        listOf<FloatingIslandOption<BookMetadataSource?>>(
            FloatingIslandOption(null, sourceAllLabel),
            FloatingIslandOption(BookMetadataSource.GOOGLE_BOOKS, "Google"),
            FloatingIslandOption(BookMetadataSource.OPEN_LIBRARY, "OpenLib"),
            FloatingIslandOption(BookMetadataSource.ITUNES, "iTunes"),
            FloatingIslandOption(BookMetadataSource.AUDIBLE, "Audible"),
            FloatingIslandOption(BookMetadataSource.FANTLAB, "FantLab"),
            FloatingIslandOption(BookMetadataSource.INTERNET_ARCHIVE, "Archive")
        ).filter { it.value == null || it.value in BookMetadataSource.enabled }
    }

    val topOverlayPadding = if (topOverlayHeightPx > 0) {
        with(density) { topOverlayHeightPx.toDp() } + 2.dp
    } else {
        112.dp
    }
    val bottomIslandPadding = if (islandHeightPx > 0) {
        with(density) { islandHeightPx.toDp() } + 14.dp
    } else {
        86.dp
    }

    ModalBottomSheet(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(if (isLandscape) 0.94f else 0.90f),
        hasFixedHeight = true,
        sheetMaxWidth = if (isLandscape) 780.dp else BottomSheetDefaults.SheetMaxWidth,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        // Fractional height already leaves space above the sheet. Material consumes the
        // top inset progressively on drag, which otherwise moves the entire header.
        contentWindowInsets = {
            BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        },
        // Keep the grip in the header, outside Material's clickable handle and tooltip.
        dragHandle = null,
        onDismissRequest = {
            if (!isBusy) {
                dismissBottomSheet(BookInfoEvent.OnDismissBottomSheet)
            }
        },
        sheetGesturesEnabled = !isBusy
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // The sheet handles vertical drags. The grip has no independent touch or animation state.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = if (isLandscape) 8.dp else 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape)
                    .semantics {
                        if (!isBusy) {
                            dismiss {
                                dismissBottomSheet(BookInfoEvent.OnDismissBottomSheet)
                                true
                            }
                        }
                    }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val mediaOverline = stringResource(
                        id = if (book.isAudiobook) R.string.metadata_overline_audiobook
                        else R.string.metadata_overline_ebook
                    )
                    Text(
                        text = mediaOverline.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(id = R.string.metadata_search_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(
                        visible = searchState.hasSearched && visibleResults.isNotEmpty(),
                        enter = fadeIn(tween(180)) + scaleIn(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = 420f
                            ),
                            initialScale = 0.72f
                        ),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            AnimatedContent(
                                targetState = visibleResults.size,
                                transitionSpec = {
                                    val dir = if (targetState >= initialState) 1 else -1
                                    (slideInVertically(tween(180, easing = FastOutSlowInEasing)) { dir * it / 2 } +
                                        fadeIn(tween(140))) togetherWith
                                        (slideOutVertically(tween(140)) { -dir * it / 2 } +
                                            fadeOut(tween(100))) using
                                        SizeTransform(clip = false)
                                },
                                label = "metadata_result_count"
                            ) { count ->
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(
                                    if (book.isAudiobook) R.drawable.ic_headphones
                                    else R.drawable.ic_auto_stories_rounded_24px
                                ),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            // Full-bleed results viewport where cards glide smoothly behind BOTH
            // the floating top search/chips overlay AND the floating bottom source island.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val selectedSourceFailed = searchState.sourceFilter != null &&
                    searchState.sourceFilter in searchState.failedSources
                val contentMode = when {
                    searchState.isSearching && visibleResults.isEmpty() -> MetadataSheetViewMode.LOADING
                    (searchState.allSourcesFailed || selectedSourceFailed) && visibleResults.isEmpty() -> MetadataSheetViewMode.ERROR
                    searchState.hasSearched && visibleResults.isEmpty() -> MetadataSheetViewMode.EMPTY
                    else -> MetadataSheetViewMode.RESULTS
                }

                AnimatedContent(
                    targetState = contentMode,
                    transitionSpec = {
                        (slideInVertically(
                            animationSpec = spring(
                                dampingRatio = 0.64f,
                                stiffness = 340f
                            )
                        ) { it / 16 } +
                            scaleIn(
                                animationSpec = spring(
                                    dampingRatio = 0.64f,
                                    stiffness = 340f
                                ),
                                initialScale = 0.95f
                            ) +
                            fadeIn(tween(190))) togetherWith
                            (fadeOut(tween(130)) + scaleOut(targetScale = 0.97f))
                    },
                    label = "metadata_sheet_content_mode",
                    modifier = Modifier.fillMaxSize()
                ) { mode ->
                    when (mode) {
                        MetadataSheetViewMode.LOADING -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = topOverlayPadding, bottom = bottomIslandPadding),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.size(80.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(44.dp),
                                                strokeWidth = 3.5.dp
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(id = R.string.metadata_searching),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        MetadataSheetViewMode.ERROR -> {
                            val isGoogleTab = searchState.sourceFilter == BookMetadataSource.GOOGLE_BOOKS
                            ExpressiveStatusPlaceholder(
                                icon = R.drawable.ic_warning_rounded_24px,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                iconTint = MaterialTheme.colorScheme.onErrorContainer,
                                title = stringResource(id = R.string.metadata_error_title),
                                description = stringResource(
                                    id = if (isGoogleTab) R.string.metadata_google_rate_limit_desc
                                    else R.string.metadata_error_desc
                                ),
                                primaryActionLabel = stringResource(id = R.string.metadata_retry),
                                primaryActionEnabled = !isBusy && searchState.hasValidQuery,
                                onPrimaryAction = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    submitSearch(BookInfoEvent.OnMetadataSearchSubmit)
                                },
                                secondaryActionLabel = if (searchState.sourceFilter != null) {
                                    stringResource(id = R.string.metadata_source_all)
                                } else null,
                                onSecondaryAction = if (searchState.sourceFilter != null) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        changeSource(BookInfoEvent.OnMetadataSearchSourceFilterChange(null))
                                    }
                                } else null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = topOverlayPadding, bottom = bottomIslandPadding)
                            )
                        }

                        MetadataSheetViewMode.EMPTY -> {
                            val canBroadenWithoutAuthor = searchState.authorQuery.isNotBlank() &&
                                searchState.query.isNotBlank()
                            ExpressiveStatusPlaceholder(
                                icon = R.drawable.ic_search_rounded_24px,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = stringResource(id = R.string.metadata_empty_title),
                                description = stringResource(id = R.string.metadata_empty_desc),
                                primaryActionLabel = if (canBroadenWithoutAuthor) {
                                    stringResource(id = R.string.metadata_search_without_author)
                                } else {
                                    stringResource(id = R.string.metadata_retry)
                                },
                                primaryActionEnabled = !isBusy && searchState.hasValidQuery,
                                onPrimaryAction = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (canBroadenWithoutAuthor) {
                                        clearAuthor(BookInfoEvent.OnMetadataClearAuthor)
                                    } else {
                                        submitSearch(BookInfoEvent.OnMetadataSearchSubmit)
                                    }
                                },
                                secondaryActionLabel = if (canBroadenWithoutAuthor) {
                                    stringResource(id = R.string.metadata_retry)
                                } else null,
                                onSecondaryAction = if (canBroadenWithoutAuthor) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        submitSearch(BookInfoEvent.OnMetadataSearchSubmit)
                                    }
                                } else null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = topOverlayPadding, bottom = bottomIslandPadding)
                            )
                        }

                        MetadataSheetViewMode.RESULTS -> {
                            val hasHero = visibleResults.isNotEmpty() &&
                                visibleResults.first().matchConfidence >= HERO_CONFIDENCE_THRESHOLD
                            val restCount = if (hasHero) visibleResults.size - 1 else visibleResults.size

                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(blockSheetVerticalNestedScroll),
                                contentPadding = PaddingValues(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = topOverlayPadding,
                                    bottom = bottomIslandPadding
                                ),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(
                                    items = visibleResults,
                                    key = { _, item -> item.id }
                                ) { index, candidate ->
                                    val isHero = hasHero && index == 0
                                    val groupIndex = if (hasHero) index - 1 else index
                                    val shape = when {
                                        isHero -> RoundedCornerShape(24.dp)
                                        restCount <= 1 -> RoundedCornerShape(22.dp)
                                        groupIndex == 0 -> RoundedCornerShape(
                                            topStart = 22.dp,
                                            topEnd = 22.dp,
                                            bottomStart = 8.dp,
                                            bottomEnd = 8.dp
                                        )
                                        groupIndex == restCount - 1 -> RoundedCornerShape(
                                            topStart = 8.dp,
                                            topEnd = 8.dp,
                                            bottomStart = 22.dp,
                                            bottomEnd = 22.dp
                                        )
                                        else -> RoundedCornerShape(8.dp)
                                    }

                                    Column(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = tween(220),
                                            placementSpec = spring(
                                                dampingRatio = 0.64f,
                                                stiffness = 340f
                                            ),
                                            fadeOutSpec = tween(150)
                                        )
                                    ) {
                                        ExpressiveMetadataCandidateCard(
                                            candidate = candidate,
                                            isHero = isHero,
                                            shape = shape,
                                            expanded = expandedCandidateId == candidate.id,
                                            isApplying = searchState.applyingCandidateId == candidate.id,
                                            enabled = !isBusy,
                                            onToggleExpand = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expandedCandidateId = if (expandedCandidateId == candidate.id) {
                                                    null
                                                } else {
                                                    candidate.id
                                                }
                                            },
                                            onApply = {
                                                keyboard?.hide()
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                applyCandidate(
                                                    BookInfoEvent.OnApplyMetadataCandidate(
                                                        candidate = candidate,
                                                        context = context
                                                    )
                                                )
                                            }
                                        )
                                        if (isHero && restCount > 0) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = stringResource(id = R.string.metadata_more_matches).uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    letterSpacing = 1.2.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating top chrome: Morphing Author <-> Book pill row + Connected Fill-Fields strip
                // with soft top vertical fade so scrolled content glides smoothly underneath.
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to MaterialTheme.colorScheme.surfaceContainerLow,
                                0.68f to MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f),
                                1f to Color.Transparent
                            )
                        )
                        .onSizeChanged { topOverlayHeightPx = it.height }
                        .padding(top = 4.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MorphingMetadataSearchRow(
                        titleQuery = searchState.query,
                        authorQuery = searchState.authorQuery,
                        isbnHint = searchState.isbnHint,
                        enabled = !isBusy,
                        canSubmit = searchState.hasValidQuery,
                        onTitleChange = { changeQuery(BookInfoEvent.OnMetadataSearchQueryChange(it)) },
                        onAuthorChange = { changeAuthor(BookInfoEvent.OnMetadataAuthorQueryChange(it)) },
                        onClearAuthor = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clearAuthor(BookInfoEvent.OnMetadataClearAuthor)
                        },
                        onSubmit = {
                            keyboard?.hide()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            submitSearch(BookInfoEvent.OnMetadataSearchSubmit)
                        }
                    )

                    ExpressiveFillFieldsGroup(
                        options = searchState.applyOptions,
                        enabled = !isBusy,
                        onChange = { next ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            changeApplyOptions(BookInfoEvent.OnMetadataApplyOptionsChange(next))
                        }
                    )

                    AnimatedVisibility(visible = searchState.isSearching && visibleResults.isNotEmpty()) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            amplitude = 0.7f,
                            wavelength = 32.dp,
                            waveSpeed = 24.dp
                        )
                    }
                }

                // Bottom gradient scrim + FloatingSegmentedIsland for instant source switching
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.35f to MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
                                1f to MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        )
                        .onSizeChanged { islandHeightPx = it.height }
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingSegmentedIsland(
                        options = sourceIslandOptions,
                        selectedValue = searchState.sourceFilter,
                        scrollable = true,
                        onSelect = { source ->
                            if (!isBusy) {
                                keyboard?.hide()
                                changeSource(BookInfoEvent.OnMetadataSearchSourceFilterChange(source))
                            }
                        }
                    )
                }
            }
        }
    }
}

private enum class MetadataSheetViewMode {
    LOADING,
    ERROR,
    EMPTY,
    RESULTS
}
