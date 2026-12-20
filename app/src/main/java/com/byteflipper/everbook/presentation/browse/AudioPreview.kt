package com.byteflipper.everbook.presentation.browse

import com.byteflipper.everbook.ui.browse.BrowsePreview
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.browse.SelectableFile
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.ui.browse.AudioEdit

@Composable
internal fun audioSubtitle(file: SelectableFile): String? {
    val plan = file.audio ?: return null
    return when {
        plan.updateId != null -> stringResource(R.string.audio_import_update)
        plan.confidence < 70 -> stringResource(R.string.audio_import_review)
        else -> listOfNotNull(stringResource(R.string.audio_import_tracks, plan.tracks.size),
            plan.artist).joinToString(" · ")
    }
}

private fun clock(ms: Long): String {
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
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        parsed.coverImage?.let {
            Image(it.asImageBitmap(), null, Modifier.size(44.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            if (original.updateId != null || original.confidence < 70) {
                Text(stringResource(if (original.updateId != null) R.string.audio_import_update
                    else R.string.audio_import_review), color = MaterialTheme.colorScheme.primary)
            }
            Text(stringResource(R.string.audio_import_summary, tracks.size, chapters.size,
                clock(parsed.book.audioDurationMs)), style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.audio_import_open)) }
    }
    if (!open) return
    var plan by remember(original) { mutableStateOf(original) }
    val cover = plan.covers.firstOrNull()
    val note = plan.descriptions.firstOrNull()
    val artwork by produceState(parsed.coverImage, cover) {
        value = if (cover == original.covers.firstOrNull()) parsed.coverImage
            else BrowsePreview.cover(cover)
    }
    val summary by produceState(parsed.book.description, note) {
        value = if (note == original.descriptions.firstOrNull()) parsed.book.description
            else BrowsePreview.description(note)
    }
    val byFile = remember(parsed) { chapters.groupBy { tracks[it.trackIndex].filePath } }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(parsed.book.title, maxLines = 2) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                item {
                    artwork?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(132.dp)) }
                    summary?.let { Text(it, maxLines = 5) }
                    plan.covers.firstOrNull()?.let { file ->
                        TextButton(enabled = plan.covers.size > 1, onClick = {
                            plan = plan.copy(covers = plan.covers.rotate())
                        }) { Text(stringResource(R.string.audio_import_cover, file.name)) }
                    }
                    plan.descriptions.firstOrNull()?.let { file ->
                        TextButton(enabled = plan.descriptions.size > 1, onClick = {
                            plan = plan.copy(descriptions = plan.descriptions.rotate())
                        }) { Text(stringResource(R.string.audio_import_description, file.name)) }
                    }
                    plan.companionBook?.let { text ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(plan.linkText, { plan = plan.copy(linkText = it) })
                            Text(stringResource(R.string.audio_import_link, text.name))
                        }
                    }
                }
                itemsIndexed(plan.tracks, key = { _, file -> file.path }) { index, file ->
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val label = file.path.removePrefix(plan.root.path + "/").let {
                            if (plan.root.isDirectory) it else file.name
                        }
                        Text(label, Modifier.weight(1f).padding(vertical = 8.dp))
                        if (plan.tracks.size > 1) {
                            for (delta in listOf(-1, 1)) {
                                val desc = stringResource(if (delta < 0) R.string.audio_import_up else R.string.audio_import_down)
                                IconButton(
                                    enabled = index + delta in plan.tracks.indices,
                                    modifier = Modifier.semantics { contentDescription = desc },
                                    onClick = {
                                        val order = plan.tracks.toMutableList()
                                        order.add(index + delta, order.removeAt(index))
                                        plan = plan.copy(tracks = order)
                                    }
                                ) { Text(if (delta < 0) "↑" else "↓", style = MaterialTheme.typography.titleLarge) }
                            }
                        }
                    }
                    byFile[file.path].orEmpty().forEach { chapter ->
                        Text(clock(chapter.startMs) + "  " + chapter.title, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                open = false
                if (plan != original) edit(AudioEdit.Apply(plan))
            }) { Text(stringResource(R.string.audio_import_apply)) }
        },
        dismissButton = {
            if (plan.tracks.size > 1 && plan.updateId == null) {
                TextButton(onClick = { open = false; edit(AudioEdit.Split) }) {
                    Text(stringResource(R.string.audio_import_split))
                }
            }
        }
    )
}
