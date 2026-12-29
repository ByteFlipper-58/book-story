/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.navigator

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.top_bar.LocalTopBarPillContainerColor
import com.byteflipper.everbook.presentation.core.components.top_bar.TopBarActionIconButton

@Composable
fun NavigatorBackIconButton(
    enabled: Boolean = true,
    disableOnClick: Boolean = true,
    containerColor: Color = LocalTopBarPillContainerColor.current
        ?: MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
    navigateBack: () -> Unit,
) {
    var isClicked by remember { mutableStateOf(false) }

    TopBarActionIconButton(
        icon = R.drawable.ic_arrow_back_rounded_24px,
        contentDescription = stringResource(id = R.string.go_back_content_desc),
        onClick = {
            if (disableOnClick) {
                isClicked = true
            }
            navigateBack()
        },
        modifier = modifier,
        enabled = enabled && !isClicked,
        containerColor = containerColor,
        contentColor = contentColor
    )
}