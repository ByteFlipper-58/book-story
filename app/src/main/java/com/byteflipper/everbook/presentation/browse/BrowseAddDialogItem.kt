/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.NullableBook
import com.byteflipper.everbook.domain.library.book.SelectableNullableBook
import com.byteflipper.everbook.presentation.core.components.common.CircularCheckbox
import com.byteflipper.everbook.presentation.core.components.common.StyledText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseAddDialogItem(result: SelectableNullableBook, onClick: (Boolean) -> Unit) {
    if (result.data is NullableBook.NotNull) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(result.selected, role = Role.Checkbox) { onClick(true) }
                .padding(vertical = 16.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val parsed = requireNotNull(result.data.bookWithCover)
            val cover = parsed.coverImage
            val colors = MaterialTheme.colorScheme
            if (cover != null) {
                Image(
                    cover.asImageBitmap(),
                    null,
                    Modifier.size(56.dp, if (result.audio == null) 76.dp else 56.dp)
                        .clip(MaterialTheme.shapes.medium),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Surface(
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    color = colors.secondaryContainer,
                ) {
                    Icon(
                        painterResource(
                            if (result.audio == null) R.drawable.ic_menu_book_rounded_24px
                            else R.drawable.ic_headphones
                        ),
                        null,
                        Modifier.size(56.dp).padding(15.dp),
                        tint = colors.primary,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                StyledText(
                    text = parsed.book.title,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    maxLines = 2,
                )
                StyledText(
                    text = parsed.book.author.asString(),
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                    maxLines = 1,
                )
            }
            Row {
                Spacer(modifier = Modifier.width(12.dp))
                CircularCheckbox(
                    selected = result.selected,
                    containerColor = colors.onSecondary,
                    size = 18.dp,
                )
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth()
                .clickable { onClick(false) }
                .padding(vertical = 16.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_error_rounded_24px),
                contentDescription = stringResource(id = R.string.error_content_desc),
                modifier = Modifier.size(26.dp),
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.width(8.dp))
            StyledText(
                text = result.data.fileName!!,
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onErrorContainer
                    ),
                maxLines = 2,
            )
        }
    }
}
