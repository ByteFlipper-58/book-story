/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("UnusedVariable", "unused")

package com.byteflipper.everbook.ui.main

import android.annotation.SuppressLint
import android.content.Intent
import android.database.CursorWindow
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import okhttp3.internal.immutableListOf
import com.byteflipper.everbook.R
import androidx.media3.common.util.UnstableApi
import com.byteflipper.everbook.data.audiobook.AudiobookPlaybackService
import com.byteflipper.everbook.data.tts.TtsAudioCache
import com.byteflipper.everbook.data.tts.TtsPlaybackService
import com.byteflipper.everbook.domain.distribution.ReaderEntryActionController
import com.byteflipper.everbook.domain.distribution.StoreUpdateController
import com.byteflipper.everbook.domain.navigator.NavigatorItem
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.domain.navigator.StackEvent
import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import com.byteflipper.everbook.presentation.browse.BrowseAddDialog
import com.byteflipper.everbook.presentation.core.components.navigation_bar.NavigationBar
import com.byteflipper.everbook.presentation.core.components.navigation_rail.NavigationRail
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.presentation.main.MainActivityKeyboardManager
import com.byteflipper.everbook.presentation.navigator.LocalNavigator
import com.byteflipper.everbook.presentation.navigator.Navigator
import com.byteflipper.everbook.presentation.navigator.NavigatorTabs
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerModel
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerScreen
import com.byteflipper.everbook.ui.audiobook.LocalOpenAudiobookSheet
import com.byteflipper.everbook.ui.audiobook.isMainTab
import com.byteflipper.everbook.ui.browse.BrowseModel
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.history.HistoryEvent
import com.byteflipper.everbook.ui.history.HistoryModel
import com.byteflipper.everbook.ui.history.HistoryScreen
import com.byteflipper.everbook.ui.library.CategoriesModel
import com.byteflipper.everbook.ui.library.LibraryEvent
import com.byteflipper.everbook.ui.library.LibraryModel
import com.byteflipper.everbook.ui.library.LibraryPlaybackBar
import com.byteflipper.everbook.ui.library.LibraryScreen
import com.byteflipper.everbook.ui.reader.ReaderScreen
import com.byteflipper.everbook.ui.settings.SettingsModel
import com.byteflipper.everbook.ui.settings.TtsVoiceSelectionScreen
import com.byteflipper.everbook.ui.start.StartScreen
import com.byteflipper.everbook.ui.theme.BookStoryTheme
import com.byteflipper.everbook.ui.theme.Transitions
import com.byteflipper.everbook.ui.changelog.ChangelogScreen
import com.byteflipper.everbook.domain.ui.isDark
import com.byteflipper.everbook.domain.ui.isPureDark
import java.lang.reflect.Field
import javax.inject.Inject


