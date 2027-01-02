/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R

/**
 * Checkbox. Has a Circle shape.
 *
 * @param modifier Modifier.
 * @param selected Whether checked or not.
 * @param containerColor Checkmark tint color when selected.
 * @param size Size of the checkbox icon(not the whole checkbox).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CircularCheckbox(
    modifier: Modifier = Modifier,
    selected: Boolean,
    containerColor: Color,
    size: Dp = 22.dp,
    uncheckedContainerColor: Color = Color.Transparent
) {
    val fillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else uncheckedContainerColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "CircularCheckboxFill"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "CircularCheckboxBorder"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.4f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "CircularCheckboxScale"
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "CircularCheckboxAlpha"
    )

    Box(
        modifier = modifier
            .size(size + 8.dp)
            .clip(CircleShape)
            .background(fillColor, CircleShape)
            .border(
                width = 1.5.dp,
                color = borderColor,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check_rounded_24px),
            tint = containerColor,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                    alpha = checkAlpha
                },
            contentDescription = stringResource(id = R.string.checkbox_content_desc)
        )
    }
}