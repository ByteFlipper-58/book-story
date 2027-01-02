/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.navigator

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.util.Position
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.settings.components.SettingsCardInnerRadius
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavigatorBottomSheetItem(
    title: String,
    primary: Boolean,
    position: Position,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val spatialDp = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val spatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    val targetTopRadius = when (position) {
        Position.TOP, Position.SOLO -> if (pressed) 16.dp else SettingsCardOuterRadius
        Position.CENTER, Position.BOTTOM -> if (pressed) 12.dp else SettingsCardInnerRadius
    }
    val targetBottomRadius = when (position) {
        Position.BOTTOM, Position.SOLO -> if (pressed) 16.dp else SettingsCardOuterRadius
        Position.TOP, Position.CENTER -> if (pressed) 12.dp else SettingsCardInnerRadius
    }

    val topRadius by animateDpAsState(
        targetValue = targetTopRadius,
        animationSpec = spatialDp,
        label = "NavSheetItemTopRadius"
    )
    val bottomRadius by animateDpAsState(
        targetValue = targetBottomRadius,
        animationSpec = spatialDp,
        label = "NavSheetItemBottomRadius"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spatialFloat,
        label = "NavSheetItemScale"
    )

    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius
    )
    val containerColor = if (primary) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (primary) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        shape = shape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 18.dp, vertical = 17.dp),
            contentAlignment = Alignment.Center
        ) {
            StyledText(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    color = contentColor
                ),
                maxLines = 1
            )
        }
    }
}