/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@Composable
fun BookInfoChangeCoverBottomSheet(
    book: Book,
    canResetCover: Boolean,
    showMetadataSearchBottomSheet: (BookInfoEvent.OnShowMetadataSearchBottomSheet) -> Unit,
    changeCover: (BookInfoEvent.OnChangeCover) -> Unit,
    resetCover: (BookInfoEvent.OnResetCover) -> Unit,
    deleteCover: (BookInfoEvent.OnDeleteCover) -> Unit,
    checkCoverReset: (BookInfoEvent.OnCheckCoverReset) -> Unit,
    dismissBottomSheet: (BookInfoEvent.OnDismissBottomSheet) -> Unit
) {
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                changeCover(
                    BookInfoEvent.OnChangeCover(
                        uri = uri,
                        context = context
                    )
                )
            }
        }
    )

    LaunchedEffect(Unit) {
        checkCoverReset(BookInfoEvent.OnCheckCoverReset)
    }

    ModalBottomSheet(
        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = {
            dismissBottomSheet(BookInfoEvent.OnDismissBottomSheet)
        },
        sheetGesturesEnabled = true
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            if (canResetCover) {
                item {
                    BookInfoChangeCoverBottomSheetItem(
                        icon = R.drawable.ic_settings_backup_restore_rounded_24px,
                        text = stringResource(id = R.string.reset_cover),
                        description = stringResource(id = R.string.reset_cover_desc)
                    ) {
                        resetCover(
                            BookInfoEvent.OnResetCover(
                                context = context
                            )
                        )
                    }
                }
            }

            item {
                BookInfoChangeCoverBottomSheetItem(
                    icon = R.drawable.ic_cloud_download_rounded_24px,
                    text = stringResource(id = R.string.find_cover_online),
                    description = stringResource(id = R.string.find_cover_online_desc)
                ) {
                    showMetadataSearchBottomSheet(BookInfoEvent.OnShowMetadataSearchBottomSheet)
                }
            }

            item {
                BookInfoChangeCoverBottomSheetItem(
                    icon = R.drawable.ic_image_search_rounded_24px,
                    text = stringResource(id = R.string.change_cover),
                    description = stringResource(id = R.string.change_cover_desc)
                ) {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }

            if (book.coverImage != null) {
                item {
                    BookInfoChangeCoverBottomSheetItem(
                        icon = R.drawable.ic_hide_image_rounded_24px,
                        text = stringResource(id = R.string.delete_cover),
                        description = stringResource(id = R.string.delete_cover_desc)
                    ) {
                        deleteCover(
                            BookInfoEvent.OnDeleteCover(
                                context = context
                            )
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}