@androidx.annotation.OptIn(UnstableApi::class)
@SuppressLint("DiscouragedPrivateApi")
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject
    lateinit var readerEntryActionController: ReaderEntryActionController

    @Inject
    lateinit var storeUpdateController: StoreUpdateController

    // Creating an instance of Models
    private val mainModel: MainModel by viewModels()
    private val settingsModel: SettingsModel by viewModels()
    private val categoriesModel: CategoriesModel by viewModels()
    private val externalImportModel: ExternalImportModel by viewModels()
    private val openTtsBookChannel = Channel<Int>(Channel.CONFLATED)
    private val openAudiobookChannel = Channel<Int>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash screen
        installSplashScreen().apply {
            setKeepOnScreenCondition {
                !mainModel.isReady.value || !categoriesModel.isReady.value
            }
        }

        // Default super
        super.onCreate(savedInstanceState)

        readerEntryActionController.configure(this)
        // storeUpdateController.onActivityReady is triggered later, after onboarding (see below),
        // so the update / consent dialogs don't interrupt the start screen.

        // Bigger Cursor size for Room
        try {
            val field: Field = CursorWindow::class.java.getDeclaredField("sCursorWindowSize")
            field.isAccessible = true
            field.set(null, 100 * 1024 * 1024)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Initializing the MainModel
        mainModel.init(settingsModel.isReady)

        // Edge to edge
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            // Initializing Screen Models
            val libraryModel = hiltViewModel<LibraryModel>()
            val historyModel = hiltViewModel<HistoryModel>()
            val browseModel = hiltViewModel<BrowseModel>()
            val audiobookModel = hiltViewModel<AudiobookPlayerModel>()

            var audiobookSheetExpanded by rememberSaveable { mutableStateOf(false) }
            var activeAudiobookSheetId by rememberSaveable { mutableIntStateOf(-1) }
            var pendingAudioChapter by rememberSaveable { mutableStateOf<String?>(null) }
            var pendingAudioIndex by rememberSaveable { mutableIntStateOf(-1) }
            var audioMiniHeightPx by remember { mutableIntStateOf(0) }

            val state = mainModel.state.collectAsStateWithLifecycle()
            val isLoaded = mainModel.isReady.collectAsStateWithLifecycle()
            val pendingChangelogRelease by mainModel.pendingChangelogRelease
                .collectAsStateWithLifecycle()
            val categoriesReady = categoriesModel.isReady.collectAsStateWithLifecycle()

            val tabs = immutableListOf(
                NavigatorItem(
                    screen = LibraryScreen,
                    title = R.string.library_screen,
                    tooltip = R.string.library_content_desc,
                    selectedIcon = R.drawable.ic_menu_book_rounded_24px,
                    unselectedIcon = R.drawable.ic_menu_book_rounded_24px
                ),
                NavigatorItem(
                    screen = HistoryScreen,
                    title = R.string.history_screen,
                    tooltip = R.string.history_content_desc,
                    selectedIcon = R.drawable.ic_history_rounded_24px,
                    unselectedIcon = R.drawable.ic_history_rounded_24px
                ),
                NavigatorItem(
                    screen = BrowseScreen,
                    title = R.string.browse_screen,
                    tooltip = R.string.browse_content_desc,
                    selectedIcon = R.drawable.ic_explore_rounded_24px,
                    unselectedIcon = R.drawable.ic_explore_rounded_24px
                )
            )

            MainActivityKeyboardManager()

            if (isLoaded.value && categoriesReady.value) {
                BookStoryTheme(
                    theme = state.value.theme,
                    isDark = state.value.darkTheme.isDark(),
                    isPureDark = state.value.pureDark.isPureDark(this),
                    themeContrast = state.value.themeContrast
                ) {
                    val tabState = rememberSaveableStateHolder()
                    Navigator(
                        initialScreen = if (state.value.showStartScreen) StartScreen
                        else LibraryScreen,
                        transitionSpec = { lastEvent ->
                            when {
                                targetState is AudiobookPlayerScreen && initialState.isMainTab() ->
                                    Transitions.PlayerExpand.togetherWith(Transitions.PlayerUnderlayExit)
                                        .apply { targetContentZIndex = 1f }
                                initialState is AudiobookPlayerScreen && targetState.isMainTab() ->
                                    Transitions.PlayerUnderlayEnter.togetherWith(Transitions.PlayerCollapse)
                                        .apply { targetContentZIndex = -1f }
                                lastEvent == StackEvent.Default &&
                                    targetState == TtsVoiceSelectionScreen -> {
                                    Transitions.VoiceSelectionEnter
                                        .togetherWith(Transitions.VoiceSelectionUnderlayExit)
                                        .apply { targetContentZIndex = 1f }
                                }
                                lastEvent == StackEvent.Pop &&
                                    initialState == TtsVoiceSelectionScreen -> {
                                    Transitions.VoiceSelectionUnderlayEnter
                                        .togetherWith(Transitions.VoiceSelectionExit)
                                        .apply { targetContentZIndex = -1f }
                                }
                                else -> when (lastEvent) {
                                    StackEvent.Default -> {
                                        Transitions.SlidingTransitionIn
                                            .togetherWith(Transitions.SlidingTransitionOut)
                                    }

                                    StackEvent.Pop -> {
                                        Transitions.BackSlidingTransitionIn
                                            .togetherWith(Transitions.BackSlidingTransitionOut)
                                    }
                                }
                            }
                        },
                        contentKey = {
                            when (it) {
                                LibraryScreen, HistoryScreen, BrowseScreen -> "tabs"
                                else -> it
                            }
                        },
                        backHandlerEnabled = {
                            it != StartScreen &&
                                it !is AudiobookPlayerScreen &&
                                !(it.isMainTab() && audiobookSheetExpanded)
                        }
                    ) { screen ->
                        val navigator = LocalNavigator.current
                        val externalImportState by externalImportModel.state
                            .collectAsStateWithLifecycle()
                        val audioSession by libraryModel.audiobookPlayback.collectAsStateWithLifecycle()
                        val ttsSession by libraryModel.playback.collectAsStateWithLifecycle()
                        val audiobookState by audiobookModel.state.collectAsStateWithLifecycle()

                        val openAudiobookSheet: (AudiobookPlayerScreen) -> Unit = { req ->
                            activeAudiobookSheetId = req.bookId
                            pendingAudioChapter = req.textChapter
                            pendingAudioIndex = req.textIndex
                            audiobookModel.init(
                                bookId = req.bookId,
                                autoPlay = req.autoPlay,
                                navigateBack = {
                                    audiobookSheetExpanded = false
                                    activeAudiobookSheetId = -1
                                }
                            )
                            audiobookSheetExpanded = true
                            if (!navigator.lastItem.value.isMainTab()) {
                                navigator.popTo(LibraryScreen, Screen::isMainTab)
                            }
                        }

                        LaunchedEffect(audioSession.bookId, audioSession.isSessionActive) {
                            if (audioSession.isSessionActive && audioSession.bookId >= 0) {
                                activeAudiobookSheetId = audioSession.bookId
                                audiobookModel.init(
                                    bookId = audioSession.bookId,
                                    autoPlay = false,
                                    navigateBack = {
                                        audiobookSheetExpanded = false
                                        activeAudiobookSheetId = -1
                                    }
                                )
                            } else if (!audioSession.isSessionActive && !audiobookSheetExpanded) {
                                activeAudiobookSheetId = -1
                            }
                        }

                        LaunchedEffect(
                            audiobookState.isLoadingBook,
                            audiobookState.chapters,
                            audiobookState.book.id,
                            pendingAudioChapter,
                            pendingAudioIndex
                        ) {
                            val ch = pendingAudioChapter
                            if (
                                ch != null &&
                                !audiobookState.isLoadingBook &&
                                audiobookState.book.id == activeAudiobookSheetId &&
                                audiobookState.chapters.isNotEmpty()
                            ) {
                                pendingAudioChapter = null
                                audiobookModel.seekFromText(ch, pendingAudioIndex)
                            }
                        }

                        LaunchedEffect(screen) {
                            if (screen is AudiobookPlayerScreen) {
                                openAudiobookSheet(screen)
                            }
                        }

                        LaunchedEffect(navigator) {
                            externalImportModel.openBookChannel.receiveAsFlow().collectLatest { (bookId, isAudiobook) ->
                                libraryModel.refresh()
                                if (isAudiobook) {
                                    openAudiobookSheet(AudiobookPlayerScreen(bookId = bookId, autoPlay = true))
                                } else {
                                    navigator.push(ReaderScreen(bookId))
                                }
                            }
                        }

                        LaunchedEffect(navigator) {
                            openTtsBookChannel.receiveAsFlow().collectLatest { bookId ->
                                val currentReaderBookId = (navigator.lastItem.value as? ReaderScreen)?.bookId
                                if (currentReaderBookId != bookId) {
                                    navigator.push(ReaderScreen(bookId))
                                }
                            }
                        }

                        LaunchedEffect(navigator) {
                            openAudiobookChannel.receiveAsFlow().collectLatest { bookId ->
                                openAudiobookSheet(AudiobookPlayerScreen(bookId = bookId, autoPlay = false))
                            }
                        }

                        LaunchedEffect(navigator, pendingChangelogRelease) {
                            pendingChangelogRelease?.let { release ->
                                mainModel.onEvent(
                                    MainEvent.OnChangeChangelogLastSeenVersionCode(
                                        release.versionCode
                                    )
                                )
                                mainModel.consumePendingChangelogRelease()
                                navigator.push(ChangelogScreen(release.versionCode))
                            }
                        }

                        LaunchedEffect(navigator) {
                            externalImportModel.booksAddedChannel.receiveAsFlow().collectLatest {
                                navigator.push(
                                    LibraryScreen,
                                    popping = true,
                                    saveInBackStack = false
                                )
                                libraryModel.refresh()
                                LibraryScreen.scrollToPageCompositionChannel.trySend(0)
                                getString(R.string.books_added).showToast(this@MainActivity)
                            }
                        }

                        LaunchedEffect(historyModel, navigator) {
                            historyModel.openLatestBookChannel.receiveAsFlow().collectLatest { (bookId, isAudiobook) ->
                                HistoryScreen.insertHistoryChannel.trySend(bookId)
                                if (isAudiobook) {
                                    openAudiobookSheet(AudiobookPlayerScreen(bookId = bookId, autoPlay = true))
                                } else {
                                    navigator.push(ReaderScreen(bookId))
                                }
                            }
                        }

                        LaunchedEffect(Unit) {
                            externalImportModel.importFailedChannel.receiveAsFlow().collectLatest {
                                getString(R.string.error_something_went_wrong)
                                    .showToast(this@MainActivity)
                            }
                        }

                        LaunchedEffect(Unit) {
                            externalImportModel.largePdfNoticeChannel.receiveAsFlow().collectLatest {
                                getString(R.string.pdf_too_large_native_only)
                                    .showToast(this@MainActivity)
                            }
                        }

                        LaunchedEffect(screen) {
                            if (screen is ReaderScreen) {
                                readerEntryActionController.onReaderEntered(this@MainActivity)
                                storeUpdateController.onReaderOpened(this@MainActivity)
                            }
                        }

                        // Check for app updates only after onboarding so the UMP / update
                        // dialogs never appear on the start screen.
                        LaunchedEffect(screen) {
                            if (screen != StartScreen && !state.value.showStartScreen) {
                                storeUpdateController.onActivityReady(this@MainActivity)
                            }
                        }

                        if (externalImportState.showAddDialog) {
                            BrowseAddDialog(
                                loadingAddDialog = externalImportState.loadingAddDialog,
                                selectedBooksAddDialog = externalImportState.booksAddDialog,
                                dismissAddDialog = {
                                    externalImportModel.onEvent(
                                        ExternalImportEvent.OnDismissAddDialog
                                    )
                                },
                                actionAddDialog = {
                                    externalImportModel.onEvent(
                                        ExternalImportEvent.OnActionAddDialog
                                    )
                                },
                                selectAddDialog = { event ->
                                    externalImportModel.onEvent(
                                        ExternalImportEvent.OnSelectAddDialog(event.book, event.edit)
                                    )
                                },
                                navigateToLibrary = {
                                    navigator.push(
                                        LibraryScreen,
                                        popping = true,
                                        saveInBackStack = false
                                    )
                                }
                            )
                        }

                        CompositionLocalProvider(
                            LocalOpenAudiobookSheet provides openAudiobookSheet
                        ) {
                        when (screen) {
                            LibraryScreen, HistoryScreen, BrowseScreen -> {
                                val audioOwnsBar = audioSession.isSessionActive && (
                                    audioSession.isPlaying ||
                                        ttsSession.status == TtsPlaybackStatus.Idle ||
                                        ttsSession.status == TtsPlaybackStatus.Paused ||
                                        ttsSession.status == TtsPlaybackStatus.Error
                                    )
                                val resolvedAudioBookId = if (audioSession.isSessionActive && audioSession.bookId >= 0) {
                                    audioSession.bookId
                                } else {
                                    activeAudiobookSheetId
                                }
                                val audioSheetActive = (audioOwnsBar || audiobookSheetExpanded) &&
                                    resolvedAudioBookId >= 0
                                val density = LocalDensity.current
                                val audioMiniReservedHeight by animateDpAsState(
                                    targetValue = if (audioSheetActive && !audiobookSheetExpanded) {
                                        with(density) { audioMiniHeightPx.toDp() }
                                    } else {
                                        0.dp
                                    },
                                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                                    label = "audio_mini_spacer_height"
                                )

                                NavigatorTabs(
                                    currentTab = screen,
                                    transitionSpec = {
                                        Transitions.FadeTransitionIn
                                            .togetherWith(Transitions.FadeTransitionOut)
                                    },
                                    navigationBar = {
                                        NavigationBar(
                                            tabs = tabs,
                                            onTabReselected = {
                                                if (it.screen == HistoryScreen) {
                                                    historyModel.onEvent(
                                                        HistoryEvent.OnOpenLatestBookFromHistory
                                                    )
                                                }
                                            }
                                        )
                                    },
                                    navigationRail = {
                                        NavigationRail(
                                            tabs = tabs,
                                            onTabReselected = {
                                                if (it.screen == HistoryScreen) {
                                                    historyModel.onEvent(
                                                        HistoryEvent.OnOpenLatestBookFromHistory
                                                    )
                                                }
                                            }
                                        )
                                    },
                                    playbackBar = {
                                        if (audioSheetActive) {
                                            Spacer(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(audioMiniReservedHeight)
                                            )
                                        } else {
                                            LibraryPlaybackBar(
                                                model = libraryModel,
                                                includeAudiobook = false,
                                                openReader = { readerBookId ->
                                                    HistoryScreen.insertHistoryChannel.trySend(readerBookId)
                                                    navigator.push(ReaderScreen(readerBookId))
                                                },
                                                openAudiobook = { audioBookId ->
                                                    openAudiobookSheet(
                                                        AudiobookPlayerScreen(
                                                            bookId = audioBookId,
                                                            autoPlay = false
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    },
                                    overlay = { collapsedBottom ->
                                        AudiobookOverlay(
                                            resolvedAudioBookId, audioSheetActive, audiobookSheetExpanded,
                                            collapsedBottom, libraryModel, audiobookModel, audioSession, audiobookState,
                                            onExpanded = { audiobookSheetExpanded = it },
                                            clearActive = { activeAudiobookSheetId = -1 },
                                            onHeight = { audioMiniHeightPx = it }
                                        )
                                    }
                                ) { tab ->
                                    tabState.SaveableStateProvider(tab.javaClass.name) {
                                        tab.Content()
                                    }
                                }
                            }

                            else -> {
                                screen.Content()
                            }
                        }
                        }
                    }
                }
            }
        }

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        // Background playback and pending downloads outlive the reader activity.
        cacheDir.listFiles()?.forEach { entry ->
            if (entry.name != TtsAudioCache.DIRECTORY_NAME) entry.deleteRecursively()
        }
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val audiobookBookId = intent?.getIntExtra(
            AudiobookPlaybackService.EXTRA_OPEN_AUDIOBOOK_ID,
            -1
        ) ?: -1
        if (audiobookBookId >= 0) {
            intent?.removeExtra(AudiobookPlaybackService.EXTRA_OPEN_AUDIOBOOK_ID)
            openAudiobookChannel.trySend(audiobookBookId)
            return
        }

        val ttsBookId = intent?.getIntExtra(
            TtsPlaybackService.EXTRA_OPEN_TTS_BOOK_ID,
            -1
        ) ?: -1
        if (ttsBookId >= 0) {
            intent?.removeExtra(TtsPlaybackService.EXTRA_OPEN_TTS_BOOK_ID)
            openTtsBookChannel.trySend(ttsBookId)
            return
        }

        val uris = intent.extractBookUris()
        if (uris.isEmpty()) return

        externalImportModel.onEvent(ExternalImportEvent.OnHandleUris(uris))
    }

    private fun Intent?.extractBookUris(): List<Uri> {
        if (this == null) return emptyList()

        return buildList {
            when (action) {
                Intent.ACTION_VIEW -> data?.let(::add)
                Intent.ACTION_SEND -> {
                    IntentCompat.getParcelableExtra(
                        this@extractBookUris,
                        Intent.EXTRA_STREAM,
                        Uri::class.java
                    )?.let(::add)
                }

                Intent.ACTION_SEND_MULTIPLE -> {
                    IntentCompat.getParcelableArrayListExtra(
                        this@extractBookUris,
                        Intent.EXTRA_STREAM,
                        Uri::class.java
                    )?.let(::addAll)
                }
            }

            clipData?.let { data ->
                repeat(data.itemCount) { index ->
                    data.getItemAt(index).uri?.let(::add)
                }
            }
        }.distinct()
    }

    private fun LibraryModel.refresh() {
        onEvent(
            LibraryEvent.OnRefreshList(
                loading = false,
                hideSearch = false
            )
        )
    }
}
