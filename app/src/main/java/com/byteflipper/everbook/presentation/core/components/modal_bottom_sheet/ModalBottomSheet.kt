/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeBottomScrim
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.core.components.common.horizontalEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.settings.components.LocalSettingsCardContainerColor

/**
 * Bottom Sheet.
 * Fixes bugs with [ModalBottomSheet].
 *
 * @param modifier [Modifier].
 * @param hasFixedHeight Whether the bottom sheet has fixed height passed through [modifier] or not.
 * @param scrimColor Scrim color.
 * @param shape Shape.
 * @param containerColor Container color.
 * @param onDismissRequest OnDismiss callback.
 * @param sheetGesturesEnabled Whether bottom sheet gestures are enabled.
 * @param skipPartiallyExpanded Whether the sheet should skip its compact state.
 * @param partialExpandKey Non-null key that smoothly collapses an expanded sheet to partially expanded when changed.
 * @param sheetMaxWidth Maximum width of the bottom sheet container.
 * @param contentWindowInsets System insets applied inside the sheet.
 * @param dragHandle Drag Handle, pass null to disable.
 * @param content Content inside [ModalBottomSheet].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
    modifier: Modifier = Modifier,
    hasFixedHeight: Boolean = false,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    shape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onDismissRequest: () -> Unit,
    sheetGesturesEnabled: Boolean,
    skipPartiallyExpanded: Boolean = true,
    partialExpandKey: Any? = null,
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    dragHandle: @Composable (() -> Unit)? = { ExpressiveSheetDragHandle() },
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded)
    LaunchedEffect(partialExpandKey) {
        if (partialExpandKey != null &&
            !skipPartiallyExpanded &&
            sheetState.currentValue == SheetValue.Expanded
        ) {
            sheetState.partialExpand()
        }
    }

    Box(Modifier.fillMaxSize()) {
        ModalBottomSheet(
            scrimColor = scrimColor,
            dragHandle = dragHandle,
            contentWindowInsets = contentWindowInsets,
            modifier = Modifier
                .then(
                    if (hasFixedHeight) Modifier.align(Alignment.BottomCenter)
                    else Modifier
                )
                .fillMaxWidth()
                .then(modifier),
            sheetMaxWidth = sheetMaxWidth,
            sheetGesturesEnabled = sheetGesturesEnabled,
            onDismissRequest = {
                onDismissRequest()
            },
            shape = shape,
            sheetState = sheetState,
            containerColor = containerColor
        ) {
            CompositionLocalProvider(
                LocalSettingsCardContainerColor provides MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                content()
            }
        }
    }
}

@Composable
fun ExpressiveSheetDragHandle(
    modifier: Modifier = Modifier,
    topPadding: Dp = 12.dp,
    bottomPadding: Dp = 8.dp
) {
    Box(
        modifier = modifier
            .padding(top = topPadding, bottom = bottomPadding)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
    )
}

/**
 * Edge-to-edge scroll content padding for full-bleed bottom sheets whose lists flow
 * behind [SheetEdgeFadeScrims] and the system bottom navigation bar / display cutouts.
 */
@Composable
fun sheetEdgeToEdgeContentPadding(
    top: Dp = 8.dp,
    bottom: Dp = 28.dp,
    horizontalExtra: Dp = 0.dp,
    includeIme: Boolean = true
): PaddingValues {
    val isNarrowSheet = LocalConfiguration.current.screenWidthDp < 680
    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafe = horizontalEdgeToEdgeInsets().asPaddingValues()
    val horizontalStart = if (isNarrowSheet) horizontalSafe.calculateStartPadding(layoutDirection) else 0.dp
    val horizontalEnd = if (isNarrowSheet) horizontalSafe.calculateEndPadding(layoutDirection) else 0.dp
    val bottomSafePadding = bottomEdgeToEdgeInsets(includeIme = includeIme)
        .asPaddingValues()
        .calculateBottomPadding()

    return PaddingValues(
        start = horizontalStart + horizontalExtra,
        top = top,
        end = horizontalEnd + horizontalExtra,
        bottom = bottomSafePadding + bottom
    )
}

/**
 * Soft non-interactive top and bottom fade scrims for scrollable content inside a
 * [ModalBottomSheet] using `WindowInsets.safeDrawing.only(WindowInsetsSides.Top)`.
 */
@Composable
fun BoxScope.SheetEdgeFadeScrims(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    topFadeHeight: Dp = 18.dp
) {
    if (topFadeHeight > 0.dp) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topFadeHeight)
                .background(
                    Brush.verticalGradient(
                        0f to containerColor.copy(alpha = 0.96f),
                        0.45f to containerColor.copy(alpha = 0.52f),
                        1f to Color.Transparent
                    )
                )
        )
    }

    EdgeToEdgeBottomScrim(
        scrimColor = containerColor
    )
}
