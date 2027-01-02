/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.constants.isAudioFileName

private val BrowseListBadgeShape = RoundedCornerShape(14.dp)

@Composable
fun RowScope.BrowseListFileItem(file: SelectableFile) {
    val lastModified = remember(file.data.lastModified) {
        formatBrowseModifiedDate(file.data.lastModified, includeTime = true)
    }
    val fileSize = remember(file.data.size) {
        formatBrowseFileSize(file.data.size, compact = false)
    }
    val isAudio = remember(file.data.isDirectory, file.data.name) {
        file.data.isDirectory || file.data.name.isAudioFileName()
    }
    val formatLabel = remember(file.data.isDirectory, file.data.name) {
        extractBrowseFormatLabel(file)
    }

    val titleColor = if (file.selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = if (file.selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeBg = when {
        file.selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        isAudio -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeTint = when {
        file.selected -> MaterialTheme.colorScheme.onPrimaryContainer
        isAudio -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = BrowseListBadgeShape,
            color = badgeBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(
                        if (isAudio) R.drawable.ic_headphones
                        else R.drawable.ic_menu_book_rounded_24px
                    ),
                    contentDescription = stringResource(id = R.string.file_icon_content_desc),
                    modifier = Modifier.size(22.dp),
                    tint = badgeTint
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(verticalArrangement = Arrangement.Center) {
            StyledText(
                text = file.audio?.title ?: file.data.name,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    lineHeight = 19.sp
                ),
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (formatLabel != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (file.selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        StyledText(
                            text = formatLabel,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (file.selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            maxLines = 1
                        )
                    }
                }
                StyledText(
                    text = audioSubtitle(file) ?: "$fileSize · $lastModified",
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        color = secondaryColor
                    ),
                    maxLines = 1
                )
            }
        }
    }
}