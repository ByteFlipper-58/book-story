/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.start

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets

@Composable
fun StartDoneBottomBar(
    navigateToBrowse: () -> Unit,
    openGuide: () -> Unit
) {
    val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding()
    val bottomSafe = bottomEdgeToEdgeInsets().asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = edgeStart + 24.dp,
                end = edgeEnd + 24.dp,
                bottom = bottomSafe + 4.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(onClick = openGuide, modifier = Modifier.fillMaxWidth()) {
            StyledText(text = stringResource(R.string.book_guide_title))
        }
        TextButton(onClick = navigateToBrowse) {
            StyledText(text = stringResource(R.string.book_guide_browse))
        }
    }
}
