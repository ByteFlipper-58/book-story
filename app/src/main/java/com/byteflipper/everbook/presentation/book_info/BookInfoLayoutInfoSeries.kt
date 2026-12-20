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
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.util.noRippleClickable
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@Composable
fun BookInfoLayoutInfoSeries(
    book: Book,
    showSeriesDialog: (BookInfoEvent.OnShowSeriesDialog) -> Unit
) {
    val seriesText = book.formattedSeries ?: return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_auto_stories_rounded_24px),
            contentDescription = stringResource(id = R.string.series),
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        StyledText(
            text = seriesText,
            modifier = Modifier
                .fillMaxWidth()
                .noRippleClickable(
                    onClick = {
                        showSeriesDialog(BookInfoEvent.OnShowSeriesDialog)
                    },
                    onLongClick = {
                        showSeriesDialog(BookInfoEvent.OnShowSeriesDialog)
                    }
                ),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.primary
            ),
            maxLines = 1
        )
    }
}
