/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.browse.scan.components

import android.content.Context
import android.content.UriPermission
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.anggrayudi.storage.file.DocumentFileCompat
import com.anggrayudi.storage.file.getBasePath
import com.anggrayudi.storage.file.getRootPath
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.IconButton
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.rememberScanFolderPicker
import com.byteflipper.everbook.presentation.core.components.common.scanFolders
import com.byteflipper.everbook.presentation.core.util.noRippleClickable
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.settings.SettingsEvent
import com.byteflipper.everbook.ui.settings.SettingsModel
import com.byteflipper.everbook.ui.theme.dynamicListItemColor

@Composable
fun BrowseScanOption() {
    val settingsModel = hiltViewModel<SettingsModel>()
    val context = LocalContext.current

    var persistedUriPermissions by remember { mutableStateOf(context.scanFolders()) }
    val chooseFolder = rememberScanFolderPicker { persistedUriPermissions = context.scanFolders() }

    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
        persistedUriPermissions.forEachIndexed { index, permission ->
            BrowseScanFolderItem(
                index = index,
                permission = permission,
                context = context,
                releasePersistableUriPermission = {
                    settingsModel.onEvent(
                        SettingsEvent.OnReleasePersistableUriPermission(permission.uri) {
                            persistedUriPermissions = context.scanFolders()
                            BrowseScreen.refreshListChannel.trySend(Unit)
                        }
                    )
                },
            )
        }
    }

    BrowseScanAction(requestPersistableUriPermission = chooseFolder)
}

@Composable
private fun BrowseScanFolderItem(
    index: Int,
    permission: UriPermission,
    context: Context,
    releasePersistableUriPermission: () -> Unit,
) {
    val permissionFile = DocumentFileCompat.fromUri(context, permission.uri) ?: return

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_folder_rounded_24px),
            contentDescription = null,
            modifier =
                Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.dynamicListItemColor(index))
                    .padding(11.dp)
                    .size(22.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )

        Column(modifier = Modifier.weight(1f)) {
            StyledText(
                text = permissionFile.getBasePath(context),
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
            )
            StyledText(
                text = permissionFile.getRootPath(context),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
            )
        }

        IconButton(
            modifier = Modifier.size(24.dp),
            icon = R.drawable.ic_close_rounded_24px,
            contentDescription = R.string.remove_content_desc,
            disableOnClick = false,
            color = MaterialTheme.colorScheme.onSurface,
        ) {
            releasePersistableUriPermission()
        }
    }
}

@Composable
private fun BrowseScanAction(requestPersistableUriPermission: () -> Unit) {
    Row(
        modifier =
            Modifier.padding(horizontal = 18.dp, vertical = 18.dp).noRippleClickable {
                requestPersistableUriPermission()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            modifier = Modifier.size(24.dp),
            painter = painterResource(R.drawable.ic_add_rounded_24px),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
        )
        StyledText(
            text = stringResource(id = R.string.add_folder),
            style =
                MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.secondary
                ),
        )
    }
}
