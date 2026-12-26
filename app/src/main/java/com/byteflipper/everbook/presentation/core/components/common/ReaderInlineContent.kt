/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.common

import android.view.ViewGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import com.byteflipper.everbook.domain.distribution.ReaderInlineStyle
import com.byteflipper.everbook.domain.distribution.ReaderInlineViewFactory
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun ReaderInlineContent(
    modifier: Modifier = Modifier,
    placementId: Long,
    topSpacing: Dp = 0.dp,
    bottomSpacing: Dp = 0.dp,
    createView: ReaderInlineViewFactory
) {
    val scheme = MaterialTheme.colorScheme
    val config = LocalConfiguration.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val style = ReaderInlineStyle(
            foreground = scheme.onSurface.toArgb(),
            secondary = scheme.onSurfaceVariant.toArgb(),
            widthDp = if (constraints.hasBoundedWidth) maxWidth.value.toInt() else config.screenWidthDp,
            screenHeightDp = config.screenHeightDp
        )
        val view = remember(placementId, style) { createView(placementId, style) }
        if (view != null) key(view) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = topSpacing, bottom = bottomSpacing),
                shape = MaterialTheme.shapes.medium,
                color = scheme.surfaceVariant,
                tonalElevation = 2.dp
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    factory = {
                        view.apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            )
                        }
                    }
                )
            }
        }
    }
}
