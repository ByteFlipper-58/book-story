/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.navigator

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.Tooltip

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavigatorBackIconButton(
    enabled: Boolean = true,
    disableOnClick: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
    navigateBack: () -> Unit,
) {
    var isClicked by remember { mutableStateOf(false) }
    val description = stringResource(id = R.string.go_back_content_desc)

    Tooltip(text = description, enabled = enabled) {
        FilledTonalIconButton(
            onClick = {
                if (disableOnClick) {
                    isClicked = true
                }
                navigateBack()
            },
            shapes = IconButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(12.dp)
            ),
            modifier = modifier
                .padding(horizontal = 4.dp)
                .size(40.dp)
                .focusProperties {
                    canFocus = false
                },
            enabled = enabled && !isClicked,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = containerColor,
                contentColor = contentColor
            )
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_arrow_back_rounded_24px),
                contentDescription = description,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}