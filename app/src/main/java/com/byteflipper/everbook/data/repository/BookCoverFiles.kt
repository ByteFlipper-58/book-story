package com.byteflipper.everbook.data.repository

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import java.io.File

internal val coverCompressionFormat: Bitmap.CompressFormat
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        // Android 8-10 only expose the original WebP encoder.
        @Suppress("DEPRECATION")
        Bitmap.CompressFormat.WEBP
    }

internal class BookCoverFiles(app: Application) {
    private val directory = File(app.filesDir, "covers")

    fun write(bitmap: Bitmap, highQuality: Boolean = false): Uri {
        directory.mkdirs()
        val file = File.createTempFile("cover-", ".webp", directory)
        try {
            val prepared = if (highQuality) {
                if (bitmap.config == Bitmap.Config.ARGB_8888 && !bitmap.isRecycled) {
                    bitmap
                } else {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                }
            } else {
                bitmap.copy(Bitmap.Config.RGB_565, false)
            }
            val quality = if (highQuality) 88 else 20
            file.outputStream().buffered().use {
                check(prepared.compress(coverCompressionFormat, quality, it))
            }
            return Uri.fromFile(file)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    /** The transaction returns the old URI only when it replaced the cover. */
    suspend fun replaceForMetadata(bitmap: Bitmap?, commit: suspend (String?) -> String?) {
        val staged = bitmap?.let { write(it, highQuality = true).toString() }
        val previous = try {
            commit(staged)
        } catch (error: Throwable) {
            discard(staged)
            throw error
        }
        discard(previous)
    }

    fun discard(uri: String?) {
        val path = uri?.let(Uri::parse)?.takeIf { it.scheme == "file" }?.path ?: return
        val file = File(path)
        if (file.parentFile == directory) file.delete()
    }
}
