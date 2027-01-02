/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.presentation.core.components.common.CircularCheckbox
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.constants.isAudioFileName
import com.byteflipper.everbook.ui.theme.DefaultTransition

private val BrowseGridIconBadgeShape = RoundedCornerShape(16.dp)

@Composable
fun BrowseGridFileItem(file: SelectableFile, hasSelectedItems: Boolean) {
    val lastModified = remember(file.data.lastModified) {
        formatBrowseModifiedDate(file.data.lastModified, includeTime = false)
    }
    val fileSize = remember(file.data.size) {
        formatBrowseFileSize(file.data.size, compact = true)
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            if (formatLabel != null) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart),
                    shape = CircleShape,
                    color = if (file.selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    StyledText(
                        text = formatLabel,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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

            DefaultTransition(
                visible = hasSelectedItems,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                CircularCheckbox(
                    selected = file.selected,
                    containerColor = MaterialTheme.colorScheme.onPrimary,
                    size = 15.dp
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(54.dp),
                shape = BrowseGridIconBadgeShape,
                color = badgeBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            if (isAudio) R.drawable.ic_headphones
                            else R.drawable.ic_menu_book_rounded_24px
                        ),
                        contentDescription = stringResource(id = R.string.file_icon_content_desc),
                        modifier = Modifier.size(26.dp),
                        tint = badgeTint
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        StyledText(
            text = file.audio?.title ?: file.data.name,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            ),
            minLines = 2,
            maxLines = 2
        )

        Spacer(modifier = Modifier.height(4.dp))

        StyledText(
            text = audioSubtitle(file) ?: "$fileSize · $lastModified",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
                color = secondaryColor,
                textAlign = TextAlign.Center
            ),
            maxLines = 1
        )
    }
}