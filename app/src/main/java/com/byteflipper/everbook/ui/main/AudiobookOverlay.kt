package com.byteflipper.everbook.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookPlaybackStatus
import com.byteflipper.everbook.presentation.audiobook.AudiobookPlayerContent
import com.byteflipper.everbook.presentation.navigator.LocalNavigator
import com.byteflipper.everbook.presentation.reader.ReaderTtsMiniPlayer
import com.byteflipper.everbook.presentation.reader.ReaderTtsPlayerTransition
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerModel
import com.byteflipper.everbook.ui.book_info.BookInfoScreen
import com.byteflipper.everbook.ui.library.LibraryModel
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.byteflipper.everbook.domain.audiobook.AudiobookSessionState
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerState

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun AudiobookOverlay(
    resolvedAudioBookId: Int,
    audioSheetActive: Boolean,
    audiobookSheetExpanded: Boolean,
    collapsedBottom: Dp,
    libraryModel: LibraryModel,
    audiobookModel: AudiobookPlayerModel,
    audioSession: AudiobookSessionState,
    audiobookState: AudiobookPlayerState,
    onExpanded: (Boolean) -> Unit,
    clearActive: () -> Unit,
    onHeight: (Int) -> Unit
) {
    val navigator = LocalNavigator.current
    val libraryState by libraryModel.state.collectAsStateWithLifecycle()
    val audiobookTools by audiobookModel.tools.collectAsStateWithLifecycle()
    val matchedBook = libraryState.books
        .firstOrNull { it.data.id == resolvedAudioBookId }
        ?.data
    val miniTitle = audioSession.bookTitle
        .ifBlank { audiobookState.book.title }
        .ifBlank { matchedBook?.title.orEmpty() }
    val statusFallback = when (audioSession.status) {
        AudiobookPlaybackStatus.Playing -> audioSession.currentChapterTitle
            .ifBlank { stringResource(R.string.tts_fullscreen_now_playing) }
        AudiobookPlaybackStatus.Paused -> stringResource(R.string.tts_library_paused)
        AudiobookPlaybackStatus.Loading -> stringResource(R.string.tts_library_loading)
        AudiobookPlaybackStatus.Idle, AudiobookPlaybackStatus.Error -> ""
    }
    val miniAuthor = audioSession.bookAuthor
        .ifBlank { audiobookState.book.author.asString() }
        .ifBlank { matchedBook?.author?.asString().orEmpty() }
        .ifBlank { statusFallback }
    val miniCover = audiobookState.book.coverImage ?: matchedBook?.coverImage
    val miniDuration = audioSession.totalDurationMs
        .takeIf { it > 0L } ?: audiobookState.totalDurationMs

    ReaderTtsPlayerTransition(
        bookId = resolvedAudioBookId,
        sessionActive = audioSheetActive,
        expanded = audiobookSheetExpanded,
        collapsedBottom = collapsedBottom,
        onExpandedChange = { expandedNow ->
            onExpanded(expandedNow)
            if (!expandedNow && !audioSession.isSessionActive) {
                clearActive()
            }
        },
        miniPlayerModifier = Modifier.onSizeChanged {
            onHeight(it.height)
        },
        miniPlayer = { expandPlayer ->
            ReaderTtsMiniPlayer(
                bookTitle = miniTitle,
                author = miniAuthor,
                coverUri = miniCover,
                isAudiobook = true,
                playing = audioSession.isPlaying,
                loading = audioSession.isLoading || audiobookState.isLoadingBook,
                currentPositionMs = audioSession.bookPositionMs,
                totalDurationMs = miniDuration,
                onExpand = expandPlayer,
                onPlay = libraryModel::resumeAudiobookPlayback,
                onPause = libraryModel::pauseAudiobookPlayback,
                onStop = {
                    onExpanded(false)
                    clearActive()
                    libraryModel.stopAudiobookPlayback()
                }
            )
        },
        fullscreenPlayer = { collapsePlayer ->
            AudiobookPlayerContent(
                state = audiobookState,
                onEvent = audiobookModel::onEvent,
                tools = audiobookTools,
                onTool = audiobookModel::tool,
                onRead = { id ->
                    audiobookModel.tool(com.byteflipper.everbook.ui.audiobook.AudioToolAction.Read)
                    onExpanded(false)
                    com.byteflipper.everbook.ui.history.HistoryScreen.insertHistoryChannel.trySend(id)
                    navigator.push(com.byteflipper.everbook.ui.reader.ReaderScreen(id))
                },
                onManage = audiobookModel::manage,
                onChangeSteps = audiobookModel::steps,
                onNavigateToBookInfo = {
                    onExpanded(false)
                    if (resolvedAudioBookId >= 0) {
                        navigator.push(BookInfoScreen(bookId = resolvedAudioBookId))
                    }
                },
                onNavigateBack = collapsePlayer,
                embeddedInDraggableSheet = true
            )
        }
    )
}
