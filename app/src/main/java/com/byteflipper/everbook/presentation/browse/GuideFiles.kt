/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText

@Composable
internal fun GuideFiles(guide: GuideFormat) {
    val title = stringResource(R.string.guide_sample_title)
    val folder =
        when (guide) {
            GuideFormat.BOOK -> stringResource(R.string.guide_books)
            else -> title
        }
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth()) {
            Surface(color = colors.secondaryContainer) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_folder_rounded_24px),
                        null,
                        Modifier.size(24.dp),
                    )
                    StyledText(
                        folder,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    StyledText(
                        stringResource(R.string.guide_sample),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                if (guide != GuideFormat.BOOK) {
                    FileEntry("cover.jpg", R.drawable.ic_image_rounded_24px)
                    FileEntry("description.txt", R.drawable.ic_description_rounded_24px)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                }
                when (guide) {
                    GuideFormat.BOOK ->
                        FileEntry("$title.epub", R.drawable.ic_description_rounded_24px)
                    GuideFormat.SINGLE -> FileEntry("$title.m4b")
                    GuideFormat.TRACKS ->
                        listOf("01.mp3", "02.mp3", "03.mp3").forEach { FileEntry(it) }
                    GuideFormat.DISCS ->
                        for (disc in 1..2) {
                            FileEntry("CD$disc", R.drawable.ic_folder_rounded_24px)
                            FileEntry("01.mp3", nested = true)
                            FileEntry("02.mp3", nested = true, last = true)
                        }
                }
            }
        }
    }
}

@Composable
private fun FileEntry(
    name: String,
    icon: Int = R.drawable.ic_headphones,
    nested: Boolean = false,
    last: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (nested) {
            Spacer(
                Modifier.size(24.dp, 40.dp).drawBehind {
                    val x = center.x
                    val end = if (last) center.y else size.height
                    drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, end), 1.5.dp.toPx())
                    drawLine(
                        colors.outlineVariant,
                        center,
                        Offset(size.width, center.y),
                        1.5.dp.toPx(),
                    )
                }
            )
        }
        val directory = icon == R.drawable.ic_folder_rounded_24px
        Icon(
            painterResource(icon),
            null,
            Modifier.size(24.dp),
            if (directory) colors.primary else colors.onSurfaceVariant,
        )
        StyledText(
            name,
            Modifier.weight(1f),
            style =
                if (directory) MaterialTheme.typography.titleSmall
                else MaterialTheme.typography.bodyMedium,
        )
    }
}
