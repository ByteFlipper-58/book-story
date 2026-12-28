/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@Composable
fun BookInfoLayoutActions(
    showMoveDialog: (BookInfoEvent.OnShowMoveDialog) -> Unit = {},
    showCategoriesDialog: (BookInfoEvent.OnShowCategoriesDialog) -> Unit,
    showMetadataSearchBottomSheet: (BookInfoEvent.OnShowMetadataSearchBottomSheet) -> Unit,
    showDeleteDialog: (BookInfoEvent.OnShowDeleteDialog) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(MaterialTheme.shapes.large),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BookInfoLayoutActionsItem(
            modifier = Modifier.weight(1f),
            position = BookInfoActionPosition.START,
            title = stringResource(id = R.string.move),
            icon = R.drawable.ic_move_up_rounded_24px,
            onClick = {
                showCategoriesDialog(BookInfoEvent.OnShowCategoriesDialog)
            }
        )

        BookInfoLayoutActionsItem(
            modifier = Modifier.weight(1f),
            position = BookInfoActionPosition.MIDDLE,
            title = stringResource(id = R.string.find_metadata_action),
            icon = R.drawable.ic_cloud_download_rounded_24px,
            onClick = {
                showMetadataSearchBottomSheet(BookInfoEvent.OnShowMetadataSearchBottomSheet)
            }
        )

        BookInfoLayoutActionsItem(
            modifier = Modifier.weight(1f),
            position = BookInfoActionPosition.END,
            title = stringResource(id = R.string.delete),
            icon = R.drawable.ic_delete_rounded_24px,
            onClick = {
                showDeleteDialog(BookInfoEvent.OnShowDeleteDialog)
            }
        )
    }
}