package com.byteflipper.everbook.data.repository

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import java.io.File

internal class BookCoverFiles(app: Application) {
    private val directory = File(app.filesDir, "covers")

    fun write(bitmap: Bitmap): Uri {
        directory.mkdirs()
        val file = File.createTempFile("cover-", ".webp", directory)
        try {
            file.outputStream().buffered().use {
                check(bitmap.copy(Bitmap.Config.RGB_565, false).compress(Bitmap.CompressFormat.WEBP, 20, it))
            }
            return Uri.fromFile(file)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    fun discard(uri: String?) {
        val path = uri?.let(Uri::parse)?.takeIf { it.scheme == "file" }?.path ?: return
        val file = File(path)
        if (file.parentFile == directory) file.delete()
    }
}
