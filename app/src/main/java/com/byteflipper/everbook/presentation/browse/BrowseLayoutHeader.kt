/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseLayoutHeader(
    header: String,
    pinned: Boolean,
    fileCount: Int,
    isFirst: Boolean,
    compactBottom: Boolean = false,
    pin: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val badgeContainerColor by animateColorAsState(
        targetValue = if (pinned) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "BrowseHeaderBadgeBg"
    )
    val badgeIconColor by animateColorAsState(
        targetValue = if (pinned) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "BrowseHeaderBadgeIcon"
    )
    val pinContainerColor by animateColorAsState(
        targetValue = if (pinned) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "BrowseHeaderPinBg"
    )
    val pinIconColor by animateColorAsState(
        targetValue = if (pinned) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "BrowseHeaderPinIcon"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 4.dp,
                end = 2.dp,
                top = if (isFirst) 6.dp else 18.dp,
                bottom = if (compactBottom) 2.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.size(30.dp),
            shape = CircleShape,
            color = badgeContainerColor
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = badgeIconColor
                )
            }
        }

        StyledText(
            text = header,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall.copy(
                lineBreak = LineBreak.Heading,
                fontWeight = FontWeight.SemiBold,
                color = if (pinned) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            ),
            maxLines = 2
        )

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            StyledText(
                text = fileCount.toString(),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 1
            )
        }

        Surface(
            modifier = Modifier.size(34.dp),
            shape = CircleShape,
            color = pinContainerColor
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pin()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (pinned) R.drawable.ic_push_pin_filled_rounded_24px
                        else R.drawable.ic_push_pin_rounded_24px
                    ),
                    contentDescription = stringResource(R.string.pin_content_desc),
                    modifier = Modifier.size(17.dp),
                    tint = pinIconColor
                )
            }
        }
    }
}