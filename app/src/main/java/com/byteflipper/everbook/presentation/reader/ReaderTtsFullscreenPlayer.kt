package com.byteflipper.everbook.presentation.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookTimeline
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.presentation.audiobook.CoverAmbientBackdrop
import com.byteflipper.everbook.presentation.audiobook.CoverArtPlayerTheme
import com.byteflipper.everbook.presentation.audiobook.PlayerSleepTimerBottomSheet
import com.byteflipper.everbook.presentation.audiobook.PlayerSpeedPitchBottomSheet
import java.util.Locale

/** Layout and transient UI modes only; playback state and actions are supplied by the reader. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderTtsFullscreenPlayer(
    book: Book,
    text: List<ReaderText>,
    player: TtsPlayerUiState,
    actions: TtsPlayerActions,
    onCollapse: () -> Unit,
    onOpenChapters: () -> Unit
) {
    var centerMode by rememberSaveable(book.id) { mutableStateOf(FullscreenTtsCenterMode.COVER) }
    var chapterScope by rememberSaveable(book.id) { mutableStateOf(false) }
    var showSpeedPitchSheet by rememberSaveable(book.id) { mutableStateOf(false) }
    var showSleepTimerSheet by rememberSaveable(book.id) { mutableStateOf(false) }

    BackHandler(onBack = onCollapse)
    BackHandler(enabled = centerMode != FullscreenTtsCenterMode.COVER) {
        centerMode = FullscreenTtsCenterMode.COVER
    }

    val author = book.author.asString()
    val voice = player.ttsVoiceName.ifBlank { stringResource(R.string.tts_voice_default) }
    val speed = AudiobookTimeline.formatSpeed(player.ttsRate)
    val timer = when (player.ttsSleepTimerMode) {
        TtsSleepTimerMode.OFF -> ""
        TtsSleepTimerMode.END_OF_CHAPTER -> stringResource(R.string.tts_sleep_timer_chapter_short)
        TtsSleepTimerMode.MINUTES -> String.format(
            Locale.US,
            "%d:%02d",
            (player.ttsSleepTimerRemainingSeconds / 60).coerceAtLeast(0),
            (player.ttsSleepTimerRemainingSeconds % 60).coerceAtLeast(0)
        )
    }
    val hasMultipleChapters = player.ttsChapterCount > 1

    val haptic = LocalHapticFeedback.current
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val safeTop = safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    CoverArtPlayerTheme(coverUri = book.coverImage) { coverPalette ->
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } },
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(Modifier.fillMaxSize()) {
                    CoverAmbientBackdrop(
                        palette = coverPalette,
                        isPlaying = player.ttsPlaying
                    )
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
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
                        val canToggleScope = hasMultipleChapters && player.ttsChapterDurationMs > 0L
                        val effectiveChapterScope = chapterScope && canToggleScope

                        val stage: @Composable (Dp?) -> Unit = { coverSide ->
                            FullscreenCenterStage(
                                centerMode = centerMode,
                                book = book,
                                text = text,
                                player = player,
                                compactHeight = compactHeight,
                                landscape = landscape,
                                explicitCoverSide = coverSide,
                                onSwitchToLyrics = { centerMode = FullscreenTtsCenterMode.LYRICS },
                                onSeekToReaderIndex = actions.onTtsSeekToReaderIndex
                            )
                        }
                        val deck: @Composable (Boolean) -> Unit = { compact ->
                            FullscreenControlDeck(
                                player = player,
                                actions = actions.copy(onTtsSkipChapter = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actions.onTtsSkipChapter(it)
                                }),
                                timelineScopeChapter = effectiveChapterScope,
                                canToggleScope = canToggleScope,
                                compactHeight = compact,
                                compactWidth = compactWidth,
                                onToggleScope = { chapterScope = !chapterScope }
                            )
                        }
                        val bottomDock: @Composable (Boolean) -> Unit = { compact ->
                            FullscreenTtsBottomUtilityDock(
                                speedLabel = speed,
                                ttsRate = player.ttsRate,
                                pitchSemitones = player.ttsPitchSemitones,
                                linkPitchToSpeed = player.ttsLinkPitchToSpeed,
                                voiceLabel = voice,
                                sleepTimerMode = player.ttsSleepTimerMode,
                                sleepTimerLabel = timer,
                                compact = compact,
                                onOpenSpeedPitchSheet = { showSpeedPitchSheet = true },
                                onOpenVoiceSelection = actions.onTtsOpenVoiceSelection,
                                onOpenSleepTimerSheet = { showSleepTimerSheet = true }
                            )
                        }

                        if (landscape) {
                            val targetLeftWeight = if (centerMode == FullscreenTtsCenterMode.LYRICS && maxWidth >= 720.dp) {
                                0.48f
                            } else {
                                0.43f
                            }
                            val leftWeight by animateFloatAsState(
                                targetValue = targetLeftWeight,
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                label = "tts_landscape_left_weight"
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
                                            FullscreenModeSwitcher(
                                                centerMode = centerMode,
                                                onSelectCenterMode = { centerMode = it }
                                            )
                                        }
                                        Spacer(Modifier.weight(1f - leftWeight))
                                    }

                                    Spacer(Modifier.height(switcherGap))

                                    // Cover / lyrics on left; right controls aligned strictly to cover top & bottom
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
                                                .fillMaxHeight(),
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
                                            FullscreenLandscapeHeader(
                                                bookTitle = book.title,
                                                authorText = author,
                                                compact = compactLandscape || compactWidth,
                                                onOpenChapters = onOpenChapters
                                            )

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
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Column(
                                    Modifier.fillMaxWidth().widthIn(max = 560.dp)
                                        .weight(1f).windowInsetsPadding(safeTop)
                                        .padding(top = if (compactHeight) 4.dp else 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(Modifier.padding(horizontal = horizontal)) {
                                        FullscreenPlayerHeader(
                                            bookTitle = book.title,
                                            authorText = author,
                                            centerMode = centerMode,
                                            compact = compactHeight || compactWidth,
                                            onSelectCenterMode = { centerMode = it },
                                            onOpenChapters = onOpenChapters,
                                            onCollapse = onCollapse
                                        )
                                    }
                                    Spacer(Modifier.height(if (compactHeight) 4.dp else 8.dp))
                                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                        val deckMaxHeight = (maxHeight * 0.65f).coerceAtLeast(220.dp)
                                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = horizontal / 2f)) { stage(null) }
                                            Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
                                            Box(
                                                Modifier.fillMaxWidth().padding(horizontal = horizontal)
                                                    .heightIn(max = deckMaxHeight).verticalScroll(rememberScrollState())
                                            ) { deck(compactHeight) }
                                            Spacer(Modifier.height(if (compactHeight) 16.dp else 22.dp))
                                        }
                                    }
                                }
                                Box(
                                    Modifier.fillMaxWidth().windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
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

        if (showSleepTimerSheet) {
            PlayerSleepTimerBottomSheet(
                currentMode = player.ttsSleepTimerMode,
                currentMinutes = player.ttsSleepTimerMinutes.takeIf { it > 0 } ?: 30,
                currentRemainingSeconds = player.ttsSleepTimerRemainingSeconds,
                initialFinishChapter = player.ttsSleepTimerFinishChapter,
                initialFadeOut = player.ttsSleepTimerFadeOut,
                initialShakeToExtend = player.ttsSleepTimerShakeToExtend,
                hasMultipleChapters = hasMultipleChapters,
                onStart = { minutes, finishChapter, fadeOut, shakeToExtend ->
                    actions.onTtsStartSleepTimer(minutes, finishChapter, fadeOut, shakeToExtend)
                    showSleepTimerSheet = false
                },
                onCancelActiveTimer = {
                    actions.onTtsClearSleepTimer()
                    showSleepTimerSheet = false
                },
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        if (showSpeedPitchSheet) {
            PlayerSpeedPitchBottomSheet(
                speed = player.ttsRate,
                pitchSemitones = player.ttsPitchSemitones,
                linkPitchToSpeed = player.ttsLinkPitchToSpeed,
                minSpeed = 0.50f,
                maxSpeed = player.ttsMaxRate,
                onChangeSpeed = actions.onTtsChangeRate,
                onChangePitchSemitones = actions.onTtsChangePitchSemitones,
                onToggleLinkPitchToSpeed = actions.onTtsToggleLinkPitchToSpeed,
                onReset = actions.onTtsResetSpeedAndPitch,
                onDismiss = { showSpeedPitchSheet = false }
            )
        }
        }
    }
}
