/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.use_case.file_system

import android.net.Uri
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.data.audiobook.AudiobookPlaybackStore
import com.byteflipper.everbook.data.local.room.BookDatabase
import com.byteflipper.everbook.domain.repository.FileSystemRepository
import javax.inject.Inject

class ImportBookFromUri @Inject constructor(
    private val repository: FileSystemRepository,
    private val db: BookDatabase,
    private val prefs: AudiobookPlaybackStore
) {
    fun identity(uri: Uri) = CachedFileCompat.identity(uri)

    suspend fun existing(uris: List<Uri>): Map<Uri, Pair<Int, Boolean>> {
        val books = db.dao.searchBooks("").associateBy { it.id }
        val paths = books.values.associateBy { it.filePath }
        val tracks = db.audiobookDao.importedTracks().associateBy { identity(Uri.parse(it.uri)) }
        return buildMap {
            for (uri in uris) {
                val key = identity(uri)
                val book = books[tracks[key]?.bookId] ?: paths[uri.toString()]
                    ?: uri.path?.takeIf { uri.scheme == "file" }?.let(paths::get)
                    ?: books[prefs.importedSource(key)] ?: continue
                put(uri, book.id to (book.mediaType == "AUDIOBOOK"))
            }
        }
    }

    suspend fun copy(uri: Uri) = repository.copyExternalBookToPrivateStorage(uri)

    suspend fun remember(sources: List<Uri>, id: Int) {
        prefs.rememberSources(sources.associate { identity(it) to id })
    }
}
