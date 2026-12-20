package com.byteflipper.everbook.ui.audiobook

import android.app.Application
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import com.byteflipper.everbook.domain.navigator.Navigator
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.ui.book_info.BookInfoScreen
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.history.HistoryScreen
import com.byteflipper.everbook.ui.library.LibraryScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class PlayerNavigationTest {
    @Test fun minimizeAndReopenFromEachTabWithoutStackGrowth() {
        for (tab in listOf<Screen>(LibraryScreen, HistoryScreen, BrowseScreen)) {
            val navigator = Navigator(SavedStateHandle(), tab)
            navigator.push(BookInfoScreen(bookId = 42))
            navigator.push(AudiobookPlayerScreen(42, autoPlay = true))
            repeat(3) {
                navigator.popTo(LibraryScreen, Screen::isMainTab)
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(listOf(tab), navigator.items.value)
                navigator.push(AudiobookPlayerScreen(42))
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(2, navigator.items.value.size)
                assertFalse((navigator.lastItem.value as AudiobookPlayerScreen).autoPlay)
            }
        }
    }

    @Test fun minimizeKeepsTheMostRecentTabAndItsHistory() {
        val navigator = Navigator(SavedStateHandle(), LibraryScreen)
        navigator.push(HistoryScreen)
        navigator.push(BrowseScreen)
        navigator.push(AudiobookPlayerScreen(12))
        navigator.popTo(LibraryScreen, Screen::isMainTab)
        assertEquals(listOf<Screen>(LibraryScreen, HistoryScreen, BrowseScreen), navigator.items.value)
    }

    @Test fun openingWithoutTabsFallsBackToLibrary() {
        val navigator = Navigator(SavedStateHandle(), AudiobookPlayerScreen(12))
        navigator.popTo(LibraryScreen, Screen::isMainTab)
        assertEquals(listOf<Screen>(LibraryScreen), navigator.items.value)
    }
}
