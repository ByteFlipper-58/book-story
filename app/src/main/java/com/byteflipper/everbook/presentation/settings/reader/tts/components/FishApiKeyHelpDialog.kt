/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.reader.tts.components

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.GuideDialog
import com.byteflipper.everbook.presentation.core.components.common.GuideRow

private const val FISH_START_URL = "https://fish.audio/app/developers/get-started/"
private const val FISH_KEYS_URL = "https://fish.audio/app/developers/api-keys/"

@Composable
internal fun FishApiKeyHelpDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    fun openFish(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.error_no_browser, Toast.LENGTH_SHORT).show()
        }
    }
    GuideDialog(title = stringResource(R.string.tts_fish_api_key_option), onDismiss = onDismiss) {
        val shape = MaterialTheme.shapes.extraLarge
        val joint = CornerSize(3.dp)
        val middle = shape.copy(joint, joint, joint, joint)
        GuideRow(
            shape.copy(bottomStart = joint, bottomEnd = joint),
            R.drawable.ic_language_rounded_24px,
            R.string.fish_start_title,
            R.string.fish_start_body,
        ) {
            Button(onClick = { openFish(FISH_START_URL) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.tts_fish_api_key_open))
            }
        }
        GuideRow(
            middle,
            R.drawable.ic_open_in_new_rounded_24px,
            R.string.fish_create_title,
            R.string.fish_create_body,
        ) {
            TextButton(onClick = { openFish(FISH_KEYS_URL) }) {
                Text(stringResource(R.string.fish_manage))
            }
        }
        GuideRow(
            middle,
            R.drawable.ic_headphones,
            R.string.fish_models_title,
            R.string.fish_models_body,
        )
        GuideRow(
            middle,
            R.drawable.ic_play_arrow_rounded_24px,
            R.string.fish_test_title,
            R.string.fish_test_body,
        ) {
            FilledTonalButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.fish_return))
            }
        }
        GuideRow(
            shape.copy(topStart = joint, topEnd = joint),
            R.drawable.ic_help_outline_24,
            R.string.fish_help_title,
            R.string.fish_help_body,
        )
    }
}
