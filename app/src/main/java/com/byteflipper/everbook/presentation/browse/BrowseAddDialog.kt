/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.ui.browse.AudioEdit
import com.byteflipper.everbook.ui.browse.BookImportState
import com.byteflipper.everbook.ui.browse.BrowseEvent
import com.byteflipper.everbook.ui.browse.ImportPhase

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseAddDialog(
    bookImport: BookImportState,
    dismissAddDialog: (BrowseEvent.OnDismissAddDialog) -> Unit,
    actionAddDialog: (BrowseEvent.OnActionAddDialog) -> Unit,
    selectAddDialog: (BrowseEvent.OnSelectAddDialog) -> Unit,
    navigateToLibrary: () -> Unit,
) {
    val context = LocalContext.current
    val submitting = bookImport.phase == ImportPhase.SAVING
    val busy = bookImport.phase != ImportPhase.READY
    val audio = bookImport.mergeable
    ImportDialog(
        title = stringResource(R.string.add_books),
        subtitle =
            if (busy) null
            else
                stringResource(
                    R.string.import_selection,
                    bookImport.selected.size,
                    bookImport.books.size,
                ),
        action = stringResource(R.string.add),
        enabled = bookImport.canSave,
        onDismiss = { if (!submitting) dismissAddDialog(BrowseEvent.OnDismissAddDialog) },
        onAction = {
            actionAddDialog(
                BrowseEvent.OnActionAddDialog(
                    context = context,
                    navigateToLibrary = navigateToLibrary,
                )
            )
        },
        canClose = !submitting,
        secondaryAction = {
            if (!busy && audio.size >= 2) {
                ImportSecondaryAction(stringResource(R.string.audio_import_merge)) {
                    selectAddDialog(BrowseEvent.OnSelectAddDialog(audio.first(), AudioEdit.Merge))
                }
            }
        },
    ) { bottomInset ->
        if (busy) {
            Column(
                Modifier.fillMaxSize().padding(bottom = bottomInset).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LoadingIndicator(Modifier.size(64.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(
                        if (submitting) R.string.import_saving else R.string.import_preparing
                    )
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomInset + 8.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                itemsIndexed(bookImport.books) { index, book ->
                    val colors = MaterialTheme.colorScheme
                    Surface(
                        color =
                            if (book.data is NullableBook.Null) colors.errorContainer
                            else colors.surfaceContainerLow,
                        shape = importRowShape(index, bookImport.books.lastIndex),
                    ) {
                        Column {
                            BrowseAddDialogItem(book) { valid ->
                                if (valid)
                                    selectAddDialog(BrowseEvent.OnSelectAddDialog(book = book))
                                else
                                    book.data.message
                                        ?.asString(context)
                                        ?.showToast(context = context)
                            }
                            AudioPreview(book) { edit ->
                                selectAddDialog(BrowseEvent.OnSelectAddDialog(book, edit))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun importRowShape(index: Int, last: Int): RoundedCornerShape {
    val top = if (index == 0) 26.dp else 5.dp
    val bottom = if (index == last) 26.dp else 5.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}
