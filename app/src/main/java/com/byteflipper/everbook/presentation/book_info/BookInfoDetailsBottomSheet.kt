/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.util.Position
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ExpressiveSheetDragHandle
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.sheetEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.constants.provideExtensions
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.ui.book_info.BookInfoEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookInfoDetailsBottomSheet(
    book: Book,
    showTitleDialog: (BookInfoEvent.OnShowTitleDialog) -> Unit,
    showAuthorDialog: (BookInfoEvent.OnShowAuthorDialog) -> Unit,
    showSeriesDialog: (BookInfoEvent.OnShowSeriesDialog) -> Unit,
    showPathDialog: (BookInfoEvent.OnShowPathDialog) -> Unit,
    dismissBottomSheet: (BookInfoEvent.OnDismissBottomSheet) -> Unit
) {
    val pattern = remember { SimpleDateFormat("HH:mm dd MMM yyyy", Locale.getDefault()) }
    val lastOpened = remember(book.lastOpened) { pattern.format(Date(book.lastOpened ?: 0)) }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow

    val context = LocalContext.current
    val cachedFile = remember(book.filePath) {
        CachedFileCompat.fromFullPath(context, book.filePath)
    }

    val fileSize = remember(cachedFile) {
        if (cachedFile != null && cachedFile.canAccess()) {
            val sizeBytes = cachedFile.size
            val sizeKB = sizeBytes / 1024f
            val sizeMB = sizeKB / 1024f
            when {
                sizeMB >= 1f -> "%.2f MB".format(sizeMB)
                sizeKB > 0f -> "%.2f KB".format(sizeKB)
                else -> ""
            }
        } else {
            ""
        }
    }

    val fileExists = remember(cachedFile, book.isAudiobook) {
        cachedFile.let {
            it != null && it.canAccess() && (
                (book.isAudiobook && it.isDirectory) ||
                    (!it.isDirectory && provideExtensions().any { ext ->
                        it.name.endsWith(ext, ignoreCase = true)
                    })
                )
        }
    }

    ModalBottomSheet(
        modifier = Modifier.fillMaxWidth(),
        containerColor = sheetContainerColor,
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Top) },
        dragHandle = {
            ExpressiveSheetDragHandle(
                topPadding = if (compactHeight) 8.dp else 12.dp,
                bottomPadding = if (compactHeight) 4.dp else 8.dp
            )
        },
        onDismissRequest = {
            dismissBottomSheet(BookInfoEvent.OnDismissBottomSheet)
        },
        sheetGesturesEnabled = true
    ) {
        BookInfoSheetHeader(
            title = stringResource(id = R.string.file_details),
            icon = R.drawable.ic_info_rounded_24px,
            subtitle = book.title
        )

        LazyColumnWithScrollbar(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentPadding = sheetEdgeToEdgeContentPadding(
                top = 4.dp,
                bottom = 20.dp,
                horizontalExtra = SettingsSectionHorizontalPadding
            ),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap)
        ) {
            item(key = "title") {
                BookInfoDetailsBottomSheetItem(
                    icon = R.drawable.ic_menu_book_rounded_24px,
                    label = stringResource(id = R.string.metadata_field_title),
                    text = book.title,
                    position = Position.TOP,
                    editable = true,
                    onEdit = {
                        showTitleDialog(BookInfoEvent.OnShowTitleDialog)
                    }
                )
            }

            item(key = "author") {
                BookInfoDetailsBottomSheetItem(
                    icon = R.drawable.ic_person_rounded_24px,
                    label = stringResource(id = R.string.metadata_field_author),
                    text = book.author.asString(),
                    position = Position.CENTER,
                    editable = true,
                    onEdit = {
                        showAuthorDialog(BookInfoEvent.OnShowAuthorDialog)
                    }
                )
            }

            item(key = "series") {
                BookInfoDetailsBottomSheetItem(
                    icon = R.drawable.ic_auto_stories_rounded_24px,
                    label = stringResource(id = R.string.series),
                    text = book.formattedSeries ?: stringResource(id = R.string.series_not_set),
                    position = Position.BOTTOM,
                    editable = true,
                    onEdit = {
                        showSeriesDialog(BookInfoEvent.OnShowSeriesDialog)
                    }
                )
            }

            item(key = "group_spacer") {
                Spacer(modifier = Modifier.height(10.dp))
            }

            item(key = "file_path") {
                BookInfoDetailsBottomSheetItem(
                    icon = if (fileExists) R.drawable.ic_folder_rounded_24px
                    else R.drawable.ic_warning_rounded_24px,
                    label = stringResource(id = R.string.file_path),
                    text = book.filePath,
                    position = Position.TOP,
                    editable = true,
                    showError = !fileExists,
                    errorMessage = stringResource(id = R.string.error_no_file),
                    onCopy = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("file_path", book.filePath))
                        context.getString(R.string.copied).showToast(context = context)
                    },
                    onEdit = {
                        showPathDialog(BookInfoEvent.OnShowPathDialog)
                    }
                )
            }

            item(key = "last_opened") {
                BookInfoDetailsBottomSheetItem(
                    icon = R.drawable.ic_history_rounded_24px,
                    label = stringResource(id = R.string.file_last_opened),
                    text = if (book.lastOpened != null) lastOpened
                    else stringResource(id = R.string.never),
                    position = Position.CENTER,
                    editable = false
                )
            }

            item(key = "file_size") {
                BookInfoDetailsBottomSheetItem(
                    icon = R.drawable.ic_description_rounded_24px,
                    label = stringResource(id = R.string.file_size),
                    text = fileSize.ifBlank { stringResource(id = R.string.unknown) },
                    position = Position.BOTTOM,
                    editable = false
                )
            }
        }
    }
}