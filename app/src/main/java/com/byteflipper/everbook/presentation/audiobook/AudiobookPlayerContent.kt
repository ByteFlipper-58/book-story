/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.presentation.reader.FullscreenExpressiveWavyScrubber
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerEvent
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudiobookPlayerContent(
    state: AudiobookPlayerState,
    onEvent: (AudiobookPlayerEvent) -> Unit,
    tools: com.byteflipper.everbook.ui.audiobook.AudioToolsState,
    onTool: (com.byteflipper.everbook.ui.audiobook.AudioToolAction) -> Unit,
    onRead: (Int) -> Unit,
    onManage: (com.byteflipper.everbook.ui.audiobook.AudioFileAction) -> Unit,
    onChangeSteps: (backSeconds: Int, forwardSeconds: Int) -> Unit,
    onNavigateToBookInfo: () -> Unit,
    onNavigateBack: () -> Unit,
    embeddedInDraggableSheet: Boolean = false
) {
    val context = LocalContext.current
    var filesOpen by rememberSaveable(state.book.id) { mutableStateOf(false) }
    if (filesOpen) {
        AudioFilesDialog(state, tools, onManage, onTool, onRead) { filesOpen = false }
    }
    val haptic = LocalHapticFeedback.current

    var centerMode by rememberSaveable(state.book.id) { mutableStateOf(AudiobookCenterMode.COVER) }
    var chapterScope by rememberSaveable(state.book.id) { mutableStateOf(false) }
    val showChaptersTab = state.chapters.size > 1

    LaunchedEffect(showChaptersTab) {
        if (!showChaptersTab && centerMode == AudiobookCenterMode.CHAPTERS) {
            centerMode = AudiobookCenterMode.COVER
        }
    }

    BackHandler(enabled = embeddedInDraggableSheet && centerMode == AudiobookCenterMode.COVER) {
        onNavigateBack()
    }
    BackHandler(enabled = centerMode != AudiobookCenterMode.COVER) {
        centerMode = AudiobookCenterMode.COVER
    }

    val author = state.book.author.asString()
    val speedLabel = AudiobookTimeline.formatSpeed(state.speed)
    val timerLabel = when (state.sleepTimerMode) {
        TtsSleepTimerMode.OFF -> ""
        TtsSleepTimerMode.END_OF_CHAPTER -> stringResource(R.string.tts_sleep_timer_chapter_short)
        TtsSleepTimerMode.MINUTES -> String.format(
            Locale.US,
            "%d:%02d",
            (state.sleepTimerRemainingSeconds / 60).coerceAtLeast(0),
            (state.sleepTimerRemainingSeconds % 60).coerceAtLeast(0)
        )
    }

    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val safeTop = safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    CoverArtPlayerTheme(coverUri = state.book.coverImage) { coverPalette ->
        if (state.showBookmarkDialog) {
            AudiobookBookmarkNoteDialog(
                editingBookmark = state.editingBookmark,
                currentPositionMs = state.bookPositionMs,
                onSave = { note -> onEvent(AudiobookPlayerEvent.OnSaveBookmarkNote(note)) },
                onDismiss = { onEvent(AudiobookPlayerEvent.OnDismissBookmarkDialog) }
            )
        }

        if (state.showSleepTimerSheet) {
            PlayerSleepTimerBottomSheet(
                currentMode = state.sleepTimerMode,
                currentMinutes = state.sleepTimerMinutes,
                currentRemainingSeconds = state.sleepTimerRemainingSeconds,
                initialFinishChapter = state.sleepTimerFinishChapter,
                initialFadeOut = state.sleepTimerFadeOut,
                initialShakeToExtend = state.sleepTimerShakeToExtend,
                hasMultipleChapters = state.chapters.size > 1,
                onStart = { minutes, finishChapter, fadeOut, shakeToExtend ->
                    onEvent(
                        AudiobookPlayerEvent.OnStartSleepTimer(
                            minutes = minutes,
                            finishCurrentChapter = finishChapter,
                            fadeOut = fadeOut,
                            shakeToExtend = shakeToExtend
                        )
                    )
                },
                onCancelActiveTimer = {
                    onEvent(AudiobookPlayerEvent.OnCancelSleepTimer)
                },
                onDismiss = {
                    onEvent(AudiobookPlayerEvent.OnDismissSleepTimerSheet)
                }
            )
        }

        if (state.showSpeedPitchSheet) {
            PlayerSpeedPitchBottomSheet(
                speed = state.speed,
                pitchSemitones = state.pitchSemitones,
                linkPitchToSpeed = state.linkPitchToSpeed,
                onChangeSpeed = { rate -> onEvent(AudiobookPlayerEvent.OnChangeSpeed(rate)) },
                onChangePitchSemitones = { st -> onEvent(AudiobookPlayerEvent.OnChangePitchSemitones(st)) },
                onToggleLinkPitchToSpeed = { linked -> onEvent(AudiobookPlayerEvent.OnToggleLinkPitchToSpeed(linked)) },
                onReset = { onEvent(AudiobookPlayerEvent.OnResetSpeedAndPitch) },
                onDismiss = { onEvent(AudiobookPlayerEvent.OnDismissSpeedPitchSheet) }
            )
        }

        if (state.showAudioFxSheet) {
            PlayerAudioFxBottomSheet(
                skipSilence = state.skipSilence,
                boostDb = state.boostDb,
                onToggleSkipSilence = { enabled -> onEvent(AudiobookPlayerEvent.OnToggleSkipSilence(enabled)) },
                onChangeBoostDb = { db -> onEvent(AudiobookPlayerEvent.OnChangeBoostDb(db)) },
                onReset = { onEvent(AudiobookPlayerEvent.OnResetAudioFx) },
                onDismiss = { onEvent(AudiobookPlayerEvent.OnDismissAudioFxSheet) }
            )
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                CoverAmbientBackdrop(
                    palette = coverPalette,
                    isPlaying = state.isPlaying
                )

                if (state.isLoadingBook) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val landscape = maxWidth >= 560.dp && maxWidth > maxHeight
                        val compactLandscape = landscape && maxHeight < 500.dp
                        val compactHeight = maxHeight < 660.dp
                        val compactWidth = maxWidth < 360.dp || (landscape && maxWidth < 700.dp)
                        val landscapeHorizontal = if (maxWidth >= 840.dp) 28.dp else 18.dp
                        val horizontal = when {
                            maxWidth >= 840.dp -> 28.dp
                            compactWidth -> 14.dp
                            else -> 20.dp
                        }
                        val canToggleScope = state.chapters.size > 1 && state.chapterDurationMs > 0L
                        val effectiveChapterScope = chapterScope && canToggleScope
                        val coverGesture = if (!embeddedInDraggableSheet && centerMode == AudiobookCenterMode.COVER) {
                            Modifier.playerSwipe(expand = false, onSwipe = onNavigateBack)
                        } else Modifier
                        val headerGesture = if (embeddedInDraggableSheet) Modifier
                        else Modifier.playerSwipe(expand = false, onSwipe = onNavigateBack)

                        val stage: @Composable (Dp?) -> Unit = { coverSide ->
                            AudiobookCenterStage(
                                centerMode = centerMode,
                                book = state.book,
                                playing = state.isPlaying,
                                chapters = state.chapters,
                                currentChapterIndex = state.currentChapterIndex,
                                bookmarks = state.bookmarks,
                                compactHeight = compactHeight,
                                landscape = landscape,
                                explicitCoverSide = coverSide,
                                onSelectMode = { centerMode = it },
                                onSelectChapter = { idx -> onEvent(AudiobookPlayerEvent.OnSelectChapter(idx)) },
                                onJumpToBookmark = { bm -> onEvent(AudiobookPlayerEvent.OnJumpToBookmark(bm)) },
                                onEditBookmark = { bm -> onEvent(AudiobookPlayerEvent.OnEditBookmark(bm)) },
                                onDeleteBookmark = { id -> onEvent(AudiobookPlayerEvent.OnDeleteBookmark(id)) }
                            )
                        }

                        val deck: @Composable (Boolean) -> Unit = { compact ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                state.errorMessage?.let { err ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                if (state.totalDurationMs > 0L) {
                                    FullscreenExpressiveWavyScrubber(
                                        ttsPlaying = state.isPlaying,
                                        currentPositionMs = state.bookPositionMs,
                                        totalDurationMs = state.totalDurationMs,
                                        chapterStartPositionMs = state.chapterStartMs,
                                        chapterDurationMs = state.chapterDurationMs,
                                        scopeChapter = effectiveChapterScope,
                                        compactWidth = compactWidth,
                                        onSeekToBookPositionMs = { pos ->
                                            onEvent(AudiobookPlayerEvent.OnSeekToBookPositionMs(pos))
                                        },
                                        canToggleScope = canToggleScope,
                                        onToggleScope = { chapterScope = !chapterScope }
                                    )
                                }

                                AudiobookTransportControls(
                                    backSeconds = tools.back,
                                    forwardSeconds = tools.forward,
                                    playing = state.isPlaying,
                                    loading = state.isLoading,
                                    hasMultipleChapters = state.chapters.size > 1,
                                    compactWidth = compactWidth,
                                    compactHeight = compact,
                                    onTogglePlayPause = {
                                        onEvent(AudiobookPlayerEvent.OnTogglePlayPause)
                                    },
                                    onSeekBack = {
                                        onEvent(AudiobookPlayerEvent.OnSeekBy(-tools.back * 1000L))
                                    },
                                    onSeekForward = {
                                        onEvent(AudiobookPlayerEvent.OnSeekBy(tools.forward * 1000L))
                                    },
                                    onChangeSeekSteps = onChangeSteps,
                                    onPreviousChapter = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onEvent(AudiobookPlayerEvent.OnSkipChapter(-1))
                                    },
                                    onNextChapter = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onEvent(AudiobookPlayerEvent.OnSkipChapter(1))
                                    }
                                )
                            }
                        }

                        val bottomDock: @Composable (Boolean) -> Unit = { compact ->
                            AudiobookBottomUtilityDock(
                                speedLabel = speedLabel,
                                speed = state.speed,
                                pitchSemitones = state.pitchSemitones,
                                linkPitchToSpeed = state.linkPitchToSpeed,
                                hasAudioFxActive = state.hasAudioFxActive,
                                sleepTimerMode = state.sleepTimerMode,
                                sleepTimerLabel = timerLabel,
                                bookPositionMs = state.bookPositionMs,
                                compact = compact,
                                onOpenSpeedPitchSheet = {
                                    onEvent(AudiobookPlayerEvent.OnOpenSpeedPitchSheet)
                                },
                                onOpenAudioFxSheet = {
                                    onEvent(AudiobookPlayerEvent.OnOpenAudioFxSheet)
                                },
                                onQuickBookmark = {
                                    onEvent(AudiobookPlayerEvent.OnQuickAddBookmark)
                                    context.getString(R.string.audiobook_bookmark_saved).showToast(context)
                                },
                                onBookmarkWithNote = {
                                    onEvent(AudiobookPlayerEvent.OnOpenAddBookmarkDialog)
                                },
                                onOpenSleepTimerSheet = {
                                    onEvent(AudiobookPlayerEvent.OnOpenSleepTimerSheet)
                                }
                            )
                        }

                        if (landscape) {
                            val targetLeftWeight = if (centerMode != AudiobookCenterMode.COVER && maxWidth >= 720.dp) {
                                0.48f
                            } else {
                                0.43f
                            }
                            val leftWeight by animateFloatAsState(
                                targetValue = targetLeftWeight,
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                label = "audiobook_landscape_left_weight"
                            )
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(safe),
                                contentAlignment = Alignment.Center
                            ) {
                                val availW = minOf(maxWidth, 1080.dp)
                                val availH = maxHeight
                                val vPad = if (compactLandscape) 8.dp else 18.dp
                                val colGap = if (compactLandscape) 24.dp else 36.dp
                                val switcherHeight = 36.dp
                                val switcherGap = if (compactLandscape) 8.dp else 12.dp
                                val innerW = (availW - landscapeHorizontal * 2 - colGap).coerceAtLeast(240.dp)
                                val baseLeftW = innerW * 0.43f
                                val stageAvailH = (availH - vPad * 2 - switcherHeight - switcherGap)
                                    .coerceAtLeast(160.dp)
                                val coverSide = minOf(
                                    baseLeftW * 0.94f,
                                    stageAvailH * 0.96f,
                                    340.dp
                                ).coerceAtLeast(140.dp)
                                val rightPaneH = maxOf(coverSide, 224.dp).coerceAtMost(stageAvailH)

                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 1080.dp)
                                        .fillMaxSize()
                                        .padding(horizontal = landscapeHorizontal, vertical = vPad),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    // Mode switcher centered directly above the cover art
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(colGap),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(leftWeight)
                                                .height(switcherHeight),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AudiobookModeSwitcher(
                                                centerMode = centerMode,
                                                showChaptersTab = showChaptersTab,
                                                onSelectCenterMode = { centerMode = it }
                                            )
                                        }
                                        Spacer(Modifier.weight(1f - leftWeight))
                                    }

                                    Spacer(Modifier.height(switcherGap))

                                    // Cover / list on left; right controls aligned strictly to cover top & bottom
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(stageAvailH),
                                        horizontalArrangement = Arrangement.spacedBy(colGap),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(leftWeight)
                                                .fillMaxHeight()
                                                .then(coverGesture),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            stage(coverSide)
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f - leftWeight)
                                                .height(rightPaneH),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth().then(headerGesture)) {
                                                AudiobookLandscapeHeader(
                                                    bookTitle = state.book.title,
                                                    authorText = author,
                                                    compact = compactLandscape || compactWidth,
                                                    onFiles = { filesOpen = true },
                                                    onOpenBookInfo = onNavigateToBookInfo
                                                )
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(
                                                    if (compactLandscape) 4.dp else 8.dp,
                                                    Alignment.Bottom
                                                ),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                bottomDock(compactLandscape || compactWidth)
                                                deck(compactLandscape || compactHeight)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 560.dp)
                                        .weight(1f)
                                        .windowInsetsPadding(safeTop)
                                        .padding(top = if (compactHeight) 4.dp else 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        Modifier
                                            .then(headerGesture)
                                            .padding(horizontal = horizontal)
                                    ) {
                                        AudiobookPlayerHeader(
                                            bookTitle = state.book.title,
                                            authorText = author,
                                            centerMode = centerMode,
                                            showChaptersTab = showChaptersTab,
                                            compact = compactHeight || compactWidth,
                                            onSelectCenterMode = { centerMode = it },
                                            onFiles = { filesOpen = true },
                                            onOpenBookInfo = onNavigateToBookInfo,
                                            onNavigateBack = onNavigateBack
                                        )
                                    }
                                    Spacer(Modifier.height(if (compactHeight) 4.dp else 8.dp))
                                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                        val deckMaxHeight = (maxHeight * 0.65f).coerceAtLeast(220.dp)
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .then(coverGesture)
                                                    .padding(horizontal = horizontal / 2f)
                                            ) {
                                                stage(null)
                                            }
                                            Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = horizontal)
                                                    .heightIn(max = deckMaxHeight)
                                                    .verticalScroll(rememberScrollState())
                                            ) {
                                                deck(compactHeight)
                                            }
                                            Spacer(Modifier.height(if (compactHeight) 16.dp else 22.dp))
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
                                        .padding(start = horizontal, end = horizontal, bottom = navigationBottom + 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    bottomDock(compactWidth || compactHeight)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
