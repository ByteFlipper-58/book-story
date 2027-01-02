/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.settings.components.SettingsCardInnerRadius
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius

enum class BookInfoActionPosition {
    START,
    MIDDLE,
    END
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BookInfoLayoutActionsItem(
    modifier: Modifier = Modifier,
    position: BookInfoActionPosition,
    title: String,
    @DrawableRes icon: Int,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val spatialDp = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val spatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    val targetStartRadius = when (position) {
        BookInfoActionPosition.START -> if (pressed) 16.dp else SettingsCardOuterRadius
        BookInfoActionPosition.MIDDLE, BookInfoActionPosition.END -> if (pressed) 12.dp else SettingsCardInnerRadius
    }
    val targetEndRadius = when (position) {
        BookInfoActionPosition.END -> if (pressed) 16.dp else SettingsCardOuterRadius
        BookInfoActionPosition.START, BookInfoActionPosition.MIDDLE -> if (pressed) 12.dp else SettingsCardInnerRadius
    }

    val startRadius by animateDpAsState(
        targetValue = targetStartRadius,
        animationSpec = spatialDp,
        label = "BookInfoActionStartRadius"
    )
    val endRadius by animateDpAsState(
        targetValue = targetEndRadius,
        animationSpec = spatialDp,
        label = "BookInfoActionEndRadius"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spatialFloat,
        label = "BookInfoActionScale"
    )

    val shape = RoundedCornerShape(
        topStart = startRadius,
        bottomStart = startRadius,
        topEnd = endRadius,
        bottomEnd = endRadius
    )
    val mutedError = bookInfoMutedErrorContentColor()
    val containerColor = if (destructive) {
        bookInfoMutedErrorContainerColor()
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val iconTint = if (destructive) mutedError else MaterialTheme.colorScheme.primary
    val labelColor = if (destructive) mutedError else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
        shape = shape,
        color = containerColor,
        contentColor = labelColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                )
                .padding(vertical = 15.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
            StyledText(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = labelColor
                ),
                maxLines = 1
            )
        }
    }
}