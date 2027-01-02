/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader
import androidx.compose.ui.res.painterResource

import android.annotation.SuppressLint
import com.byteflipper.everbook.domain.distribution.ReaderInlineViewFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.Bookmark
import com.byteflipper.everbook.domain.reader.Checkpoint
import com.byteflipper.everbook.domain.reader.FontWithName
import com.byteflipper.everbook.domain.reader.ReaderFontThickness
import com.byteflipper.everbook.domain.reader.ReaderHorizontalGesture
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.reader.ReaderText.Chapter
import com.byteflipper.everbook.domain.reader.ReaderTextAlignment
import com.byteflipper.everbook.domain.util.HorizontalAlignment
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.ui.reader.ReaderBookTranslationState
import com.byteflipper.everbook.ui.reader.ReaderEvent
import com.byteflipper.everbook.ui.reader.ReaderTranslationState
import com.byteflipper.everbook.ui.settings.SettingsEvent
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.first
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun ReaderScaffold(
    isAutoScrolling: Boolean,
    autoScrollSpeed: Float,
    isAutoScrollPaused: Boolean,
    autoScrollChipAlignment: String,
    autoScrollChipOpacity: Int,
    autoScrollChipOpacityEnabled: Boolean,
    autoScrollChipPlayPause: Boolean,
    onSetAutoScrolling: (ReaderEvent.OnSetAutoScrolling) -> Unit,
    onSetAutoScrollPaused: (ReaderEvent.OnSetAutoScrollPaused) -> Unit,
    onChangeAutoScrollSpeed: (Float) -> Unit,
    ttsPlayer: TtsPlayerUiState = TtsPlayerUiState(),
    ttsActions: TtsPlayerActions = TtsPlayerActions(),
    book: Book,
    text: List<ReaderText>,
    displayContent: ReaderDisplayContent,
    highlightsByParagraph: Map<Int, List<Bookmark>>,
    focusedBookmarkId: Int?,
    onAnnotationTextLayout: (bookmarkId: Int, topOffsetPx: Float) -> Unit,
    listState: LazyListState,
    currentChapter: Chapter?,
    translation: ReaderTranslationState,
    bookTranslation: ReaderBookTranslationState,
    nestedScrollConnection: NestedScrollConnection,
    fastColorPresetChange: Boolean,
    perceptionExpander: Boolean,
    perceptionExpanderPadding: Dp,
    perceptionExpanderThickness: Dp,
    currentChapterProgress: Float,
    isLoading: Boolean,
    isParsing: Boolean,
    checkpoint: Checkpoint,
    showMenu: Boolean,
    lockMenu: Boolean,
    contentPadding: PaddingValues,
    verticalPadding: Dp,
    horizontalGesture: ReaderHorizontalGesture,
    horizontalGestureScroll: Float,
    horizontalGestureSensitivity: Dp,
    horizontalGestureAlphaAnim: Boolean,
    horizontalGesturePullAnim: Boolean,
    highlightedReading: Boolean,
    highlightedReadingThickness: FontWeight,
    progress: String,
    progressBar: Boolean,
    progressBarPadding: Dp,
    progressBarAlignment: HorizontalAlignment,
    progressBarFontSize: TextUnit,
    paragraphHeight: Dp,
    sidePadding: Dp,
    bottomBarPadding: Dp,
    backgroundColor: Color,
    fontColor: Color,
    images: Boolean,
    imagesCornersRoundness: Dp,
    imagesAlignment: HorizontalAlignment,
    imagesWidth: Float,
    imagesColorEffects: ColorFilter?,
    fontFamily: FontWithName,
    lineHeight: TextUnit,
    fontThickness: ReaderFontThickness,
    fontStyle: FontStyle,
    chapterTitleAlignment: ReaderTextAlignment,
    textAlignment: ReaderTextAlignment,
    horizontalAlignment: Alignment.Horizontal,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    paragraphIndentation: TextUnit,
    doubleClickTranslation: Boolean,
    translationProviderMode: String,
    translationSourceLanguage: String,
    translationTargetLanguage: String,
    translationWifiOnly: Boolean,
    fullscreenMode: Boolean,
    customScreenBrightness: Boolean,
    screenBrightness: Float,
    changeScreenBrightness: (Float) -> Unit,
    createInlineContentView: ReaderInlineViewFactory,
    selectPreviousPreset: (SettingsEvent.OnSelectPreviousPreset) -> Unit,
    selectNextPreset: (SettingsEvent.OnSelectNextPreset) -> Unit,
    menuVisibility: (ReaderEvent.OnMenuVisibility) -> Unit,
    leave: (ReaderEvent.OnLeave) -> Unit,
    restoreCheckpoint: (ReaderEvent.OnRestoreCheckpoint) -> Unit,
    scroll: (ReaderEvent.OnScroll) -> Unit,
    changeProgress: (ReaderEvent.OnChangeProgress) -> Unit,
    openShareApp: (ReaderEvent.OnOpenShareApp) -> Unit,
    openWebBrowser: (ReaderEvent.OnOpenWebBrowser) -> Unit,
    openTranslator: (ReaderEvent.OnOpenTranslator) -> Unit,
    translateText: (ReaderEvent.OnTranslateText) -> Unit,
    openExternalTranslator: (ReaderEvent.OnOpenExternalTranslator) -> Unit,
    dismissTranslation: (ReaderEvent.OnDismissTranslation) -> Unit,
    toggleTranslationOriginal: (ReaderEvent.OnToggleTranslationOriginal) -> Unit,
    openDictionary: (ReaderEvent.OnOpenDictionary) -> Unit,
    createBookmark: (ReaderEvent.OnCreateBookmark) -> Unit,
    createHighlight: (ReaderEvent.OnCreateHighlight) -> Unit,
    showHighlightPalette: (ReaderEvent.OnShowHighlightPalette) -> Unit,
    highlightColors: List<Int>,
    showPaletteEditor: (ReaderEvent.OnShowHighlightPaletteEditor) -> Unit,
    requestAnnotationEditor: (ReaderEvent.OnRequestAnnotationEditor) -> Unit,
    editAnnotation: (ReaderEvent.OnEditAnnotation) -> Unit,
    showPdfReadingModeBottomSheet: (ReaderEvent.OnShowPdfReadingModeBottomSheet) -> Unit,
    showBookTranslationBottomSheet: (ReaderEvent.OnShowBookTranslationBottomSheet) -> Unit,
    showSettingsBottomSheet: (ReaderEvent.OnShowSettingsBottomSheet) -> Unit,
    showChaptersDrawer: (ReaderEvent.OnShowChaptersDrawer) -> Unit,
    showBookmarksDrawer: (ReaderEvent.OnShowBookmarksDrawer) -> Unit,
    showTranslatedBook: (ReaderEvent.OnShowTranslatedBook) -> Unit,
    showOriginalBook: (ReaderEvent.OnShowOriginalBook) -> Unit,
    changePdfReadingMode: (ReaderEvent.OnChangePdfReadingMode) -> Unit,
    openAudio: (() -> Unit)? = null,
    navigateToBookInfo: (changePath: Boolean) -> Unit,
    navigateBack: () -> Unit
) {
    with(ttsPlayer) { with(ttsActions) {
    var isDetachedTranslationStatusDismissed by rememberSaveable(book.id) {
        mutableStateOf(false)
    }
    LaunchedEffect(
        bookTranslation.currentTranslation?.id,
        bookTranslation.currentTranslation?.status,
        bookTranslation.displayMode,
        bookTranslation.isStarting,
        bookTranslation.isApplyingTranslation
    ) {
        isDetachedTranslationStatusDismissed = false
    }

    val openBookTranslationPanel = {
        showBookTranslationBottomSheet(ReaderEvent.OnShowBookTranslationBottomSheet)
    }

    var showFullscreenTtsPlayer by rememberSaveable(book.id) { mutableStateOf(false) }
    val showMiniTtsPlayer = ttsSessionActive && !showFullscreenTtsPlayer
    val showReaderBars = showMenu && !isAutoScrolling && !showFullscreenTtsPlayer
    val density = LocalDensity.current
    val playerSafeInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    val playerSafeBottom = playerSafeInsets.asPaddingValues().calculateBottomPadding()
    var topBarHeightPx by remember(book.id) { mutableIntStateOf(0) }
    val topBarHeight = with(density) { topBarHeightPx.toDp() }
    var bottomPanelHeightPx by remember(book.id) { mutableIntStateOf(0) }
    val bottomPanelHeight = with(density) { bottomPanelHeightPx.toDp() }
    val floatingBottomBaseline = maxOf(playerSafeBottom + 10.dp, 16.dp) + bottomBarPadding
    val ttsCollapsedBottom = maxOf(bottomPanelHeight + 4.dp, floatingBottomBaseline)
    var miniPlayerHeightPx by remember(book.id) { mutableIntStateOf(0) }
    val miniPlayerHeight by animateDpAsState(
        targetValue = if (showMiniTtsPlayer) {
            with(density) { miniPlayerHeightPx.toDp() }
        } else {
            0.dp
        },
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "tts_mini_reader_space"
    )
    var autoScrollPanelHeightPx by remember(book.id) { mutableIntStateOf(0) }
    val autoScrollPanelHeight = if (isAutoScrolling) {
        with(density) { autoScrollPanelHeightPx.toDp() }
    } else {
        0.dp
    }
    val autoScrollBottom = if (miniPlayerHeight > 0.dp) {
        ttsCollapsedBottom + miniPlayerHeight + 8.dp
    } else {
        floatingBottomBaseline
    }
    val showDetachedTranslationProgress =
        !showMenu &&
            !isAutoScrolling &&
            !showFullscreenTtsPlayer &&
            !isDetachedTranslationStatusDismissed &&
            bookTranslation.shouldShowDetachedTranslationProgress
    val detachedTranslationBottom = if (miniPlayerHeight > 0.dp) {
        ttsCollapsedBottom + miniPlayerHeight + 4.dp
    } else {
        floatingBottomBaseline
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { topBarHeightPx = it.height }
            ) {
                AnimatedVisibility(
                    visible = showReaderBars,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut()
                ) {
                    ReaderTopBar(
                        openAudio = openAudio,
                        book = book,
                        currentChapter = currentChapter,
                        fastColorPresetChange = fastColorPresetChange,
                        currentChapterProgress = currentChapterProgress,
                        isLoading = isLoading,
                        lockMenu = lockMenu,
                        leave = leave,
                        selectPreviousPreset = selectPreviousPreset,
                        selectNextPreset = selectNextPreset,
                        showBookmarksDrawer = showBookmarksDrawer,
                        showPdfReadingModeBottomSheet = showPdfReadingModeBottomSheet,
                        navigateBack = navigateBack,
                        navigateToBookInfo = navigateToBookInfo
                    )
                }
            }
        },
        bottomBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { bottomPanelHeightPx = it.height }
            ) {
                AnimatedVisibility(
                    modifier = Modifier.fillMaxWidth(),
                    visible = showReaderBars,
                    enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                ) {
                    ReaderBottomBar(
                        menuVisibility = menuVisibility,
                        fullscreenMode = fullscreenMode,
                        book = book,
                        hasChapters = currentChapter != null,
                        progress = progress,
                        text = text,
                        listState = listState,
                        displayContent = displayContent,
                        lockMenu = lockMenu,
                        isParsing = isParsing,
                        bookTranslation = bookTranslation,
                        checkpoint = checkpoint,
                        bottomBarPadding = bottomBarPadding,
                        restoreCheckpoint = restoreCheckpoint,
                        scroll = scroll,
                        changeProgress = changeProgress,
                        showChaptersDrawer = showChaptersDrawer,
                        onSetAutoScrolling = onSetAutoScrolling,
                        showBookTranslationBottomSheet = showBookTranslationBottomSheet,
                        showOriginalBook = showOriginalBook,
                        showTranslatedBook = showTranslatedBook,
                        showSettingsBottomSheet = showSettingsBottomSheet,
                        ttsEnabled = ttsEnabled,
                        ttsPlaying = ttsPlaying,
                        ttsLoading = ttsLoading,
                        ttsSessionActive = ttsSessionActive,
                        onTtsStop = onTtsStop,
                        onTtsPlay = {
                            showFullscreenTtsPlayer = true
                            if (!ttsPlaying && !ttsLoading) {
                                onTtsPlay()
                            }
                        }
                    )
                }
            }
        }
    ) {
        val activeTextIndex = pendingTtsScrollIndex ?: ttsHighlightIndex
        val lineCenter = remember(book.id, ttsHighlightIndex, density, ttsCharStart == null) {
            mutableStateOf<Float?>(null)
        }
        val reportLine = remember(lineCenter) { { center: Float -> lineCenter.value = center } }
        val currentChar by rememberUpdatedState(ttsCharStart ?: 0)

        val activeRow = activeTextIndex?.takeIf { it in text.indices }
            ?.let { displayContent.textIndexToDisplayIndex(it) }
        LaunchedEffect(pendingTtsScrollIndex, activeTextIndex, activeRow, lineCenter, paragraphHeight,
            ttsAutoScroll, ttsSessionActive, listState
        ) {
            val explicitTarget = pendingTtsScrollIndex
            val targetTextIndex = explicitTarget ?: ttsHighlightIndex ?: return@LaunchedEffect
            if (!ttsAutoScroll) {
                if (explicitTarget != null) {
                    onTtsScrollHandled()
                }
                return@LaunchedEffect
            }

            if (!ttsSessionActive) return@LaunchedEffect
            val displayIndex = activeRow ?: return@LaunchedEffect
            if (explicitTarget == null && listState.isScrollInProgress) return@LaunchedEffect
            snapshotFlow {
                !listState.isScrollInProgress && listState.layoutInfo.totalItemsCount > displayIndex
            }.first { it }
            val layoutInfo = listState.layoutInfo
            val viewportStart = layoutInfo.viewportStartOffset
            val viewportEnd = layoutInfo.viewportEndOffset
            val viewportHeight = (viewportEnd - viewportStart).coerceAtLeast(1)

            if (layoutInfo.visibleItemsInfo.none { it.index == displayIndex }) {
                listState.animateScrollToItem(
                    index = displayIndex,
                    scrollOffset = -(viewportHeight * 0.36f).toInt()
                )
            }

            val spacing = if (displayIndex == 0) 0f else with(density) { paragraphHeight.toPx() }
            val paragraph = text.getOrNull(targetTextIndex) as? ReaderText.Text
            // Collect sequentially so new word timings cannot cancel a running scroll.
            var handled = false
            snapshotFlow {
                val center = lineCenter.value.takeIf { targetTextIndex == ttsHighlightIndex }
                center to if (center == null) currentChar / 140 else 0
            }.collect { (center, _) ->
                if (listState.isScrollInProgress) return@collect
                val layout = listState.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == displayIndex }
                if (item != null) {
                    val height = (layout.viewportEndOffset - layout.viewportStartOffset).coerceAtLeast(1).toFloat()
                    val fraction = if (targetTextIndex == ttsHighlightIndex && paragraph != null) {
                        currentChar.toFloat() / paragraph.line.length.coerceAtLeast(1)
                    } else 0f
                    val focus = spokenFocusOffset(item.size, height, center?.plus(spacing), fraction)
                    val delta = item.offset + focus - (layout.viewportStartOffset + height * 0.38f)
                    if (abs(delta) > height * 0.07f) {
                        listState.animateScrollBy(
                            value = delta,
                            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                        )
                    }
                }
                if (explicitTarget != null && !handled) {
                    handled = true
                    onTtsScrollHandled()
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            val ttsHighlightCharRange = remember(ttsHighlightIndex, ttsCharStart, ttsCharEnd) {
                if (
                    ttsHighlightIndex != null &&
                    ttsCharStart != null &&
                    ttsCharEnd != null &&
                    ttsCharEnd > ttsCharStart
                ) {
                    ttsCharStart until ttsCharEnd
                } else {
                    null
                }
            }
            CompositionLocalProvider(
                LocalTtsLineCenter provides reportLine,
                LocalTtsHighlightReaderIndex provides ttsHighlightIndex,
                LocalTtsHighlightCharRange provides ttsHighlightCharRange,
                LocalTtsOnSeekToReaderIndex provides (onTtsSeekToReaderIndex.takeIf { ttsSessionActive })
            ) {
                val showBottomProgressBar =
                    !showMenu &&
                        !isAutoScrolling &&
                        progressBar &&
                        miniPlayerHeight <= 0.dp &&
                        !showDetachedTranslationProgress
                ReaderLayout(
                    isAutoScrolling = isAutoScrolling,
                    autoScrollSpeed = autoScrollSpeed,
                    isAutoScrollPaused = isAutoScrollPaused,
                    onSetAutoScrolling = onSetAutoScrolling,
                    displayContent = displayContent,
                    highlightsByParagraph = highlightsByParagraph,
                    focusedBookmarkId = focusedBookmarkId,
                    onAnnotationTextLayout = onAnnotationTextLayout,
                    editAnnotation = editAnnotation,
                    listState = listState,
                    contentPadding = contentPadding,
                    verticalPadding = verticalPadding,
                    extraBottomContentPadding = when {
                        miniPlayerHeight > 0.dp -> floatingBottomBaseline + miniPlayerHeight
                        showBottomProgressBar -> progressBarPadding * 2 + 24.dp
                        else -> 0.dp
                    },
                    horizontalGesture = horizontalGesture,
                    horizontalGestureScroll = horizontalGestureScroll,
                    horizontalGestureSensitivity = horizontalGestureSensitivity,
                    horizontalGestureAlphaAnim = horizontalGestureAlphaAnim,
                    horizontalGesturePullAnim = horizontalGesturePullAnim,
                    highlightedReading = highlightedReading,
                    highlightedReadingThickness = highlightedReadingThickness,
                    translation = translation,
                    paragraphHeight = paragraphHeight,
                    sidePadding = sidePadding,
                    backgroundColor = backgroundColor,
                    fontColor = fontColor,
                    images = images,
                    imagesCornersRoundness = imagesCornersRoundness,
                    imagesAlignment = imagesAlignment,
                    imagesWidth = imagesWidth,
                    imagesColorEffects = imagesColorEffects,
                    fontFamily = fontFamily,
                    lineHeight = lineHeight,
                    fontThickness = fontThickness,
                    fontStyle = fontStyle,
                    chapterTitleAlignment = chapterTitleAlignment,
                    textAlignment = textAlignment,
                    horizontalAlignment = horizontalAlignment,
                    fontSize = fontSize,
                    letterSpacing = letterSpacing,
                    paragraphIndentation = paragraphIndentation,
                    doubleClickTranslation = doubleClickTranslation,
                    translationProviderMode = translationProviderMode,
                    translationSourceLanguage = translationSourceLanguage,
                    translationTargetLanguage = translationTargetLanguage,
                    translationWifiOnly = translationWifiOnly,
                    fullscreenMode = fullscreenMode,
                    isLoading = isLoading,
                    showMenu = showMenu,
                    createInlineContentView = createInlineContentView,
                    menuVisibility = menuVisibility,
                    openShareApp = openShareApp,
                    openWebBrowser = openWebBrowser,
                    openTranslator = openTranslator,
                    translateText = translateText,
                    openExternalTranslator = openExternalTranslator,
                    dismissTranslation = dismissTranslation,
                    toggleTranslationOriginal = toggleTranslationOriginal,
                    openDictionary = openDictionary,
                    annotationActionsEnabled = !bookTranslation.isTranslatedBookVisible,
                    isTranslatedBookVisible = bookTranslation.isTranslatedBookVisible,
                    isApplyingBookTranslation = bookTranslation.isApplyingTranslation,
                    createBookmark = createBookmark,
                    createHighlight = createHighlight,
                    showHighlightPalette = showHighlightPalette,
                    highlightColors = highlightColors,
                    showPaletteEditor = showPaletteEditor,
                    requestAnnotationEditor = requestAnnotationEditor
                )
            }

            ReaderPerceptionExpander(
                perceptionExpander = perceptionExpander,
                perceptionExpanderPadding = perceptionExpanderPadding,
                perceptionExpanderThickness = perceptionExpanderThickness,
                perceptionExpanderColor = fontColor
            )

            val activeBottomChromeHeight = when {
                isAutoScrolling && autoScrollPanelHeight > 0.dp ->
                    autoScrollBottom + autoScrollPanelHeight
                showDetachedTranslationProgress -> detachedTranslationBottom + 46.dp
                miniPlayerHeight > 0.dp -> ttsCollapsedBottom + miniPlayerHeight
                showReaderBars -> bottomPanelHeight
                else -> 0.dp
            }
            ReaderTopEdgeScrim(
                scrimColor = backgroundColor,
                topBarHeight = topBarHeight,
                showTopBar = showReaderBars
            )
            ReaderBottomEdgeScrim(
                scrimColor = backgroundColor,
                bottomChromeHeight = activeBottomChromeHeight
            )

            AnimatedVisibility(
                visible = !showMenu &&
                    !isAutoScrolling &&
                    progressBar &&
                    miniPlayerHeight <= 0.dp &&
                    !showDetachedTranslationProgress,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(playerSafeInsets.only(WindowInsetsSides.Horizontal))
                    .padding(bottom = contentPadding.calculateBottomPadding() + verticalPadding)
            ) {
                ReaderProgressBar(
                    progress = progress,
                    progressBarPadding = progressBarPadding,
                    progressBarAlignment = progressBarAlignment,
                    progressBarFontSize = progressBarFontSize,
                    fontColor = fontColor,
                    sidePadding = sidePadding
                )
            }

            ReaderBrightnessGesture(
                enabled = customScreenBrightness && !isLoading && !showMenu,
                brightness = screenBrightness,
                onBrightnessChange = changeScreenBrightness
            )

            if (isLoading && text.isEmpty()) {
                ReaderLoadingPlaceholder()
            }

            val autoScrollSlideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            AnimatedVisibility(
                visible = isAutoScrolling && !showFullscreenTtsPlayer,
                enter = fadeIn() + slideInVertically(animationSpec = autoScrollSlideSpec) { it },
                exit = fadeOut() + slideOutVertically(animationSpec = autoScrollSlideSpec) { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = (autoScrollBottom - AutoScrollPanelShadowPadding).coerceAtLeast(0.dp))
            ) {
                ReaderAutoScrollPanel(
                    bookId = book.id,
                    isAutoScrolling = isAutoScrolling,
                    autoScrollSpeed = autoScrollSpeed,
                    isAutoScrollPaused = isAutoScrollPaused,
                    autoScrollChipAlignment = autoScrollChipAlignment,
                    autoScrollChipOpacityEnabled = autoScrollChipOpacityEnabled,
                    autoScrollChipOpacity = autoScrollChipOpacity,
                    autoScrollChipPlayPause = autoScrollChipPlayPause,
                    onChangeAutoScrollSpeed = onChangeAutoScrollSpeed,
                    onToggleAutoScrollPaused = {
                        onSetAutoScrollPaused(ReaderEvent.OnSetAutoScrollPaused(!isAutoScrollPaused))
                    },
                    onStopAutoScrolling = {
                        onSetAutoScrolling(ReaderEvent.OnSetAutoScrolling(false))
                    },
                    onHeightChanged = { autoScrollPanelHeightPx = it }
                )
            }

            LaunchedEffect(ttsSessionActive) {
                if (!ttsSessionActive) {
                    showFullscreenTtsPlayer = false
                }
            }
        }
    }

        val pillSlideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

        AnimatedVisibility(
            visible = showDetachedTranslationProgress,
            enter = slideInVertically(animationSpec = pillSlideSpec) { it } + fadeIn(),
            exit = slideOutVertically(animationSpec = pillSlideSpec) { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(playerSafeInsets.only(WindowInsetsSides.Horizontal))
                .padding(bottom = detachedTranslationBottom)
        ) {
            ReaderDetachedTranslationProgressPill(
                state = bookTranslation,
                dismissStatusBar = {
                    isDetachedTranslationStatusDismissed = true
                },
                openBookTranslationPanel = openBookTranslationPanel
            )
        }

        ReaderTtsPlayerTransition(
            bookId = book.id,
            sessionActive = ttsSessionActive,
            expanded = showFullscreenTtsPlayer,
            collapsedBottom = ttsCollapsedBottom,
            floatingCollapsed = true,
            collapsedMaxWidth = ReaderFloatingChromeDefaults.MaxDockWidth,
            onExpandedChange = { showFullscreenTtsPlayer = it },
            miniPlayerModifier = Modifier.onSizeChanged { miniPlayerHeightPx = it.height },
            miniPlayer = { expandPlayer ->
                ReaderTtsMiniPlayer(
                    bookTitle = book.title,
                    author = book.author.asString(),
                    coverUri = book.coverImage,
                    isAudiobook = false,
                    playing = ttsPlaying,
                    loading = ttsLoading,
                    currentPositionMs = ttsCurrentPositionMs,
                    totalDurationMs = ttsTotalDurationMs,
                    onExpand = expandPlayer,
                    onPlay = onTtsPlay,
                    onPause = onTtsPause,
                    onStop = onTtsStop
                )
            },
            fullscreenPlayer = { collapsePlayer ->
                ReaderTtsFullscreenPlayer(
                    book = book,
                    text = text,
                    player = ttsPlayer,
                    actions = ttsActions,
                    onCollapse = collapsePlayer,
                    onOpenChapters = {
                        showFullscreenTtsPlayer = false
                        showChaptersDrawer(ReaderEvent.OnShowChaptersDrawer)
                    }
                )
            }
        )
    }
    } }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReaderDetachedTranslationProgressPill(
    state: ReaderBookTranslationState,
    dismissStatusBar: () -> Unit,
    openBookTranslationPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusText = state.resolveTranslationStatusText()
    val showSpinner = state.isStarting || state.isApplyingTranslation || state.runningTranslation != null
    val progress = state.resolveTranslationProgress()
    val pillEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val animatedProgress by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = pillEffectsSpec,
        label = "DetachedTranslationProgress"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "DetachedTranslationScale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = ReaderFloatingChromeDefaults.MaxDockWidth)
                .height(42.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
            shape = CircleShape,
            color = ReaderFloatingChromeDefaults.containerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = ReaderFloatingChromeDefaults.TonalElevation,
            shadowElevation = ReaderFloatingChromeDefaults.ShadowElevation,
            border = ReaderFloatingChromeDefaults.borderStroke()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        role = Role.Button,
                        onClick = openBookTranslationPanel
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (progress != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(animatedProgress)
                            .height(3.dp)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 42.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (showSpinner) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            painter = if (state.rateLimitedTranslation != null) {
                                painterResource(R.drawable.ic_warning_rounded_24px)
                            } else {
                                painterResource(R.drawable.ic_translate_rounded_24px)
                            },
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    AnimatedContent(
                        targetState = statusText,
                        transitionSpec = {
                            fadeIn(pillEffectsSpec) togetherWith fadeOut(pillEffectsSpec)
                        },
                        label = "DetachedTranslationStatusText"
                    ) { text ->
                        StyledText(
                            text = text,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 3.dp)
                        .size(34.dp),
                    onClick = dismissStatusBar
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_rounded_24px),
                        contentDescription = stringResource(id = R.string.close),
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
