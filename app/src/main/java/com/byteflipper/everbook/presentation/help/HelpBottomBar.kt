/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.help

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets
import com.byteflipper.everbook.ui.browse.BrowseScreen
import com.byteflipper.everbook.ui.main.MainEvent

@Composable
fun HelpBottomBar(
    changeShowStartScreen: (MainEvent.OnChangeShowStartScreen) -> Unit,
    navigateToBrowse: () -> Unit
) {
    val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding()
    val bottomSafe = bottomEdgeToEdgeInsets().asPaddingValues().calculateBottomPadding()
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = edgeStart + 18.dp,
                    end = edgeEnd + 18.dp,
                    bottom = bottomSafe + 8.dp
                ),
            onClick = {
                BrowseScreen.refreshListChannel.trySend(Unit)
                changeShowStartScreen(MainEvent.OnChangeShowStartScreen(false))
                navigateToBrowse()
            }
        ) {
            StyledText(text = stringResource(id = R.string.done))
        }
    }
}