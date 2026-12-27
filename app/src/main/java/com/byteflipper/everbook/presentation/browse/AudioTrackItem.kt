/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.file.CachedFile
import com.byteflipper.everbook.ui.browse.TrackEdges

@Composable
internal fun AudioTrackItem(
    file: CachedFile,
    rootDirectory: String?,
    folder: String?,
    index: Int,
    duration: Long?,
    corners: TrackEdges,
    dragging: Boolean,
    expandable: Boolean,
    showChapters: Boolean,
    toggleChapters: () -> Unit,
    dragHandle: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val neutral = colors.surfaceContainerHighest
    val gray = (neutral.red + neutral.green + neutral.blue) / 3f
    val lifted = lerp(neutral, Color(gray, gray, gray), 0.85f)
    val top by animateDpAsState(if (corners.top) 24.dp else 4.dp, label = "Track top")
    val bottom by
        animateDpAsState(
            if (corners.bottom && !showChapters) 24.dp else 4.dp,
            label = "Track bottom",
        )
    Surface(
        modifier = Modifier.padding(vertical = 1.5.dp),
        color = if (dragging) lifted else colors.surfaceContainerLow,
        shape = RoundedCornerShape(top, top, bottom, bottom),
        shadowElevation = if (dragging) 4.dp else 0.dp,
    ) {
        Column {
            val toggle = if (expandable) Modifier.clickable(onClick = toggleChapters) else Modifier
            Row(
                Modifier.fillMaxWidth()
                    .then(toggle)
                    .heightIn(min = if (folder == null) 68.dp else 56.dp)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val number = (index + 1).toString().padStart(2, '0')

                if (folder != null) {
                    Box(
                        Modifier.defaultMinSize(minWidth = 30.dp, minHeight = 30.dp)
                            .background(colors.surfaceContainerHigh, CircleShape)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            number,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Text(
                        file.name,
                        Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (expandable) DisclosureArrow(showChapters)
                    duration?.let { TrackTime(it) }
                } else {
                    Text(
                        number,
                        Modifier.widthIn(min = 40.dp).padding(end = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        val label =
                            if (rootDirectory != null) file.path.removePrefix(rootDirectory + "/")
                            else file.name
                        Text(
                            label,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        duration?.let {
                            Text(
                                clock(it),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    if (expandable) DisclosureArrow(showChapters)
                }
                dragHandle()
            }
        }
    }
}

@Composable
private fun DisclosureArrow(expanded: Boolean) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "Disclosure")
    Icon(
        painterResource(R.drawable.ic_keyboard_arrow_down_rounded_24px),
        null,
        Modifier.size(20.dp).graphicsLayer { rotationZ = rotation },
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun DiscHeading(name: String, count: Int, expanded: Boolean, toggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bottom = if (expanded) 4.dp else 24.dp
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 1.5.dp),
        shape = RoundedCornerShape(24.dp, 24.dp, bottom, bottom),
        color = colors.surfaceContainerHigh,
        onClick = toggle,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_guide_discs),
                null,
                Modifier.size(22.dp),
                tint = colors.primary,
            )
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.audio_import_tracks, count),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            DisclosureArrow(expanded)
        }
    }
}

@Composable
internal fun ChapterRow(
    title: String,
    startMs: Long,
    first: Boolean,
    last: Boolean,
    bottomCorner: Dp,
) {
    val colors = MaterialTheme.colorScheme
    val top = if (first) 4.dp else 0.dp
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    colors.surfaceContainerLow,
                    RoundedCornerShape(top, top, bottomCorner, bottomCorner),
                )
                .padding(top = if (first) 6.dp else 0.dp, bottom = if (last) 6.dp else 0.dp)
                .drawBehind {
                    val inset = 24.dp.toPx()
                    val x =
                        if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset
                    val point = Offset(x, center.y)
                    val line = colors.outlineVariant
                    if (!first) drawLine(line, Offset(x, 0f), point, 1.5.dp.toPx())
                    if (!last) drawLine(line, point, Offset(x, size.height), 1.5.dp.toPx())
                    drawCircle(colors.surfaceContainerLow, 6.dp.toPx(), point)
                    drawCircle(colors.primary, 3.dp.toPx(), point)
                }
                .heightIn(min = 46.dp)
                .padding(start = 44.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TrackTime(startMs)
    }
}

@Composable
private fun TrackTime(ms: Long) {
    val time = if (ms >= 3_600_000L) clock(ms) else "%02d:%02d".format(ms / 60_000, ms / 1000 % 60)
    Text(
        text = time,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
    )
}
