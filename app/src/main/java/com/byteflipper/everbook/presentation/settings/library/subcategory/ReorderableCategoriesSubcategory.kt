/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.library.subcategory
import androidx.compose.ui.res.painterResource

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.custom_category.Category
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHeader
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategoryNote
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.byteflipper.everbook.presentation.settings.library.components.CategoryItem
import com.byteflipper.everbook.presentation.settings.library.components.CreateCategoryButton
import com.byteflipper.everbook.presentation.settings.library.components.DraggableCategoryItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState

/**
 * Реализация подкатегории настроек категорий с поддержкой переупорядочивания.
 * 
 * @param isReorderMode Текущее состояние режима переупорядочивания
 * @param onReorderModeChanged Callback для изменения состояния режима
 */
fun LazyListScope.ReorderableCategoriesSubcategory(
    categories: List<Category>,
    onToggleVisibility: (Int, Boolean) -> Unit,
    onRequestRename: (Int, String) -> Unit,
    onDelete: (Int, Int?) -> Unit,
    onRequestCreate: () -> Unit,
    onSaveOrder: () -> Unit,
    reorderableState: ReorderableLazyListState,
    currentOrder: List<Int>,
    isReorderMode: Boolean,
    onReorderModeChanged: (Boolean) -> Unit
) {
    // Keep 2 leading items (Spacer + header) so LibrarySettingsLayout drag offset (index - 2) stays exact.
    item { Spacer(Modifier.height(0.dp)) }

    item {
        SettingsSectionHeader(
            title = stringResource(R.string.categories_title)
        )
    }

    val sortedCategories = categories.sortedBy { category ->
        val index = currentOrder.indexOf(category.id)
        if (index == -1) Int.MAX_VALUE else index
    }

    if (isReorderMode) {
        itemsIndexed(
            items = sortedCategories,
            key = { _, category -> category.id }
        ) { index, category ->
            ReorderableItem(
                state = reorderableState,
                key = category.id
            ) {
                Box(modifier = Modifier.padding(horizontal = SettingsSectionHorizontalPadding)) {
                    DraggableCategoryItem(
                        category = category,
                        shape = RoundedCornerShape(20.dp),
                        onToggleVisibility = { onToggleVisibility(category.id, !category.isVisible) },
                        onEdit = { onRequestRename(category.id, category.name) }
                    )
                }
            }

            if (index < sortedCategories.lastIndex) {
                Spacer(Modifier.height(8.dp))
            }
        }
    } else {
        itemsIndexed(
            items = sortedCategories,
            key = { _, category -> category.id }
        ) { index, category ->
            Box(modifier = Modifier.padding(horizontal = SettingsSectionHorizontalPadding)) {
                CategoryItem(
                    category = category,
                    shape = settingsSegmentedShape(index, sortedCategories.size),
                    onToggleVisibility = { onToggleVisibility(category.id, !category.isVisible) },
                    onEdit = { onRequestRename(category.id, category.name) },
                    onDelete = { onDelete(category.id, null) },
                    isReorderMode = false,
                    dragModifier = Modifier
                )
            }

            if (index < sortedCategories.lastIndex) {
                Spacer(Modifier.height(SettingsCardGap))
            }
        }
    }

    item {
        Spacer(Modifier.height(12.dp))
        Box(modifier = Modifier.padding(horizontal = SettingsSectionHorizontalPadding)) {
            AnimatedButtonsRow(
                isReorderMode = isReorderMode,
                onRequestCreate = onRequestCreate,
                onToggleReorderMode = onReorderModeChanged,
                onSaveOrder = onSaveOrder
            )
        }
        Spacer(Modifier.height(4.dp))
    }

    item {
        SettingsSubcategoryNote(
            text = stringResource(id = R.string.categories_settings_description),
            horizontalPadding = 20.dp,
            verticalPadding = 8.dp
        )
    }
}

/**
 * Анимированная строка с кнопками
 */
@OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
private fun AnimatedButtonsRow(
    isReorderMode: Boolean,
    onRequestCreate: () -> Unit,
    onToggleReorderMode: (Boolean) -> Unit,
    onSaveOrder: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val reorderButtonFadeDuration = 300
    var reorderButtonVisible by remember { mutableStateOf(!isReorderMode) }

    LaunchedEffect(isReorderMode) {
        if (!isReorderMode) {
            delay(reorderButtonFadeDuration.toLong())
            reorderButtonVisible = true
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Crossfade(
            targetState = isReorderMode,
            modifier = Modifier
                .weight(1f)
                .animateContentSize(),
            animationSpec = tween(300),
            label = "button_crossfade"
        ) { reorderMode ->
            if (reorderMode) {
                SaveOrderButton(
                    modifier = Modifier.fillMaxWidth(),
                    onSave = {
                        onSaveOrder()
                        onToggleReorderMode(false)
                    }
                )
            } else {
                CreateCategoryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onRequestCreate
                )
            }
        }

        AnimatedVisibility(
            visible = reorderButtonVisible,
            enter = fadeIn(animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )) + expandHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                expandFrom = Alignment.End
            ),
            exit = fadeOut(animationSpec = tween(reorderButtonFadeDuration)) + shrinkHorizontally(
                animationSpec = tween(reorderButtonFadeDuration),
                shrinkTowards = Alignment.End
            )
        ) {
            ReorderButton(
                onClick = {
                    reorderButtonVisible = false
                    scope.launch {
                        delay(reorderButtonFadeDuration.toLong())
                        onToggleReorderMode(true) // расширяем Save после исчезновения
                    }
                }
            )
        }
    }
}

/**
 * Кнопка для входа в режим переупорядочивания
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReorderButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    
    FilledTonalIconButton(
        onClick = {
            onClick()
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        },
        shapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(14.dp)
        ),
        modifier = modifier.size(56.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_reorder_rounded_24px),
            contentDescription = stringResource(R.string.reorder_categories),
            modifier = Modifier.size(24.dp)
        )
    }
}

/**
 * Кнопка сохранения порядка
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SaveOrderButton(
    modifier: Modifier = Modifier,
    onSave: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    
    FilledTonalButton(
        onClick = {
            onSave()
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        },
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.height(56.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_done_rounded_24px),
            contentDescription = null,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = stringResource(R.string.save_order),
            style = MaterialTheme.typography.labelLarge
        )
    }
} 