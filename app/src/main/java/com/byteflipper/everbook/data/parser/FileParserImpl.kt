/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.parser

import android.util.Log
import com.byteflipper.everbook.data.parser.audiobook.AudiobookFileParser
import com.byteflipper.everbook.data.parser.epub.EpubFileParser
import com.byteflipper.everbook.data.parser.fb2.Fb2FileParser
import com.byteflipper.everbook.data.parser.html.HtmlFileParser
import com.byteflipper.everbook.data.parser.pdf.PdfFileParser
import com.byteflipper.everbook.data.parser.txt.TxtFileParser
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.presentation.core.constants.isAudioFileName
import javax.inject.Inject

private const val FILE_PARSER = "File Parser"

class FileParserImpl @Inject constructor(
    private val txtFileParser: TxtFileParser,
    private val pdfFileParser: PdfFileParser,
    private val epubFileParser: EpubFileParser,
    private val fb2FileParser: Fb2FileParser,
    private val htmlFileParser: HtmlFileParser,
    private val audiobookFileParser: AudiobookFileParser,
) : FileParser {

    override suspend fun parse(cachedFile: CachedFile): BookWithCover? {
        if (!cachedFile.canAccess()) {
            Log.e(FILE_PARSER, "File does not exist or no read access is granted.")
            return null
        }

        if (cachedFile.isDirectory || cachedFile.name.isAudioFileName()) {
            return audiobookFileParser.parse(cachedFile)
        }

        val fileFormat = ".${cachedFile.name.substringAfterLast(".")}".lowercase().trim()
        return when (fileFormat) {
            ".pdf" -> {
                pdfFileParser.parse(cachedFile)
            }

            ".epub" -> {
                epubFileParser.parse(cachedFile)
            }

            ".txt" -> {
                txtFileParser.parse(cachedFile)
            }

            ".fb2" -> {
                fb2FileParser.parse(cachedFile)
            }

            ".html" -> {
                htmlFileParser.parse(cachedFile)
            }

            ".htm" -> {
                htmlFileParser.parse(cachedFile)
            }

            ".md" -> {
                txtFileParser.parse(cachedFile)
            }

            else -> {
                Log.e(FILE_PARSER, "Wrong file format, could not find supported extension.")
                null
            }
        }
    }
}