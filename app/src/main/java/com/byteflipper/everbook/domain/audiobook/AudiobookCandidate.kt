package com.byteflipper.everbook.domain.audiobook

import com.byteflipper.everbook.domain.file.CachedFile

data class AudiobookCandidate(
    val root: CachedFile,
    val tracks: List<CachedFile>,
    val title: String,
    val artist: String? = null,
    val confidence: Int = 100,
    val covers: List<CachedFile> = emptyList(),
    val descriptions: List<CachedFile> = emptyList(),
    val sheets: List<CachedFile> = emptyList(),
    val companionBook: CachedFile? = null,
    val linkText: Boolean = false,
    val updateId: Int? = null,
    val separate: Boolean = false,
    val sampled: Boolean = false,
    val playlistOrder: Boolean = false
) {
    fun split() = tracks.map {
        AudiobookCandidate(it, listOf(it), it.name.substringBeforeLast('.'), separate = true)
    }
}
