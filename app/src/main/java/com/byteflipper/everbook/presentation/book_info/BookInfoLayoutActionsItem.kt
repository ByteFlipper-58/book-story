/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info
import androidx.compose.ui.res.painterResource
import androidx.annotation.DrawableRes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.StyledText

enum class BookInfoActionPosition {
    START,
    MIDDLE,
    END
}

@Composable
fun BookInfoLayoutActionsItem(
    modifier: Modifier = Modifier,
    position: BookInfoActionPosition,
    title: String,
    @androidx.annotation.DrawableRes icon: Int,
    onClick: () -> Unit
) {
    val shape = remember(position) {
        when (position) {
            BookInfoActionPosition.START -> RoundedCornerShape(
                topEnd = 4.dp,
                bottomEnd = 4.dp
            )

            BookInfoActionPosition.MIDDLE -> RoundedCornerShape(4.dp)

            BookInfoActionPosition.END -> RoundedCornerShape(
                topStart = 4.dp,
                bottomStart = 4.dp
            )
        }
    }

    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { onClick() }
            .padding(vertical = 18.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(id = icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        StyledText(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            maxLines = 1
        )
    }
}