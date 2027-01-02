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
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.util.Position
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ExpressiveSheetDragHandle
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.sheetEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

private data class CoverSheetAction(
    val key: String,
    @DrawableRes val icon: Int,
    val title: String,
    val description: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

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
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow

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

    val resetTitle = stringResource(id = R.string.reset_cover)
    val resetDesc = stringResource(id = R.string.reset_cover_desc)
    val findOnlineTitle = stringResource(id = R.string.find_cover_online)
    val findOnlineDesc = stringResource(id = R.string.find_cover_online_desc)
    val pickTitle = stringResource(id = R.string.change_cover)
    val pickDesc = stringResource(id = R.string.change_cover_desc)
    val deleteTitle = stringResource(id = R.string.delete_cover)
    val deleteDesc = stringResource(id = R.string.delete_cover_desc)

    val actions = buildList {
        if (canResetCover) {
            add(
                CoverSheetAction(
                    key = "reset_cover",
                    icon = R.drawable.ic_settings_backup_restore_rounded_24px,
                    title = resetTitle,
                    description = resetDesc,
                    onClick = {
                        resetCover(BookInfoEvent.OnResetCover(context = context))
                    }
                )
            )
        }
        add(
            CoverSheetAction(
                key = "find_online",
                icon = R.drawable.ic_cloud_download_rounded_24px,
                title = findOnlineTitle,
                description = findOnlineDesc,
                onClick = {
                    showMetadataSearchBottomSheet(BookInfoEvent.OnShowMetadataSearchBottomSheet)
                }
            )
        )
        add(
            CoverSheetAction(
                key = "pick_photo",
                icon = R.drawable.ic_image_search_rounded_24px,
                title = pickTitle,
                description = pickDesc,
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
        )
        if (book.coverImage != null) {
            add(
                CoverSheetAction(
                    key = "delete_cover",
                    icon = R.drawable.ic_hide_image_rounded_24px,
                    title = deleteTitle,
                    description = deleteDesc,
                    destructive = true,
                    onClick = {
                        deleteCover(BookInfoEvent.OnDeleteCover(context = context))
                    }
                )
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
            title = pickTitle,
            icon = R.drawable.ic_image_rounded_24px
        )

        LazyColumn(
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
            itemsIndexed(
                items = actions,
                key = { _, action -> action.key }
            ) { index, action ->
                val position = when {
                    actions.size <= 1 -> Position.SOLO
                    index == 0 -> Position.TOP
                    index == actions.lastIndex -> Position.BOTTOM
                    else -> Position.CENTER
                }
                BookInfoChangeCoverBottomSheetItem(
                    icon = action.icon,
                    text = action.title,
                    description = action.description,
                    position = position,
                    destructive = action.destructive,
                    onClick = action.onClick
                )
            }
        }
    }
}