/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.ui.ButtonItem
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategoryTitle

/**
 * Chips with title. Use list of [ButtonItem]s to display chips.
 */
@Composable
fun ChipsWithTitle(
    modifier: Modifier = Modifier,
    title: String,
    chips: List<ButtonItem>,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    scrollHorizontally: Boolean = false,
    onClick: (ButtonItem) -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) {
        SettingsSubcategoryTitle(title = title, padding = 0.dp)
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = if (scrollHorizontally) {
                Modifier.horizontalScroll(rememberScrollState())
            } else Modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = {
                chips.forEach { item ->
                    FilterChip(
                        modifier = Modifier.height(38.dp),
                        selected = item.selected,
                        shape = if (item.selected) CircleShape else RoundedCornerShape(12.dp),
                        leadingIcon = if (item.selected) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_done_rounded_24px),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = null,
                        label = {
                            StyledText(
                                text = item.title,
                                style = item.textStyle.copy(
                                    fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        },
                        onClick = { onClick(item) },
                    )
                }
            },
        )
    }
}
