/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.repository

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.local.room.BookDao
import com.byteflipper.everbook.data.parser.FileParser
import com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser
import com.byteflipper.everbook.data.parser.audiobook.AudioImportIndex
import com.byteflipper.everbook.data.local.room.AudiobookDao
import kotlinx.coroutines.CancellationException
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.domain.library.book.NullableBook.NotNull
import com.byteflipper.everbook.domain.library.book.NullableBook.Null
import com.byteflipper.everbook.domain.repository.FileSystemRepository
import com.byteflipper.everbook.domain.ui.UIText
import com.byteflipper.everbook.presentation.core.constants.isAudioFileName
import com.byteflipper.everbook.presentation.core.constants.provideExtensions
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val GET_BOOK_FROM_FILE = "BOOK FROM FILE, REPO"
private const val GET_FILES = "FILES, REPO"
private const val IMPORT_BOOK = "IMPORT BOOK, REPO"

/**
 * File System repository.
 * Manages all File System related work.
 */
@Singleton
class FileSystemRepositoryImpl @Inject constructor(
    private val application: Application,
    private val database: BookDao,
    private val audioDao: AudiobookDao,
    private val audioParser: AudiobookFileParser,
    private val fileParser: FileParser
) : FileSystemRepository {

    /**
     * Gets all matching files from device.
     * Filters by [query] and sorts out not supported file formats and already added files.
     */
    override suspend fun getFiles(query: String): List<SelectableFile> {
        Log.i(GET_FILES, "Getting files from device, query: \"$query\".")

        val books = database.searchBooks("")
        val existing = books.associateBy { it.filePath.lowercase() }
        val index = AudioImportIndex(existing.mapValues { it.value.id }, audioDao.importedTracks())
        val files = mutableListOf<SelectableFile>()
        val search = query.trim()
        fun add(item: SelectableFile) {
            val file = item.data
            val plan = item.audio
            val prior = existing[file.path.lowercase()]
            if (plan == null) {
                if (prior == null && file.name.contains(search, true)) files += item
                return
            }
            if (!file.name.contains(search, true) && !plan.title.contains(search, true) &&
                plan.artist?.contains(search, true) != true && plan.tracks.none { it.name.contains(search, true) }) return
            val candidates = index.pending(plan)
            if (candidates.isEmpty()) return
            if (candidates.size != 1 || candidates.first().root != file) {
                candidates.forEach { part -> files += SelectableFile(part.root, false, part) }
                return
            }
            val display = if (!file.isDirectory) file else CachedFileCompat.fromUri(application, file.uri,
                CachedFileCompat.build(name = file.name, path = file.path, size = plan.tracks.sumOf { it.size.coerceAtLeast(0) },
                    lastModified = plan.tracks.maxOf { it.lastModified }, isDirectory = true))
            files += SelectableFile(display, false, candidates.single())
        }

        fun getAllStorages(): List<CachedFile> {
            return application.contentResolver.persistedUriPermissions.mapNotNull { permission ->
                if (!permission.isReadPermission) return@mapNotNull null
                runCatching {
                    CachedFileCompat.fromUri(application, permission.uri).takeIf { it.isDirectory }
                }.getOrNull()
            }.let { storages ->
                storages.filter { storage ->
                    storages.none {
                        it.path != storage.path && storage.path.startsWith(
                            it.path.trimEnd('/') + "/",
                            ignoreCase = true
                        )
                    }
                }
            }
        }

        for (storage in getAllStorages()) {
            try {
                audioParser.discovery.scan(storage, ::add)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(GET_FILES, "Cannot read storage", e)
            }
        }
        return files.distinctBy { it.data.path.lowercase() }
    }

    /**
     * Gets book from given file. If error happened, returns [NullableBook.Null].
     */
    override suspend fun getBookFromFile(cachedFile: CachedFile): NullableBook {
        val parsedBook = fileParser.parse(cachedFile)
        if (parsedBook == null) {
            Log.e(GET_BOOK_FROM_FILE, "Parsed file(${cachedFile.name}) is null.")
            return Null(
                cachedFile.name,
                UIText.StringResource(R.string.error_something_went_wrong)
            )
        }

        Log.i(GET_BOOK_FROM_FILE, "Successfully got book from file.")
        return NotNull(bookWithCover = parsedBook)
    }

    override suspend fun copyExternalBookToPrivateStorage(uri: Uri): CachedFile? {
        val fileName = resolveFileName(uri)
        val mimeType = application.contentResolver.getType(uri)
        val extension = resolveSupportedExtension(fileName, mimeType)

        if (extension == null) {
            Log.w(IMPORT_BOOK, "Unsupported external book: $uri, mimeType: $mimeType.")
            return null
        }

        // For large external audio files (.m4b/.mp3/...), avoid duplicating hundreds of megabytes
        // whenever we can read the original URI directly via file:// or a persistable SAF grant.
        if (extension.isAudioFileName()) {
            tryResolveDirectAudioFile(uri, if (fileName.endsWith(extension, true)) fileName else fileName + extension)?.let { directFile ->
                Log.i(IMPORT_BOOK, "Using direct zero-copy audio URI: ${directFile.path}.")
                return directFile
            }
        }

        val importsDir = File(application.filesDir, "imports")
        if (!importsDir.exists()) {
            importsDir.mkdirs()
        }

        val targetFile = resolveTargetFile(
            importsDir = importsDir,
            fileName = fileName,
            extension = extension
        )
        val tempFile = File(importsDir, "${targetFile.name}.tmp")

        return try {
            application.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().buffered().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Failed to open external book stream.")

            if (!tempFile.renameTo(targetFile)) {
                throw IllegalStateException("Failed to rename imported book.")
            }

            Log.i(IMPORT_BOOK, "Copied external book to ${targetFile.absolutePath}.")
            CachedFileCompat.fromUri(
                context = application,
                uri = Uri.fromFile(targetFile),
                builder = CachedFileCompat.build(
                    name = if (fileName.endsWith(extension, true)) fileName else fileName + extension,
                    path = targetFile.absolutePath,
                    size = targetFile.length(),
                    lastModified = targetFile.lastModified(),
                    isDirectory = false
                )
            )
        } catch (e: Exception) {
            tempFile.delete()
            targetFile.delete()
            e.printStackTrace()
            Log.e(IMPORT_BOOK, "Could not import external book.")
            null
        }
    }

    private fun tryResolveDirectAudioFile(uri: Uri, fileName: String): CachedFile? {
        if (uri.scheme == "file") {
            val localFile = File(uri.path.orEmpty())
            if (localFile.exists() && localFile.canRead()) {
                return CachedFileCompat.fromUri(
                    context = application,
                    uri = uri,
                    builder = CachedFileCompat.build(
                        name = localFile.name,
                        path = localFile.absolutePath,
                        size = localFile.length(),
                        lastModified = localFile.lastModified(),
                        isDirectory = false
                    )
                )
            }
            return null
        }

        if (uri.scheme != "content") return null

        runCatching {
            application.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val hasPersistedGrant = application.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
        if (!hasPersistedGrant) return null

        val size = resolveFileSize(uri)
        val cached = CachedFileCompat.fromUri(
            context = application,
            uri = uri,
            builder = CachedFileCompat.build(
                name = fileName,
                path = uri.toString(),
                size = size,
                lastModified = System.currentTimeMillis(),
                isDirectory = false
            )
        )
        return cached.takeIf { it.canAccess() }
    }

    private fun resolveFileSize(uri: Uri): Long {
        return runCatching {
            application.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) cursor.getLong(idx).coerceAtLeast(0L) else 0L
                } else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun resolveFileName(uri: Uri): String {
        if (uri.scheme == "file") {
            return File(uri.path.orEmpty()).name
        }

        application.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    val displayName = cursor.getString(index)
                    if (!displayName.isNullOrBlank()) return displayName
                }
            }
        }

        return uri.lastPathSegment?.substringAfterLast('/') ?: "book"
    }

    private fun resolveSupportedExtension(fileName: String, mimeType: String?): String? {
        val extensionFromName = fileName
            .substringAfterLast('.', missingDelimiterValue = "")
            .takeIf { it.isNotBlank() }
            ?.let { ".$it".lowercase() }

        if (extensionFromName in externalImportExtensions) return extensionFromName

        val normalizedMimeType = mimeType?.lowercase()
        return mimeTypeExtensions[normalizedMimeType]
            ?: normalizedMimeType
                ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.let { ".$it".lowercase() }
                ?.takeIf { it in externalImportExtensions }
    }

    private fun resolveTargetFile(
        importsDir: File,
        fileName: String,
        extension: String
    ): File {
        val rawName = fileName.substringBeforeLast('.', missingDelimiterValue = fileName)
        val sanitizedName = rawName
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .trim('.', ' ', '_', '-')
            .ifBlank { "book" }
        val targetFile = File(importsDir, "$sanitizedName$extension")

        if (!targetFile.exists()) return targetFile

        return File(importsDir, "${sanitizedName}_${UUID.randomUUID()}$extension")
    }

    private companion object {
        val externalImportExtensions = provideExtensions().toSet()
        val mimeTypeExtensions = mapOf(
            "application/epub+zip" to ".epub",
            "application/pdf" to ".pdf",
            "application/x-fictionbook+xml" to ".fb2",
            "application/fb2+xml" to ".fb2",
            "text/plain" to ".txt",
            "text/html" to ".html",
            "text/markdown" to ".md",
            "text/x-markdown" to ".md",
            "audio/mp4" to ".m4b",
            "audio/x-m4b" to ".m4b",
            "audio/x-m4a" to ".m4a",
            "audio/m4a" to ".m4a",
            "audio/mpeg" to ".mp3",
            "audio/mp3" to ".mp3",
            "audio/ogg" to ".ogg",
            "audio/opus" to ".opus",
            "audio/flac" to ".flac",
            "audio/x-flac" to ".flac",
            "audio/aac" to ".aac",
            "audio/wav" to ".wav",
            "audio/x-wav" to ".wav"
        )
    }
}
