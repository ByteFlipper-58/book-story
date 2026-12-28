/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.audiobook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.byteflipper.everbook.data.audiobook.AudiobookController
import com.byteflipper.everbook.domain.audiobook.AudiobookPlaybackStatus
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import com.byteflipper.everbook.domain.use_case.book.GetBookById
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@UnstableApi
@HiltViewModel
class AudiobookPlayerModel @Inject constructor(
    private val prefs: com.byteflipper.everbook.data.audiobook.AudiobookPlaybackStore,
    private val files: com.byteflipper.everbook.data.audiobook.AudiobookFiles,
    private val getBooks: com.byteflipper.everbook.domain.use_case.book.GetBooks,
    private val getBookById: GetBookById,
    private val audiobookRepository: AudiobookRepository,
    private val controller: AudiobookController
) : ViewModel() {

    private val _state = MutableStateFlow(AudiobookPlayerState())
    val state = _state.asStateFlow()

    val tools = MutableStateFlow(AudioToolsState())

    private var activeBookId: Int = -1
    private var loadJob: Job? = null
    private var bookmarksJob: Job? = null
    private var sessionJob: Job? = null

    fun init(bookId: Int, autoPlay: Boolean, navigateBack: () -> Unit) {
        if (activeBookId == bookId && controller.state.value.bookId == bookId && !_state.value.isLoadingBook) {
            if (autoPlay && !_state.value.isPlaying && controller.state.value.status != AudiobookPlaybackStatus.Error) {
                controller.play()
            }
            return
        }
        loadJob?.cancel()
        activeBookId = bookId
        tools.value = AudioToolsState()
        _state.value = AudiobookPlayerState()

        bookmarksJob?.cancel()
        bookmarksJob = viewModelScope.launch {
            audiobookRepository.observeBookmarks(bookId).collect { list ->
                _state.update { it.copy(bookmarks = list) }
            }
        }

        sessionJob?.cancel()
        sessionJob = viewModelScope.launch {
            controller.state.collect { session ->
                if (session.bookId == bookId) {
                    if (tools.value.tracks !== session.tracks || tools.value.index != session.currentTrackIndex) {
                        tools.update { it.copy(tracks = session.tracks, index = session.currentTrackIndex) }
                    }
                    _state.update { current ->
                        current.copy(
                            status = session.status,
                            chapters = session.chapters.ifEmpty { current.chapters },
                            currentChapterIndex = session.currentChapterIndex,
                            currentChapterTitle = session.currentChapterTitle,
                            bookPositionMs = session.bookPositionMs,
                            totalDurationMs = session.totalDurationMs.takeIf { it > 0L }
                                ?: current.totalDurationMs,
                            chapterStartMs = session.chapterStartMs,
                            chapterDurationMs = session.chapterDurationMs,
                            speed = session.speed,
                            pitchSemitones = session.pitchSemitones,
                            linkPitchToSpeed = session.linkPitchToSpeed,
                            skipSilence = session.skipSilence,
                            boostDb = session.boostDb,
                            sleepTimerMode = session.sleepTimerMode,
                            sleepTimerMinutes = session.sleepTimerMinutes,
                            sleepTimerRemainingSeconds = session.sleepTimerRemainingSeconds,
                            sleepTimerFinishChapter = session.sleepTimerFinishChapter,
                            sleepTimerFadeOut = session.sleepTimerFadeOut,
                            sleepTimerShakeToExtend = session.sleepTimerShakeToExtend,
                            errorMessage = session.errorMessage
                        )
                    }
                }
            }
        }

        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingBook = true, errorMessage = null) }
            val book = withContext(Dispatchers.IO) { getBookById.execute(bookId) }
            if (book == null || !book.isAudiobook) {
                navigateBack()
                return@launch
            }
            val steps = prefs.steps()
            val speed = prefs.defaultSpeed()
            val pair = prefs.links()[bookId]
            tools.update { it.copy(back = steps.first, forward = steps.second, defaultSpeed = speed, paired = pair) }
            controller.loadBookById(bookId = bookId, autoPlay = autoPlay)
            _state.update { it.copy(book = book, isLoadingBook = false) }
        }
    }

    fun tool(action: AudioToolAction) {
        if (tools.value.busy) return
        when (action) {
            AudioToolAction.Undo -> undo()
            AudioToolAction.SkipBroken -> controller.skipBrokenTrack()
            AudioToolAction.RememberSpeed -> rememberSpeed()
            AudioToolAction.LoadChoices -> loadChoices()
            is AudioToolAction.PairWith -> link(action.id)
            AudioToolAction.Read -> if (controller.state.value.bookId == activeBookId) controller.pause()
        }
    }

    private fun loadChoices() {
        viewModelScope.launch {
            val books = getBooks.execute("").filterNot { it.isAudiobook }.sortedBy { it.title }
            tools.update { it.copy(choices = books) }
        }
    }

    private fun link(textId: Int?) {
        val id = activeBookId
        viewModelScope.launch {
            prefs.link(id, textId)
            tools.update { it.copy(paired = textId) }
            com.byteflipper.everbook.ui.library.LibraryScreen.refreshListChannel.trySend(0)
        }
    }

    fun steps(back: Int, forward: Int) {
        controller.setSteps(back, forward)
        tools.update { it.copy(back = back, forward = forward) }
        viewModelScope.launch { prefs.saveSteps(back, forward) }
    }

    private fun rememberSpeed() {
        val speed = state.value.speed
        tools.update { it.copy(defaultSpeed = speed) }
        viewModelScope.launch { prefs.saveDefaultSpeed(speed) }
    }

    fun seekFromText(title: String, index: Int) {
        val chapters = controller.state.value.chapters
        com.byteflipper.everbook.domain.audiobook.ChapterMatch.find(title, index, chapters.map { it.title })
            ?.let { onEvent(AudiobookPlayerEvent.OnSelectChapter(it)) }
    }

    private fun undo() {
        val pos = tools.value.history.firstOrNull() ?: return
        tools.update { it.copy(history = it.history.drop(1)) }
        ensureLoadedAndRun { controller.seekToBookPositionMs(pos) }
    }

    fun manage(action: AudioFileAction) {
        if (tools.value.busy) return
        val id = activeBookId
        tools.update { it.copy(busy = true, success = null) }
        viewModelScope.launch {
            try {
                controller.detachForEdit(id)
                when (action) {
                    is AudioFileAction.Scan -> files.applyLayout(id, action.uri, null)
                    is AudioFileAction.Order -> files.applyLayout(id, null, action.indices)
                    is AudioFileAction.Export -> files.export(id, action.uri)
                    is AudioFileAction.Restore -> files.restore(id, action.uri)
                }
                tools.update { it.copy(success = true, history = emptyList()) }
                com.byteflipper.everbook.ui.library.LibraryScreen.refreshListChannel.trySend(0)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("AudiobookFiles", "Cannot update audiobook", e)
                tools.update { it.copy(success = false) }
            }
            if (id == activeBookId) {
                try {
                    controller.loadBookById(id)
                    val updated = withContext(Dispatchers.IO) { getBookById.execute(id) }
                    if (updated != null) _state.update { it.copy(book = updated) }
                } finally {
                    tools.update { it.copy(busy = false) }
                }
            }
        }
    }

    fun onEvent(event: AudiobookPlayerEvent) {
        if (tools.value.busy) return
        if (event is AudiobookPlayerEvent.OnSeekBy || event is AudiobookPlayerEvent.OnSeekToBookPositionMs ||
            event is AudiobookPlayerEvent.OnSelectChapter || event is AudiobookPlayerEvent.OnSkipChapter ||
            event is AudiobookPlayerEvent.OnJumpToBookmark
        ) {
            val pos = state.value.bookPositionMs
            tools.update { it.copy(history = (listOf(pos) + it.history).distinct().take(12)) }
        }
        when (event) {
            AudiobookPlayerEvent.OnTogglePlayPause -> {
                if (_state.value.isPlaying) {
                    controller.pause()
                } else {
                    ensureLoadedAndRun { controller.play() }
                }
            }

            is AudiobookPlayerEvent.OnSeekBy -> {
                ensureLoadedAndRun { controller.seekBy(event.deltaMs) }
            }

            is AudiobookPlayerEvent.OnSeekToBookPositionMs -> {
                ensureLoadedAndRun { controller.seekToBookPositionMs(event.positionMs) }
            }

            is AudiobookPlayerEvent.OnSelectChapter -> {
                ensureLoadedAndRun { controller.seekToChapter(event.chapterIndex) }
            }

            is AudiobookPlayerEvent.OnSkipChapter -> {
                ensureLoadedAndRun { controller.skipChapter(event.delta) }
            }

            AudiobookPlayerEvent.OnOpenSpeedPitchSheet -> {
                _state.update { it.copy(showSpeedPitchSheet = true) }
            }

            AudiobookPlayerEvent.OnDismissSpeedPitchSheet -> {
                _state.update { it.copy(showSpeedPitchSheet = false) }
            }

            is AudiobookPlayerEvent.OnChangeSpeed -> {
                ensureLoadedAndRun { controller.setSpeed(event.speed) }
            }

            is AudiobookPlayerEvent.OnChangePitchSemitones -> {
                ensureLoadedAndRun { controller.setPitchSemitones(event.semitones) }
            }

            is AudiobookPlayerEvent.OnToggleLinkPitchToSpeed -> {
                ensureLoadedAndRun { controller.setLinkPitchToSpeed(event.linked) }
            }

            AudiobookPlayerEvent.OnResetSpeedAndPitch -> {
                ensureLoadedAndRun { controller.resetSpeedAndPitch() }
            }

            AudiobookPlayerEvent.OnOpenAudioFxSheet -> {
                _state.update { it.copy(showAudioFxSheet = true) }
            }

            AudiobookPlayerEvent.OnDismissAudioFxSheet -> {
                _state.update { it.copy(showAudioFxSheet = false) }
            }

            is AudiobookPlayerEvent.OnToggleSkipSilence -> {
                ensureLoadedAndRun { controller.setSkipSilence(event.enabled) }
            }

            is AudiobookPlayerEvent.OnChangeBoostDb -> {
                ensureLoadedAndRun { controller.setBoostDb(event.boostDb) }
            }

            AudiobookPlayerEvent.OnResetAudioFx -> {
                ensureLoadedAndRun {
                    controller.setSkipSilence(false)
                    controller.setBoostDb(0)
                }
            }

            AudiobookPlayerEvent.OnOpenSleepTimerSheet -> {
                _state.update { it.copy(showSleepTimerSheet = true) }
            }

            AudiobookPlayerEvent.OnDismissSleepTimerSheet -> {
                _state.update { it.copy(showSleepTimerSheet = false) }
            }

            is AudiobookPlayerEvent.OnStartSleepTimer -> {
                ensureLoadedAndRun {
                    controller.startSleepTimer(
                        minutes = event.minutes,
                        finishCurrentChapter = event.finishCurrentChapter,
                        fadeOut = event.fadeOut,
                        shakeToExtend = event.shakeToExtend
                    )
                }
                _state.update { it.copy(showSleepTimerSheet = false) }
            }

            AudiobookPlayerEvent.OnCancelSleepTimer -> {
                controller.clearSleepTimer()
                _state.update { it.copy(showSleepTimerSheet = false) }
            }

            AudiobookPlayerEvent.OnQuickAddBookmark -> {
                ensureLoadedAndRun { controller.addBookmarkAtCurrentPosition(note = null) }
            }

            AudiobookPlayerEvent.OnOpenAddBookmarkDialog -> {
                _state.update { it.copy(showBookmarkDialog = true, editingBookmark = null) }
            }

            is AudiobookPlayerEvent.OnEditBookmark -> {
                _state.update { it.copy(showBookmarkDialog = true, editingBookmark = event.bookmark) }
            }

            AudiobookPlayerEvent.OnDismissBookmarkDialog -> {
                _state.update { it.copy(showBookmarkDialog = false, editingBookmark = null) }
            }

            is AudiobookPlayerEvent.OnSaveBookmarkNote -> {
                val editing = _state.value.editingBookmark
                if (editing != null) {
                    controller.updateBookmarkNote(editing, event.note)
                } else {
                    ensureLoadedAndRun { controller.addBookmarkAtCurrentPosition(note = event.note) }
                }
                _state.update { it.copy(showBookmarkDialog = false, editingBookmark = null) }
            }

            is AudiobookPlayerEvent.OnDeleteBookmark -> {
                controller.deleteBookmark(event.bookmarkId)
            }

            is AudiobookPlayerEvent.OnJumpToBookmark -> {
                ensureLoadedAndRun { controller.jumpToBookmark(event.bookmark) }
            }
        }
    }

    private fun ensureLoadedAndRun(action: () -> Unit) {
        val bookId = activeBookId
        if (bookId < 0) return
        if (controller.state.value.bookId == bookId &&
            controller.state.value.status != AudiobookPlaybackStatus.Error
        ) {
            action()
        } else {
            viewModelScope.launch {
                if (controller.loadBookById(bookId = bookId, autoPlay = false)) {
                    action()
                }
            }
        }
    }
}
