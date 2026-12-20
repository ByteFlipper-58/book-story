/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.audiobook

import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.byteflipper.everbook.ui.library.LibraryScreen
import com.byteflipper.everbook.ui.history.HistoryScreen
import com.byteflipper.everbook.ui.browse.BrowseScreen
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.presentation.audiobook.AudiobookPlayerContent
import com.byteflipper.everbook.presentation.navigator.LocalNavigator
import com.byteflipper.everbook.ui.book_info.BookInfoScreen
import kotlinx.parcelize.Parcelize

internal fun Screen.isMainTab() = this == LibraryScreen || this == HistoryScreen || this == BrowseScreen

val LocalOpenAudiobookSheet = staticCompositionLocalOf<((AudiobookPlayerScreen) -> Unit)?> { null }

@Parcelize
data class AudiobookPlayerScreen(
    val bookId: Int,
    val autoPlay: Boolean = false,
    val textChapter: String? = null,
    val textIndex: Int = -1
) : Screen, Parcelable {

    @OptIn(UnstableApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current
        val model = hiltViewModel<AudiobookPlayerModel>()
        val state by model.state.collectAsStateWithLifecycle()

        fun minimize() {
            if (navigator.items.value.lastOrNull() == this@AudiobookPlayerScreen) {
                navigator.popTo(LibraryScreen, Screen::isMainTab)
            }
        }
        // Inner handlers (chapter list, effects, sheets) get the first chance at Back.
        BackHandler { minimize() }
        val opened = rememberSaveable(bookId) { mutableStateOf(false) }
        LaunchedEffect(bookId, autoPlay) {
            model.init(
                bookId = bookId,
                autoPlay = autoPlay && !opened.value,
                navigateBack = ::minimize
            )
            opened.value = true
        }

        val tools by model.tools.collectAsStateWithLifecycle()
        val matched = rememberSaveable(bookId, textChapter, textIndex) { mutableStateOf(false) }
        LaunchedEffect(state.isLoadingBook, state.chapters, state.book.id) {
            if (!matched.value && state.book.id == bookId && !state.isLoadingBook && textChapter != null && state.chapters.isNotEmpty()) {
                matched.value = true
                model.seekFromText(textChapter, textIndex)
            }
        }
        AudiobookPlayerContent(
            tools = tools,
            onTool = model::tool,
            onRead = { id ->
                model.tool(com.byteflipper.everbook.ui.audiobook.AudioToolAction.Read)
                minimize()
                com.byteflipper.everbook.ui.history.HistoryScreen.insertHistoryChannel.trySend(id)
                navigator.push(com.byteflipper.everbook.ui.reader.ReaderScreen(id))
            },
            onManage = model::manage,
            onChangeSteps = model::steps,
            state = state,
            onEvent = model::onEvent,
            onNavigateToBookInfo = {
                navigator.push(BookInfoScreen(bookId = bookId))
            },
            onNavigateBack = ::minimize
        )
    }
}
