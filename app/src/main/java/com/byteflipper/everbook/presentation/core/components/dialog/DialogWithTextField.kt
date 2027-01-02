/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.dialog

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText

@Composable
fun DialogWithTextField(
    initialValue: String,
    title: String = stringResource(id = R.string.edit),
    @DrawableRes icon: Int? = null,
    lengthLimit: Int = Int.MAX_VALUE,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    onDismiss: () -> Unit,
    onAction: (String) -> Unit
) {
    val state = remember(initialValue, singleLine) {
        mutableStateOf(
            TextFieldValue(
                text = initialValue,
                selection = if (singleLine) {
                    TextRange(0, initialValue.length)
                } else {
                    TextRange(initialValue.length)
                }
            )
        )
    }
    val focusRequester = remember { FocusRequester() }
    val focused = remember { mutableStateOf(false) }

    Dialog(
        title = title,
        icon = icon,
        description = null,
        onDismiss = { onDismiss() },
        actionEnabled = true,
        disableOnClick = false,
        onAction = {
            if (state.value.text == initialValue) {
                onDismiss()
                return@Dialog
            }

            onAction(state.value.text)
            onDismiss()
        },
        withContent = true,
        items = {
            item {
                OutlinedTextField(
                    value = state.value,
                    onValueChange = {
                        if (it.text.length <= lengthLimit || it.text.length < state.value.text.length) {
                            state.value = it
                        }
                    },
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                    shape = DialogTextFieldShape,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 2.dp)
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onGloballyPositioned {
                            if (!focused.value) {
                                focusRequester.requestFocus()
                                focused.value = true
                            }
                        },
                    colors = dialogOutlinedTextFieldColors(),
                    placeholder = {
                        StyledText(
                            text = initialValue,
                            maxLines = 1
                        )
                    },
                    supportingText = if (lengthLimit < Int.MAX_VALUE) {
                        {
                            StyledText(
                                text = "${state.value.text.length} / $lengthLimit",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }
    )
}

internal val DialogTextFieldShape = RoundedCornerShape(16.dp)

@Composable
internal fun dialogOutlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f),
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
)