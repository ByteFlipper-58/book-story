/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.library

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.category.CategoryWithBooks
import com.byteflipper.everbook.presentation.core.components.dialog.CheckableDialogItem
import com.byteflipper.everbook.presentation.core.components.dialog.Dialog
import com.byteflipper.everbook.ui.library.LibraryEvent

@Composable
fun LibraryCategoriesDialog(
    categories: List<CategoryWithBooks>,
    selectedBooksCount: Int,
    initialSelectedIds: List<Int> = emptyList(),
    onAction: (LibraryEvent.OnActionSetCategoriesDialog) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIds = remember { mutableStateListOf<Int>().apply { addAll(initialSelectedIds.filter { it != 0 }) } }

    Dialog(
        title = stringResource(id = R.string.choose_categories),
        icon = R.drawable.ic_category_rounded_24px,
        description = stringResource(id = R.string.move_books_description, selectedBooksCount),
        actionEnabled = true,
        onDismiss = onDismiss,
        onAction = {
            onAction(
                LibraryEvent.OnActionSetCategoriesDialog(selectedIds.toList())
            )
        },
        withContent = true,
        items = {
            items(categories.filter { it.id != 0 }, key = { it.id }) { cat ->
                val isSelected = selectedIds.contains(cat.id)
                CheckableDialogItem(
                    checked = isSelected,
                    title = cat.title.asString(),
                    onToggle = {
                        if (isSelected) selectedIds.remove(cat.id)
                        else selectedIds.add(cat.id)
                    }
                )
            }
        }
    )
}