/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.pdf_reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.util.LocalActivity
import com.byteflipper.everbook.presentation.reader.ReaderFloatingCircleButton
import com.byteflipper.everbook.presentation.reader.ReaderFloatingTitleCapsule
import com.byteflipper.everbook.presentation.reader.ReaderFloatingTopBarRow
import com.byteflipper.everbook.ui.pdf_reader.PdfReaderEvent

@Composable
fun PdfReaderTopBar(
    book: Book,
    showPdfReadingModeBottomSheet: (PdfReaderEvent.OnShowPdfReadingModeBottomSheet) -> Unit,
    leave: (PdfReaderEvent.OnLeave) -> Unit,
    navigateBack: () -> Unit,
    navigateToBookInfo: () -> Unit
) {
    val activity = LocalActivity.current
    val isPdfFile = book.filePath.endsWith(".pdf", ignoreCase = true)

    ReaderFloatingTopBarRow {
        ReaderFloatingCircleButton(
            icon = R.drawable.ic_arrow_back_rounded_24px,
            contentDescription = stringResource(id = R.string.go_back_content_desc),
            disableOnClick = true,
            onClick = {
                leave(
                    PdfReaderEvent.OnLeave(
                        activity = activity,
                        navigate = navigateBack
                    )
                )
            }
        )

        ReaderFloatingTitleCapsule(
            title = book.title,
            subtitle = stringResource(id = R.string.pdf_reading_mode_original_pdf),
            enabled = true,
            onClick = navigateToBookInfo
        )

        if (isPdfFile) {
            ReaderFloatingCircleButton(
                icon = R.drawable.ic_subject_rounded_24px,
                contentDescription = stringResource(id = R.string.pdf_reading_mode_option),
                onClick = {
                    showPdfReadingModeBottomSheet(
                        PdfReaderEvent.OnShowPdfReadingModeBottomSheet
                    )
                }
            )
        }
    }
}
