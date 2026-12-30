/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.presentation.core.components.common.StyledText

@Composable
fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    StyledText(
        text = title,
        modifier = modifier.padding(
            start = 24.dp,
            end = 24.dp,
            top = 20.dp,
            bottom = 8.dp
        ),
        style = MaterialTheme.typography.titleSmall.copy(
            lineBreak = LineBreak.Heading,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    )
}

@Composable
fun SettingsSubcategoryTitle(
    modifier: Modifier = Modifier,
    title: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    padding: Dp = 16.dp
) {
    StyledText(
        text = title,
        modifier = modifier.padding(horizontal = padding),
        style = TextStyle(
            lineBreak = LineBreak.Heading,
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            color = color
        )
    )
}