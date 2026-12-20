/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.domain.file

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.anggrayudi.storage.file.DocumentFileCompat
import com.anggrayudi.storage.file.getAbsolutePath
import java.io.File

object CachedFileCompat {
    // A SAF document can be addressed directly or via an authorized parent tree.
    fun identity(uri: Uri): String {
        if (uri.scheme == "content") {
            val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (id != null) return DocumentsContract.buildDocumentUri(requireNotNull(uri.authority), id).toString()
        }
        return uri.toString()
    }

    fun fromUri(context: Context, uri: Uri, builder: CachedFileBuilder? = null): CachedFile {
        return CachedFile(
            context = context,
            uri = when {
                DocumentsContract.isDocumentUri(context, uri) -> uri

                DocumentsContract.isTreeUri(uri) -> {
                    DocumentsContract.buildDocumentUriUsingTree(
                        uri,
                        DocumentsContract.getTreeDocumentId(uri)
                    )
                }

                else -> uri
            },
            builder = builder
        )
    }

    fun fromFullPath(
        context: Context,
        path: String,
        builder: CachedFileBuilder? = null
    ): CachedFile? {
        if (path.startsWith("content://")) {
            val contentUri = Uri.parse(path)
            val cached = fromUri(context = context, uri = contentUri, builder = builder)
            return cached.takeIf { it.canAccess() }
        }

        val resolvedPath = if (path.startsWith("file://")) {
            Uri.parse(path).path.orEmpty()
        } else {
            path
        }

        val localFile = File(resolvedPath)
        if (localFile.exists() && localFile.canRead()) {
            return CachedFile(
                context = context,
                uri = Uri.fromFile(localFile),
                builder = builder ?: build(
                    name = localFile.name,
                    path = localFile.absolutePath,
                    size = localFile.length(),
                    lastModified = localFile.lastModified(),
                    isDirectory = localFile.isDirectory
                )
            )
        }

        val uri = try {
            val storageId = DocumentFileCompat.getStorageId(context, path)
            if (storageId.isBlank()) throw NullPointerException("Could not get storageId.")

            val basePath = DocumentFileCompat.getBasePath(context, path)
            if (basePath.isBlank()) throw NullPointerException("Could not get basePath.")

            val parentUri = context.contentResolver.persistedUriPermissions.find {
                try {
                    val persistedUri = DocumentFileCompat.fromUri(context, it.uri)
                    val persistedUriPath = persistedUri?.getAbsolutePath(context)

                    return@find !(persistedUri == null ||
                            !persistedUri.canRead() ||
                            persistedUriPath.isNullOrBlank() ||
                            !path.startsWith(persistedUriPath, ignoreCase = true))
                } catch (e: Exception) {
                    e.printStackTrace()
                    return@find false
                }
            }?.uri
            if (parentUri == null) throw NullPointerException("Could not get parentUri.")

            DocumentsContract.buildDocumentUriUsingTree(parentUri, "$storageId:$basePath")
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }

        val cachedFile = CachedFile(
            context = context,
            uri = when {
                DocumentsContract.isDocumentUri(context, uri) -> uri

                DocumentsContract.isTreeUri(uri) -> {
                    DocumentsContract.buildDocumentUriUsingTree(
                        uri,
                        DocumentsContract.getTreeDocumentId(uri)
                    )
                }

                else -> uri
            },
            builder = builder
        )

        if (!cachedFile.canAccess()) return null
        return cachedFile
    }

    fun build(
        name: String? = null,
        path: String? = null,
        size: Long? = null,
        lastModified: Long? = null,
        isDirectory: Boolean? = null
    ): CachedFileBuilder {
        return CachedFileBuilder(
            name = name,
            path = path,
            size = size,
            lastModified = lastModified,
            isDirectory = isDirectory
        )
    }
}
