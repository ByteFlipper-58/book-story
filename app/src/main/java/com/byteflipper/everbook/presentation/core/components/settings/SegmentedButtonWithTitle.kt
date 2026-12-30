/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.settings
import androidx.compose.ui.res.painterResource

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.ui.ButtonItem
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategoryTitle

/**
 * Connected Material 3 Expressive segmented button group with title.
 *
 * @param modifier Modifier.
 * @param title Title of the buttons.
 * @param buttons [ButtonItem]s.
 * @param enabled Whether button is enabled.
 * @param horizontalPadding Horizontal item padding.
 * @param verticalPadding Vertical item padding.
 * @param preserveFontWeight When true, preserves each [ButtonItem.textStyle] fontWeight (e.g., for font thickness previews).
 * @param onClick OnClick callback.
 */
@Composable
fun SegmentedButtonWithTitle(
    modifier: Modifier = Modifier,
    title: String,
    buttons: List<ButtonItem>,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    preserveFontWeight: Boolean = false,
    onClick: (ButtonItem) -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = verticalPadding)
    ) {
        SettingsSubcategoryTitle(title = title, padding = horizontalPadding)

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.48f),
            contentPadding = PaddingValues(horizontal = horizontalPadding)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    buttons.forEachIndexed { index, buttonItem ->
                        ExpressiveSegmentedPill(
                            button = buttonItem,
                            isFirst = index == 0,
                            isLast = index == buttons.lastIndex,
                            enabled = enabled,
                            preserveFontWeight = preserveFontWeight,
                            onClick = { onClick(buttonItem) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveSegmentedPill(
    button: ButtonItem,
    isFirst: Boolean,
    isLast: Boolean,
    enabled: Boolean,
    preserveFontWeight: Boolean,
    onClick: () -> Unit
) {
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val startRadius by animateDpAsState(
        targetValue = if (isFirst || button.selected) 20.dp else 6.dp,
        animationSpec = spatialSpec,
        label = "SegmentedPillStartRadius"
    )
    val endRadius by animateDpAsState(
        targetValue = if (isLast || button.selected) 20.dp else 6.dp,
        animationSpec = spatialSpec,
        label = "SegmentedPillEndRadius"
    )
    val containerColor by animateColorAsState(
        targetValue = if (button.selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = colorSpec,
        label = "SegmentedPillContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (button.selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "SegmentedPillContent"
    )
    val shape = RoundedCornerShape(
        topStart = startRadius,
        bottomStart = startRadius,
        topEnd = endRadius,
        bottomEnd = endRadius
    )

    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(shape)
            .background(containerColor)
            .clickable(enabled = enabled && !button.selected, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = button.selected,
            enter = expandHorizontally() + scaleIn() + fadeIn(),
            exit = shrinkHorizontally() + scaleOut() + fadeOut()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_done_rounded_24px),
                    contentDescription = stringResource(id = R.string.selected_content_desc),
                    modifier = Modifier.size(16.dp),
                    tint = contentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
        }

        StyledText(
            text = button.title,
            style = button.textStyle.copy(
                fontWeight = if (preserveFontWeight) {
                    button.textStyle.fontWeight
                } else if (button.selected) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Medium
                },
                color = contentColor
            ),
            maxLines = 1
        )
    }
}