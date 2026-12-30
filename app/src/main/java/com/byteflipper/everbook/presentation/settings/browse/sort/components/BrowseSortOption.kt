/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:Suppress("FunctionName")

package com.byteflipper.everbook.presentation.settings.browse.sort.components
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.display.BrowseSortOrder
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.main.MainModel

fun LazyListScope.BrowseSortOption() {
    items(BrowseSortOrder.entries, key = { it.name }) {
        val mainModel = hiltViewModel<MainModel>()
        val state = mainModel.state.collectAsStateWithLifecycle()

        BrowseSortOptionItem(
            item = it,
            isSelected = state.value.browseSortOrder == it,
            isDescending = state.value.browseSortOrderDescending
        ) {
            if (state.value.browseSortOrder == it) {
                mainModel.onEvent(
                    MainEvent.OnChangeBrowseSortOrderDescending(
                        !state.value.browseSortOrderDescending
                    )
                )
            } else {
                mainModel.onEvent(MainEvent.OnChangeBrowseSortOrderDescending(true))
                mainModel.onEvent(MainEvent.OnChangeBrowseSortOrder(it.name))
            }
        }
    }
}

@Composable
private fun BrowseSortOptionItem(
    item: BrowseSortOrder,
    isSelected: Boolean,
    isDescending: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = if (isDescending) painterResource(R.drawable.ic_arrow_downward_rounded_24px)
            else painterResource(R.drawable.ic_arrow_upward_rounded_24px),
            contentDescription = stringResource(id = R.string.sort_order_content_desc),
            modifier = Modifier.size(22.dp),
            tint = if (isSelected) MaterialTheme.colorScheme.primary
            else Color.Transparent
        )
        Spacer(modifier = Modifier.width(16.dp))

        StyledText(
            text = stringResource(
                when (item) {
                    BrowseSortOrder.NAME -> R.string.browse_sort_order_name
                    BrowseSortOrder.FILE_FORMAT -> R.string.browse_sort_order_file_format
                    BrowseSortOrder.LAST_MODIFIED -> R.string.browse_sort_order_last_modified
                    BrowseSortOrder.FILE_SIZE -> R.string.browse_sort_order_file_size
                }
            ),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            ),
            maxLines = 1
        )
    }
}