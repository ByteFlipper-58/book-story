/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.custom_category.Category
import com.byteflipper.everbook.presentation.core.components.dialog.CheckableDialogItem
import com.byteflipper.everbook.presentation.core.components.dialog.Dialog
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

/**
 * Множественный выбор категорий для книги.
 */
@Composable
fun BookInfoCategoriesDialog(
    currentCategoryIds: List<Int>,
    categories: List<Category>,
    onAction: (BookInfoEvent.OnActionSetCategoriesDialog) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIds = remember { mutableStateListOf<Int>().apply { addAll(currentCategoryIds.filter { it != 0 }) } }

    Dialog(
        title = stringResource(id = R.string.choose_categories),
        icon = R.drawable.ic_category_rounded_24px,
        description = null,
        actionEnabled = true,
        onDismiss = onDismiss,
        onAction = {
            onAction(BookInfoEvent.OnActionSetCategoriesDialog(selectedIds.toList()))
        },
        withContent = true,
        items = {
            items(categories.filter { it.id != 0 }, key = { it.id }) { cat ->
                val isSelected = selectedIds.contains(cat.id)
                CheckableDialogItem(
                    checked = isSelected,
                    title = cat.title.asString(),
                    onToggle = {
                        if (isSelected) selectedIds.remove(cat.id) else selectedIds.add(cat.id)
                    }
                )
            }
        }
    )
}