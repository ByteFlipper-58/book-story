/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.UriPermission
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.byteflipper.everbook.R
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.settings.SettingsEvent
import com.byteflipper.everbook.ui.settings.SettingsModel

internal fun Context.scanFolders(): List<UriPermission> =
    contentResolver.persistedUriPermissions
        .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
        .sortedBy { it.uri.path?.lowercase() }

@Composable
internal fun rememberScanFolderPicker(onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val settingsModel = hiltViewModel<SettingsModel>()
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            settingsModel.onEvent(
                SettingsEvent.OnGrantPersistableUriPermission(uri) { granted ->
                    if (granted) {
                        BrowseScreen.refreshListChannel.trySend(Unit)
                        onGranted()
                    } else {
                        Toast.makeText(context, R.string.book_guide_access_error, Toast.LENGTH_LONG)
                            .show()
                    }
                }
            )
        }
    return {
        try {
            launcher.launch(null)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.error_no_file_manager, Toast.LENGTH_SHORT).show()
        }
    }
}
