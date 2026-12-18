package com.byteflipper.everbook.presentation.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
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
    var panel by rememberSaveable(book.id) { mutableStateOf(FullscreenTtsSubPanel.NONE) }
    var chapterScope by rememberSaveable(book.id) { mutableStateOf(false) }
    BackHandler(onBack = onCollapse)
    BackHandler(enabled = panel != FullscreenTtsSubPanel.NONE) { panel = FullscreenTtsSubPanel.NONE }
    val author = book.author.asString()
    val voice = player.ttsVoiceName.ifBlank { stringResource(R.string.tts_voice_default) }
    val speed = String.format(Locale.US, "%.1f", player.ttsRate)
    val timer = when (player.ttsSleepTimerMode) {
        TtsSleepTimerMode.OFF -> ""
        TtsSleepTimerMode.END_OF_CHAPTER -> stringResource(R.string.tts_sleep_timer_chapter_short)
        else -> String.format(Locale.US, "%d:%02d",
            (player.ttsSleepTimerRemainingSeconds / 60).coerceAtLeast(0),
            (player.ttsSleepTimerRemainingSeconds % 60).coerceAtLeast(0))
    }
    val haptic = LocalHapticFeedback.current
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val safeTop = safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val background = Brush.verticalGradient(listOf(
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f),
        MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceContainerLow
    ))
    Surface(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } },
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(Modifier.fillMaxSize().background(background)) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                val landscape = maxWidth >= 560.dp && maxWidth > maxHeight
                val compactHeight = maxHeight < 660.dp
                val compactWidth = maxWidth < 360.dp
                val horizontal = when {
                    maxWidth >= 840.dp -> 36.dp
                    compactWidth -> 14.dp
                    else -> 20.dp
                }
                val stage: @Composable () -> Unit = {
                    FullscreenCenterStage(
                        centerMode, book, text, player, compactHeight,
                        { centerMode = FullscreenTtsCenterMode.LYRICS }, actions.onTtsSeekToReaderIndex
                    )
                }
                val deck: @Composable (Boolean) -> Unit = { compact ->
                    FullscreenControlDeck(
                        player = player,
                        actions = actions.copy(onTtsSkipChapter = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            actions.onTtsSkipChapter(it)
                        }),
                        speedLabel = speed, sleepTimerLabel = timer,
                        subPanel = panel,
                        timelineScopeChapter = chapterScope, compactHeight = compact, compactWidth = compactWidth,
                        onToggleScope = { chapterScope = !chapterScope },
                        onSelectPanel = {
                            panel = if (panel == it) FullscreenTtsSubPanel.NONE else it
                        }
                    )
                }
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.fillMaxWidth().widthIn(max = if (landscape) 1040.dp else 560.dp)
                            .weight(1f).windowInsetsPadding(safeTop)
                            .padding(top = if (compactHeight) 4.dp else 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.padding(horizontal = horizontal)) {
                            FullscreenPlayerHeader(book.title, author, centerMode,
                                compactHeight || compactWidth, { centerMode = it }, onOpenChapters, onCollapse)
                        }
                        Spacer(Modifier.height(if (compactHeight) 2.dp else 4.dp))
                        if (landscape) {
                            Row(
                                Modifier.weight(1f).fillMaxWidth().padding(horizontal = horizontal),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.weight(0.45f).fillMaxHeight()) { stage() }
                                Box(Modifier.weight(0.55f).fillMaxHeight().padding(bottom = 16.dp)
                                    .verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center
                                ) { deck(true) }
                            }
                        } else {
                            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                                val deckMaxHeight = (maxHeight * 0.68f).coerceAtLeast(220.dp)
                                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = horizontal / 2f)) { stage() }
                                    Spacer(Modifier.height(if (compactHeight) 6.dp else 8.dp))
                                    Box(Modifier.fillMaxWidth().padding(horizontal = horizontal)
                                        .heightIn(max = deckMaxHeight).verticalScroll(rememberScrollState())
                                    ) { deck(compactHeight) }
                                    Spacer(Modifier.height(if (compactHeight) 18.dp else 24.dp))
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
                        .padding(start = 12.dp, end = 12.dp, bottom = navigationBottom + 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FullscreenVoiceFooterButton(voice, compactWidth || compactHeight,
                            onClick = actions.onTtsOpenVoiceSelection)
                    }
                }
            }
        }
    }
}
