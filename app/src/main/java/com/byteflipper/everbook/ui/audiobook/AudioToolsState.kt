package com.byteflipper.everbook.ui.audiobook

import android.net.Uri
import com.byteflipper.everbook.domain.audiobook.AudiobookTrack
import com.byteflipper.everbook.domain.library.book.Book

data class AudioToolsState(
    val tracks: List<AudiobookTrack> = emptyList(),
    val index: Int = 0,
    val history: List<Long> = emptyList(),
    val back: Int = 10,
    val forward: Int = 30,
    val defaultSpeed: Float = 1f,
    val choices: List<Book> = emptyList(),
    val paired: Int? = null,
    val busy: Boolean = false,
    val success: Boolean? = null
)

sealed interface AudioFileAction {
    data class Scan(val uri: Uri? = null) : AudioFileAction
    data class Order(val indices: List<Int>) : AudioFileAction
    data class Export(val uri: Uri) : AudioFileAction
    data class Restore(val uri: Uri) : AudioFileAction
}

sealed interface AudioToolAction {
    data object Undo : AudioToolAction
    data object SkipBroken : AudioToolAction
    data object RememberSpeed : AudioToolAction
    data object LoadChoices : AudioToolAction
    data class PairWith(val id: Int?) : AudioToolAction
    data object Read : AudioToolAction
}
