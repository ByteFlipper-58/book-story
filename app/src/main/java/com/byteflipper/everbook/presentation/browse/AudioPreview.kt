/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.audiobook.AudiobookCandidate
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.library.book.BookWithCover
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.domain.util.CoverImage
import com.byteflipper.everbook.ui.browse.AudioEdit
import com.byteflipper.everbook.ui.browse.BrowsePreview
import com.byteflipper.everbook.ui.browse.audioTrackLayout
import com.byteflipper.everbook.ui.browse.moveTrack
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun audioSubtitle(file: SelectableFile): String? {
    val plan = file.audio ?: return null
    return when {
        plan.updateId != null -> stringResource(R.string.audio_import_update)
        plan.confidence < 70 -> stringResource(R.string.audio_import_review)
        else ->
            listOfNotNull(
                    stringResource(R.string.audio_import_tracks, plan.tracks.size),
                    plan.artist,
                )
                .joinToString(" · ")
    }
}

internal fun clock(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
}

private fun <T> List<T>.rotate() = drop(1) + first()

@Composable
internal fun AudioPreview(item: SelectableNullableBook, edit: (AudioEdit) -> Unit) {
    val original = item.audio ?: return
    val parsed = item.data.bookWithCover ?: return
    var open by remember(item) { mutableStateOf(false) }
    val tracks = parsed.audiobookTracks
    val chapters = parsed.audiobookChapters
    val colors = MaterialTheme.colorScheme
    val details =
        stringResource(
            R.string.audio_import_summary,
            tracks.size,
            chapters.size,
            clock(parsed.book.audioDurationMs),
        )
    HorizontalDivider(
        Modifier.padding(horizontal = 16.dp),
        color = colors.outline.copy(alpha = 0.22f),
    )
    Row(
        Modifier.fillMaxWidth()
            .clickable { open = true }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(painterResource(R.drawable.ic_headphones), null, Modifier.size(20.dp), colors.primary)
        Column(Modifier.weight(1f)) {
            if (original.updateId != null || original.confidence < 70) {
                Text(
                    stringResource(
                        if (original.updateId != null) R.string.audio_import_update
                        else R.string.audio_import_review
                    ),
                    color = colors.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.audio_import_open),
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
        )
        Icon(
            painterResource(R.drawable.ic_keyboard_arrow_right_rounded_24px),
            null,
            Modifier.size(20.dp),
            colors.primary,
        )
    }
    if (open) {
        AudioCompositionDialog(original, parsed, details, { open = false }, edit)
    }
}

@Composable
private fun AudioCompositionDialog(
    original: AudiobookCandidate,
    parsed: BookWithCover,
    details: String,
    dismiss: () -> Unit,
    edit: (AudioEdit) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tracks = parsed.audiobookTracks
    val chapters = parsed.audiobookChapters
    var plan by remember(original) { mutableStateOf(original) }
    val cover = plan.covers.firstOrNull()
    val rows =
        remember(plan.root, plan.tracks) {
            audioTrackLayout(
                plan.root.path.takeIf { plan.root.isDirectory },
                plan.tracks.map { it.path },
            )
        }
    var collapsed by remember(original) { mutableStateOf(emptySet<String>()) }
    val artwork by
        produceState(parsed.coverImage, cover) {
            value =
                if (cover == original.covers.firstOrNull()) parsed.coverImage
                else BrowsePreview.cover(cover)
        }
    val byFile = remember(parsed) { chapters.groupBy { tracks.getOrNull(it.trackIndex)?.filePath } }
    val durations = remember(parsed) { tracks.associate { it.filePath to it.durationMs } }
    var chapterTrack by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    fun move(from: Int, to: Int): Boolean {
        val order = plan.tracks.moveTrack(from, to)
        if (order === plan.tracks) return false
        plan = plan.copy(tracks = order)
        return true
    }
    val trackIndices = remember(rows) { rows.withIndex().associate { it.value.key to it.index } }
    val reorder =
        rememberReorderableLazyListState(listState) { from, to ->
            val source = trackIndices[from.key] ?: return@rememberReorderableLazyListState
            val target = trackIndices[to.key] ?: return@rememberReorderableLazyListState
            move(source, target)
        }
    // Hold each file's corner shape until the drag ends.
    val draggingTrack = reorder.isAnyItemDragging
    val edges =
        remember(draggingTrack, if (draggingTrack) null else rows) {
            rows.associate { it.path to it.edges }
        }
    val up = stringResource(R.string.audio_import_up)
    val down = stringResource(R.string.audio_import_down)
    ImportDialog(
        title = stringResource(R.string.audio_import_open),
        showClose = false,
        secondaryAction = {
            if (plan.tracks.size > 1 && plan.updateId == null) {
                ImportSecondaryAction(stringResource(R.string.audio_import_split)) {
                    dismiss()
                    edit(AudioEdit.Split)
                }
            }
        },
        action = stringResource(R.string.audio_import_apply),
        onDismiss = dismiss,
        onAction = {
            dismiss()
            if (plan != original) edit(AudioEdit.Apply(plan))
        },
    ) { bottomInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 8.dp),
        ) {
            item {
                ImportBookHeader(parsed, artwork, plan) { plan = it }
                Text(
                    details,
                    Modifier.padding(start = 6.dp, top = 20.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (plan.tracks.size > 1) {
                    Text(
                        stringResource(R.string.import_drag_hint),
                        Modifier.padding(start = 6.dp, bottom = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            plan.tracks.forEachIndexed { index, file ->
                val row = rows[index]
                val folder = row.disc
                if (folder != null && row.discSize > 0) {
                    item(key = "disc:" + file.path) {
                        DiscHeading(folder, row.discSize, folder !in collapsed) {
                            collapsed =
                                if (folder in collapsed) collapsed - folder else collapsed + folder
                        }
                    }
                }
                if (folder != null && folder in collapsed) return@forEachIndexed
                val key = row.key
                val corners = edges.getValue(file.path)
                val sections = byFile[file.path].orEmpty()
                val multiple = plan.tracks.size > 1
                val showChapters = sections.isNotEmpty() && (!multiple || chapterTrack == file.path)
                item(key = key) {
                    ReorderableItem(reorder, key = key) { dragging ->
                        AudioTrackItem(
                            file = file,
                            rootDirectory = plan.root.path.takeIf { plan.root.isDirectory },
                            folder = folder,
                            index = index,
                            duration = durations[file.path],
                            corners = corners,
                            dragging = dragging,
                            expandable = multiple && sections.size > 1,
                            showChapters = showChapters,
                            toggleChapters = {
                                chapterTrack = if (showChapters) null else file.path
                            },
                        ) {
                            if (multiple) {
                                Icon(
                                    painterResource(R.drawable.ic_drag_handle_rounded_24px),
                                    stringResource(R.string.import_drag_handle),
                                    Modifier.size(48.dp)
                                        .draggableHandle()
                                        .semantics {
                                            customActions = buildList {
                                                if (index > 0)
                                                    add(
                                                        CustomAccessibilityAction(up) {
                                                            move(index, index - 1)
                                                        }
                                                    )
                                                if (index < plan.tracks.lastIndex)
                                                    add(
                                                        CustomAccessibilityAction(down) {
                                                            move(index, index + 1)
                                                        }
                                                    )
                                            }
                                        }
                                        .padding(5.dp)
                                        .background(
                                            if (dragging) colors.surface
                                            else colors.surfaceContainer,
                                            MaterialTheme.shapes.medium,
                                        )
                                        .padding(8.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (showChapters)
                    itemsIndexed(sections) { position, chapter ->
                        val corner by
                            animateDpAsState(
                                when {
                                    position != sections.lastIndex -> 0.dp
                                    corners.bottom -> 24.dp
                                    else -> 4.dp
                                },
                                label = "Chapter bottom",
                            )
                        ChapterRow(
                            title = chapter.title,
                            startMs = chapter.startMs,
                            first = position == 0,
                            last = position == sections.lastIndex,
                            bottomCorner = corner,
                        )
                    }
            }
        }
    }
}

@Composable
private fun AttachmentChoice(icon: Int, label: String, canChange: Boolean, change: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (canChange) Modifier.clickable(onClick = change) else Modifier)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (canChange) Icon(painterResource(R.drawable.ic_swap_horiz_rounded_24px), null)
    }
}

@Composable
private fun ImportBookHeader(
    parsed: BookWithCover,
    artwork: CoverImage?,
    plan: AudiobookCandidate,
    update: (AudiobookCandidate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val cover = plan.covers.firstOrNull()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val image = artwork
        if (image != null) {
            Image(
                image.asImageBitmap(),
                null,
                Modifier.size(48.dp).clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                painterResource(R.drawable.ic_headphones),
                null,
                Modifier.size(44.dp)
                    .background(colors.secondaryContainer, CircleShape)
                    .padding(10.dp),
                tint = colors.onSecondaryContainer,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                parsed.book.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                parsed.book.author.asString(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = colors.onSurfaceVariant,
            )
        }
    }
    if (cover != null || plan.companionBook != null) {
        HorizontalDivider()
        Column {
            cover?.let {
                AttachmentChoice(
                    R.drawable.ic_image_rounded_24px,
                    stringResource(R.string.audio_import_cover, it.name),
                    plan.covers.size > 1,
                ) {
                    update(plan.copy(covers = plan.covers.rotate()))
                }
            }
            plan.companionBook?.let { text ->
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(plan.linkText, role = Role.Checkbox) {
                            update(plan.copy(linkText = it))
                        }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(plan.linkText, null)
                    Text(
                        stringResource(R.string.audio_import_link, text.name),
                        Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
