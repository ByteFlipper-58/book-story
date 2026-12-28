/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import javax.inject.Inject

/** Small, bounded notification artwork, not the original potentially multi-megabyte cover. */
@javax.inject.Singleton
class TtsCoverArtLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val artwork = android.util.LruCache<String, ByteArray>(8)

    suspend fun load(uri: Uri?): ByteArray? = withContext(Dispatchers.IO) {
        uri ?: return@withContext null
        val file = uri.path?.takeIf { uri.scheme == null || uri.scheme == "file" }?.let(::File)
        val key = file?.takeIf { it.isFile }?.let { "$uri:${it.lastModified()}:${it.length()}" }
        if (key != null) artwork.get(key)?.let { return@withContext it }
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val options = BitmapFactory.Options().apply {
                inSampleSize = 1
                while (bounds.outWidth / inSampleSize > MAX_SIDE ||
                    bounds.outHeight / inSampleSize > MAX_SIDE
                ) {
                    inSampleSize *= 2
                }
            }
            val bitmap = open(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@runCatching null
            try {
                ByteArrayOutputStream().use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)) null
                    else output.toByteArray().takeIf { it.size <= MAX_BYTES }
                }
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()?.also { if (key != null) artwork.put(key, it) }
    }

    private fun open(uri: Uri): InputStream? = when (uri.scheme) {
        null, "file" -> uri.path?.let { File(it).inputStream() }
        else -> context.contentResolver.openInputStream(uri)
    }

    private companion object {
        const val MAX_SIDE = 512
        const val MAX_BYTES = 200 * 1024
    }
}
