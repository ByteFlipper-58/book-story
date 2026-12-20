package com.byteflipper.everbook.presentation.audiobook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.ui.audiobook.AudioFileAction
import com.byteflipper.everbook.ui.audiobook.AudioToolsState
import com.byteflipper.everbook.ui.audiobook.AudioToolAction
import com.byteflipper.everbook.ui.audiobook.AudiobookPlayerState
import androidx.compose.foundation.lazy.items

@Composable
internal fun AudioFilesButton(onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(40.dp)) {
        Icon(painterResource(R.drawable.ic_more_vert_rounded_24px), stringResource(R.string.audio_tools))
    }
}

@Composable
internal fun AudioFilesDialog(
    state: AudiobookPlayerState,
    tools: AudioToolsState,
    manage: (AudioFileAction) -> Unit,
    tool: (AudioToolAction) -> Unit,
    read: (Int) -> Unit,
    dismiss: () -> Unit
) {
    val bookId = state.book.id
    var pairing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pairing) { if (pairing) tool(AudioToolAction.LoadChoices) }
    fun runTool(action: AudioToolAction) {
        tool(action)
        dismiss()
    }
    var reorder by rememberSaveable { mutableStateOf(false) }
    var restore by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var order by remember(tools.tracks) { mutableStateOf(tools.tracks.indices.toList()) }
    fun perform(action: AudioFileAction) {
        submitted = true
        manage(action)
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) perform(AudioFileAction.Export(it))
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) perform(AudioFileAction.Restore(it))
    }
    val enabled = !tools.busy && tools.tracks.isNotEmpty()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(if (reorder) R.string.audio_order else R.string.audio_tools)) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                if (tools.busy) {
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                } else if (pairing) {
                    if (tools.choices.isEmpty()) item { Text(stringResource(R.string.audio_no_text)) }
                    items(tools.choices, key = { it.id }) { book ->
                        TextButton(onClick = { runTool(AudioToolAction.PairWith(book.id)) }) {
                            Text(book.title)
                        }
                    }
                } else if (restore) {
                    item { Text(stringResource(R.string.audio_overwrite)) }
                } else if (reorder) {
                    itemsIndexed(order, key = { _, id -> id }) { index, id ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tools.tracks[id].title, Modifier.weight(1f), maxLines = 2)
                            for (step in listOf(-1, 1)) {
                                IconButton(enabled = index + step in order.indices, onClick = {
                                    order = order.toMutableList().apply { add(index + step, removeAt(index)) }
                                }) {
                                    Icon(painterResource(if (step < 0) R.drawable.ic_keyboard_arrow_up_rounded_24px
                                        else R.drawable.ic_keyboard_arrow_down_rounded_24px),
                                        stringResource(if (step < 0) R.string.audio_import_up else R.string.audio_import_down))
                                }
                            }
                        }
                    }
                } else {
                    if (state.errorMessage != null && tools.index < tools.tracks.lastIndex) item {
                        TextButton(onClick = { runTool(AudioToolAction.SkipBroken) }) {
                            Text(stringResource(R.string.audio_skip_bad))
                        }
                    }
                    if (tools.history.isNotEmpty()) item {
                        TextButton(onClick = { runTool(AudioToolAction.Undo) }) { Text(stringResource(R.string.audio_undo)) }
                    }
                    item {
                        TextButton(enabled = enabled && state.speed != tools.defaultSpeed,
                            onClick = { runTool(AudioToolAction.RememberSpeed) }) {
                            Text(stringResource(R.string.audio_default))
                        }
                    }
                    val paired = tools.paired
                    if (paired != null) {
                        item {
                            TextButton(onClick = { dismiss(); read(paired) }) { Text(stringResource(R.string.audio_read)) }
                        }
                        item {
                            TextButton(onClick = { runTool(AudioToolAction.PairWith(null)) }) {
                                Text(stringResource(R.string.audio_unlink))
                            }
                        }
                    } else item {
                        TextButton(onClick = { pairing = true }) { Text(stringResource(R.string.audio_link)) }
                    }
                    item {
                        Text(stringResource(R.string.audio_file_hint), style = MaterialTheme.typography.bodySmall)
                        if (submitted) tools.success?.let { ok ->
                            Text(stringResource(if (ok) R.string.audio_saved else R.string.audio_failed),
                                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                    }
                    item { TextButton(enabled = enabled, onClick = { perform(AudioFileAction.Scan()) }) {
                        Text(stringResource(R.string.audio_scan))
                    } }
                    if (tools.tracks.size > 1) item {
                        TextButton(enabled = enabled, onClick = { reorder = true }) { Text(stringResource(R.string.audio_order)) }
                    }
                    item { TextButton(enabled = enabled, onClick = { export.launch("EverBook-$bookId.json") }) {
                        Text(stringResource(R.string.audio_export))
                    } }
                    item { TextButton(enabled = enabled, onClick = { restore = true }) {
                        Text(stringResource(R.string.audio_restore))
                    } }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    restore -> {
                        restore = false
                        load.launch(arrayOf("application/json", "text/plain"))
                    }
                    reorder -> {
                        reorder = false
                        if (order != tools.tracks.indices.toList()) perform(AudioFileAction.Order(order))
                    }
                    else -> dismiss()
                }
            }) { Text(stringResource(if (restore) R.string.audio_restore else if (reorder)
                R.string.audio_import_apply else android.R.string.ok)) }
        },
        dismissButton = {
            if (restore || reorder || pairing) TextButton(onClick = {
                pairing = false
                restore = false
                reorder = false
                order = tools.tracks.indices.toList()
            }) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}
