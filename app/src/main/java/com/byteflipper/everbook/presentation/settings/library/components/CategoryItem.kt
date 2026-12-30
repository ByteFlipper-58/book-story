/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.library.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.custom_category.Category
import com.byteflipper.everbook.presentation.core.components.dialog.Dialog
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableCollectionItemScope

/**
 * Элемент категории с поддержкой drag and drop
 */
@Composable
fun ReorderableCollectionItemScope.DraggableCategoryItem(
    category: Category,
    shape: Shape = RoundedCornerShape(20.dp),
    onToggleVisibility: () -> Unit,
    onEdit: () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current

    CategoryItem(
        category = category,
        shape = shape,
        onToggleVisibility = onToggleVisibility,
        onEdit = onEdit,
        onDelete = {},
        isReorderMode = true,
        dragModifier = Modifier.longPressDraggableHandle(
            onDragStarted = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onDragStopped = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        )
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CategoryItem(
    category: Category,
    shape: Shape = RoundedCornerShape(20.dp),
    onToggleVisibility: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit = {},
    isReorderMode: Boolean = false,
    dragModifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current

    val canDelete = !isReorderMode && !category.isDefault
    var showConfirmDelete by remember(category, canDelete) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.5f }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.clip(shape),
        enableDismissFromStartToEnd = false,
        // Default (system) categories are not deletable — keep the swipe gesture off for them,
        // consistent with rename/edit already being hidden for defaults.
        enableDismissFromEndToStart = canDelete,
        gesturesEnabled = canDelete && !showConfirmDelete,
        onDismiss = { direction ->
            if (canDelete && direction == SwipeToDismissBoxValue.EndToStart) {
                showConfirmDelete = true
                scope.launch { dismissState.reset() }
            }
        },
        backgroundContent = {
            val maxOffset = with(LocalDensity.current) { 120.dp.toPx() }
            val rawOffset = runCatching { dismissState.requireOffset() }.getOrElse { 0f }
            val isEndToStart = rawOffset < 0f
            val progress = if (isEndToStart) {
                (kotlin.math.abs(rawOffset) / maxOffset).coerceIn(0f, 1f)
            } else {
                0f
            }
            val scale by animateFloatAsState(
                targetValue = if (progress > 0.7f) 1.2f else 1f,
                animationSpec = tween(200),
                label = "delete_icon_scale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.errorContainer.copy(
                            alpha = animateFloatAsState(
                                targetValue = if (progress > 0.01f) 1f else 0f,
                                animationSpec = tween(200),
                                label = "background_alpha"
                            ).value
                        ),
                        shape = shape
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress },
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(36.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_rounded_24px),
                        contentDescription = stringResource(R.string.delete_category),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .scale(scale)
                            .alpha(
                                animateFloatAsState(
                                    targetValue = if (progress > 0.01f) 1f else 0f,
                                    animationSpec = tween(200),
                                    label = "icon_alpha"
                                ).value
                            )
                            .size(20.dp)
                    )
                }
            }
        },
        content = {
            CategoryContent(
                category = category,
                shape = shape,
                onToggleVisibility = onToggleVisibility,
                onEdit = onEdit,
                isReorderMode = isReorderMode,
                dragModifier = dragModifier
            )
        }
    )

    if (showConfirmDelete) {
        Dialog(
            title = stringResource(R.string.delete_category),
            icon = R.drawable.ic_delete_rounded_24px,
            description = stringResource(R.string.delete_category_confirm),
            onDismiss = { showConfirmDelete = false },
            actionEnabled = true,
            onAction = {
                showConfirmDelete = false
                onDelete()
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            withContent = false
        )
    }
}

@Composable
private fun CategoryContent(
    category: Category,
    shape: Shape,
    onToggleVisibility: () -> Unit,
    onEdit: () -> Unit,
    isReorderMode: Boolean,
    dragModifier: Modifier
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = if (isReorderMode) 2.dp else 0.dp
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = {
                Text(text = category.title.asString())
            },
            supportingContent = {
                if (category.isDefault) {
                    Text(text = stringResource(id = R.string.default_category_label))
                }
            },
            leadingContent = {
                CategoryIcon(category.isDefault)
            },
            trailingContent = {
                Crossfade(targetState = isReorderMode, animationSpec = tween(300), label = "trailing_crossfade") { reorderMode ->
                    if (reorderMode) {
                        DragHandle(dragModifier)
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!category.isDefault) {
                                SmallIconButton(R.drawable.ic_edit_rounded_24px, R.string.edit_category, onEdit)
                            }
                            VisibilityButton(category.isVisible, onToggleVisibility)
                        }
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DragHandle(modifier: Modifier = Modifier) {
    FilledTonalIconButton(
        onClick = { /* будет перехвачено draggableHandle модификатором */ },
        shapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(10.dp)
        ),
        modifier = modifier
            .size(40.dp)
            .clearAndSetSemantics { },
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_drag_indicator_rounded_24px),
            contentDescription = stringResource(id = R.string.drag_to_reorder),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun CategoryIcon(isDefault: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (isDefault) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_folder_rounded_24px),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (isDefault) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VisibilityButton(visible: Boolean, onClick: () -> Unit) {
    val hapticFeedback = LocalHapticFeedback.current

    val targetContainer = if (visible) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val targetContent = if (visible) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    val containerColor by animateColorAsState(targetContainer, label = "container_anim")
    val contentColor by animateColorAsState(targetContent, label = "content_anim")

    FilledTonalIconButton(
        onClick = {
            onClick()
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        },
        shapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(10.dp)
        ),
        modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Crossfade(targetState = visible, animationSpec = tween(200), label = "icon_visibility") { state ->
            Icon(
                painter = if (state) painterResource(R.drawable.ic_visibility_rounded_24px) else painterResource(R.drawable.ic_visibility_off_rounded_24px),
                contentDescription = if (state) stringResource(id = R.string.hide_category) else stringResource(id = R.string.show_category),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SmallIconButton(@DrawableRes icon: Int, descRes: Int, onClick: () -> Unit) {
    val hapticFeedback = LocalHapticFeedback.current

    FilledTonalIconButton(
        onClick = {
            onClick()
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        },
        shapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(10.dp)
        ),
        modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = stringResource(id = descRes),
            modifier = Modifier.size(20.dp)
        )
    }
}
