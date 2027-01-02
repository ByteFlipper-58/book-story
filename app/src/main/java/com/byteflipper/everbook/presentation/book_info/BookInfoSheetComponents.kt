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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.util.Position
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.settings.components.SettingsCardInnerRadius
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius

@Immutable
internal data class SegmentedCardMotion(
    val shape: RoundedCornerShape,
    val pressScale: Float
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberVerticalSegmentedCardMotion(
    position: Position,
    pressed: Boolean,
    labelPrefix: String
): SegmentedCardMotion {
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
        label = "${labelPrefix}TopRadius"
    )
    val bottomRadius by animateDpAsState(
        targetValue = targetBottomRadius,
        animationSpec = spatialDp,
        label = "${labelPrefix}BottomRadius"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spatialFloat,
        label = "${labelPrefix}Scale"
    )

    return SegmentedCardMotion(
        shape = RoundedCornerShape(
            topStart = topRadius,
            topEnd = topRadius,
            bottomStart = bottomRadius,
            bottomEnd = bottomRadius
        ),
        pressScale = pressScale
    )
}

@Composable
internal fun bookInfoMutedErrorContentColor(): Color = lerp(
    MaterialTheme.colorScheme.onSurfaceVariant,
    MaterialTheme.colorScheme.error,
    0.58f
)

@Composable
internal fun bookInfoMutedErrorContainerColor(): Color = lerp(
    MaterialTheme.colorScheme.surfaceContainerHigh,
    MaterialTheme.colorScheme.errorContainer,
    0.14f
)

@Composable
internal fun BookInfoSheetHeader(
    title: String,
    @DrawableRes icon: Int,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 2.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            StyledText(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                maxLines = 1
            )
            if (!subtitle.isNullOrBlank()) {
                StyledText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
