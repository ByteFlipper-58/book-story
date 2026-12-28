/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.dialog.Dialog
import com.byteflipper.everbook.ui.book_info.BookInfoEvent

@Composable
fun BookInfoSeriesDialog(
    book: Book,
    actionSeriesDialog: (BookInfoEvent.OnActionSeriesDialog) -> Unit,
    dismissDialog: (BookInfoEvent.OnDismissDialog) -> Unit
) {
    val context = LocalContext.current
    var seriesName by remember(book.series) { mutableStateOf(book.series.orEmpty()) }
    var seriesNumber by remember(book.seriesNumber) { mutableStateOf(book.seriesNumber.orEmpty()) }

    Dialog(
        icon = R.drawable.ic_auto_stories_rounded_24px,
        title = stringResource(id = R.string.series),
        description = null,
        actionEnabled = true,
        disableOnClick = false,
        onDismiss = { dismissDialog(BookInfoEvent.OnDismissDialog) },
        onAction = {
            actionSeriesDialog(
                BookInfoEvent.OnActionSeriesDialog(
                    series = seriesName.trim().replace("\n", "").takeIf { it.isNotBlank() },
                    seriesNumber = seriesNumber.trim().replace("\n", "").takeIf { it.isNotBlank() },
                    context = context
                )
            )
            dismissDialog(BookInfoEvent.OnDismissDialog)
        },
        withContent = true,
        items = {
            item {
                OutlinedTextField(
                    value = seriesName,
                    onValueChange = { if (it.length <= 120) seriesName = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                    label = {
                        StyledText(text = stringResource(id = R.string.series_name_label), maxLines = 1)
                    },
                    placeholder = {
                        StyledText(text = stringResource(id = R.string.series_name_hint), maxLines = 1)
                    },
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth(),
                    colors = TextFieldDefaults.colors(
                        errorContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = seriesNumber,
                    onValueChange = { if (it.length <= 16) seriesNumber = it },
                    singleLine = true,
                    enabled = seriesName.isNotBlank(),
                    label = {
                        StyledText(text = stringResource(id = R.string.series_number_label), maxLines = 1)
                    },
                    placeholder = {
                        StyledText(text = stringResource(id = R.string.series_number_hint), maxLines = 1)
                    },
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth(),
                    colors = TextFieldDefaults.colors(
                        errorContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )
            }
        }
    )
}
