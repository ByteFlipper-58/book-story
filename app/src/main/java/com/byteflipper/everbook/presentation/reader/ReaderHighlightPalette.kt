/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.reader.Bookmark
import com.byteflipper.everbook.ui.reader.ReaderEvent
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReaderHighlightPalette(
    selectedText: String?,
    annotation: Bookmark?,
    anchorX: Int,
    anchorY: Int,
    colors: List<Int>,
    createHighlight: (ReaderEvent.OnCreateHighlight) -> Unit,
    createBookmark: (ReaderEvent.OnCreateBookmark) -> Unit,
    changeHighlightColor: (ReaderEvent.OnChangeHighlightColor) -> Unit,
    clearHighlightColor: (ReaderEvent.OnClearHighlightColor) -> Unit,
    openNoteEditor: (ReaderEvent.OnRequestAnnotationEditor) -> Unit,
    editAnnotation: (ReaderEvent.OnEditAnnotation) -> Unit,
    deleteBookmark: (ReaderEvent.OnDeleteBookmark) -> Unit,
    managePalette: (ReaderEvent.OnShowHighlightPaletteEditor) -> Unit,
    dismiss: (ReaderEvent.OnDismissHighlightPalette) -> Unit
) {
    val text = selectedText ?: return
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidth = density.run { configuration.screenWidthDp.dp.roundToPx() }
    val screenHeight = density.run { configuration.screenHeightDp.dp.roundToPx() }
    val edgePadding = density.run { 12.dp.roundToPx() }
    val colorStripMaxWidth = if (configuration.screenWidthDp >= 560) 240.dp else 168.dp
    val estimatedToolbarWidth = density.run { 316.dp.roundToPx() }
    val estimatedToolbarHeight = density.run { 52.dp.roundToPx() }
    val toolbarHalfWidth = estimatedToolbarWidth / 2
    val toolbarVerticalOffset = density.run { 64.dp.roundToPx() }
    val popupOffset = IntOffset(
        x = (anchorX - toolbarHalfWidth).coerceIn(
            edgePadding,
            (screenWidth - estimatedToolbarWidth - edgePadding).coerceAtLeast(edgePadding)
        ),
        y = (anchorY - toolbarVerticalOffset).coerceIn(
            edgePadding,
            (screenHeight - estimatedToolbarHeight - edgePadding).coerceAtLeast(edgePadding)
        )
    )
    var toolbarOffset by remember(text, anchorX, anchorY) { mutableStateOf(popupOffset) }
    var toolbarSize by remember { mutableStateOf(IntSize.Zero) }
    var visible by remember(text, anchorX, anchorY) { mutableStateOf(true) }
    var exitAction by remember(text, anchorX, anchorY) { mutableStateOf<(() -> Unit)?>(null) }

    val spatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    fun hide(onHidden: () -> Unit) {
        if (!visible) return
        exitAction = onHidden
        visible = false
    }

    LaunchedEffect(visible) {
        if (!visible) {
            delay(160)
            exitAction?.invoke()
        }
    }

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset.Zero,
        onDismissRequest = {
            hide { dismiss(ReaderEvent.OnDismissHighlightPalette) }
        },
        properties = PopupProperties(
            focusable = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures {
                        hide { dismiss(ReaderEvent.OnDismissHighlightPalette) }
                    }
                }
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(effectsFloat) + scaleIn(
                    initialScale = 0.84f,
                    animationSpec = spatialFloat
                ),
                exit = fadeOut(effectsFloat) + scaleOut(
                    targetScale = 0.88f,
                    animationSpec = effectsFloat
                )
            ) {
                Surface(
                    modifier = Modifier
                        .offset { toolbarOffset }
                        .zIndex(1f)
                        .onSizeChanged { toolbarSize = it }
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress { change, dragAmount ->
                                change.consume()
                                val width = toolbarSize.width.takeIf { it > 0 } ?: estimatedToolbarWidth
                                val height = toolbarSize.height.takeIf { it > 0 } ?: estimatedToolbarHeight
                                toolbarOffset = IntOffset(
                                    x = (toolbarOffset.x + dragAmount.x.roundToInt()).coerceIn(
                                        edgePadding,
                                        (screenWidth - width - edgePadding).coerceAtLeast(edgePadding)
                                    ),
                                    y = (toolbarOffset.y + dragAmount.y.roundToInt()).coerceIn(
                                        edgePadding,
                                        (screenHeight - height - edgePadding).coerceAtLeast(edgePadding)
                                    )
                                )
                            }
                        },
                    shape = CircleShape,
                    color = ReaderFloatingChromeDefaults.containerColor(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = ReaderFloatingChromeDefaults.TonalElevation,
                    shadowElevation = 10.dp,
                    border = ReaderFloatingChromeDefaults.borderStroke()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.widthIn(max = colorStripMaxWidth),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                PaletteFloatingIconButton(
                                    icon = R.drawable.ic_bookmark_rounded_24px,
                                    contentDescription = stringResource(R.string.annotation_no_color),
                                    highlighted = annotation != null && !annotation.isHighlight,
                                    onClick = {
                                        hide {
                                            dismiss(ReaderEvent.OnDismissHighlightPalette)
                                            annotation?.let {
                                                clearHighlightColor(ReaderEvent.OnClearHighlightColor(it.id))
                                            } ?: createBookmark(ReaderEvent.OnCreateBookmark(text))
                                        }
                                    }
                                )
                            }
                            items(colors) { argb ->
                                val color = Color(argb)
                                ReaderHighlightColorSwatch(
                                    color = color,
                                    selected = annotation?.colorArgb == argb,
                                    size = 34.dp,
                                    onClick = {
                                        hide {
                                            dismiss(ReaderEvent.OnDismissHighlightPalette)
                                            annotation?.let {
                                                changeHighlightColor(
                                                    ReaderEvent.OnChangeHighlightColor(it.id, color.toArgb())
                                                )
                                            } ?: createHighlight(
                                                ReaderEvent.OnCreateHighlight(text, color.toArgb())
                                            )
                                        }
                                    }
                                )
                            }
                            item {
                                PaletteFloatingIconButton(
                                    icon = R.drawable.ic_palette_rounded_24px,
                                    contentDescription = stringResource(R.string.highlight_palette_manage),
                                    onClick = {
                                        hide {
                                            dismiss(ReaderEvent.OnDismissHighlightPalette)
                                            managePalette(
                                                ReaderEvent.OnShowHighlightPaletteEditor(
                                                    selectedText = text,
                                                    annotation = annotation
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }

                        VerticalDivider(
                            modifier = Modifier.height(24.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        PaletteFloatingIconButton(
                            icon = R.drawable.ic_edit_note_rounded_24px,
                            contentDescription = stringResource(id = R.string.add_annotation_note),
                            highlighted = !annotation?.note.isNullOrBlank(),
                            onClick = {
                                hide {
                                    dismiss(ReaderEvent.OnDismissHighlightPalette)
                                    annotation?.let {
                                        editAnnotation(ReaderEvent.OnEditAnnotation(it))
                                    } ?: openNoteEditor(
                                        ReaderEvent.OnRequestAnnotationEditor(
                                            selectedText = text,
                                            initialColorArgb = ReaderHighlightColors.defaultArgb
                                        )
                                    )
                                }
                            }
                        )

                        if (annotation != null) {
                            PaletteFloatingIconButton(
                                icon = R.drawable.ic_delete_rounded_24px,
                                contentDescription = stringResource(id = R.string.delete),
                                destructive = true,
                                onClick = {
                                    hide {
                                        dismiss(ReaderEvent.OnDismissHighlightPalette)
                                        deleteBookmark(ReaderEvent.OnDeleteBookmark(annotation.id))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaletteFloatingIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    highlighted: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 18.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>(),
        label = "PaletteBtnCorner"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>(),
        label = "PaletteBtnScale"
    )
    val containerColor = when {
        destructive -> MaterialTheme.colorScheme.errorContainer
        highlighted -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = when {
        destructive -> MaterialTheme.colorScheme.onErrorContainer
        highlighted -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(corner),
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = contentDescription,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
