/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.PdfReadingMode
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet

@Composable
fun PdfReadingModeBottomSheet(
    book: Book,
    pdfTextModeUnavailable: Boolean,
    changePdfReadingMode: (PdfReadingMode) -> Unit,
    changePdfDefaultReadingMode: (PdfReadingMode) -> Unit,
    dismissBottomSheet: () -> Unit
) {
    val topCardShape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = 6.dp,
        bottomEnd = 6.dp
    )
    val bottomCardShape = RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 6.dp,
        bottomStart = 22.dp,
        bottomEnd = 22.dp
    )

    ModalBottomSheet(
        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = dismissBottomSheet,
        sheetGesturesEnabled = true
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                StyledText(
                    text = stringResource(id = R.string.pdf_reading_mode_bottom_sheet_title),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            item {
                PdfReadingModeBottomSheetItem(
                    icon = R.drawable.ic_subject_rounded_24px,
                    title = stringResource(id = R.string.pdf_reading_mode_parsed_text),
                    description = stringResource(id = R.string.pdf_reading_mode_text_version_desc),
                    selected = book.pdfReadingMode == PdfReadingMode.PARSED_TEXT,
                    enabled = !pdfTextModeUnavailable,
                    shape = topCardShape,
                    onClick = {
                        changePdfReadingMode(PdfReadingMode.PARSED_TEXT)
                        changePdfDefaultReadingMode(PdfReadingMode.PARSED_TEXT)
                        dismissBottomSheet()
                    }
                )
            }

            item {
                PdfReadingModeBottomSheetItem(
                    icon = R.drawable.ic_picture_as_pdf_rounded_24px,
                    title = stringResource(id = R.string.pdf_reading_mode_original_pdf),
                    description = stringResource(id = R.string.pdf_reading_mode_original_pdf_desc),
                    selected = book.pdfReadingMode == PdfReadingMode.ORIGINAL_PDF,
                    enabled = true,
                    shape = bottomCardShape,
                    onClick = {
                        changePdfReadingMode(PdfReadingMode.ORIGINAL_PDF)
                        changePdfDefaultReadingMode(PdfReadingMode.ORIGINAL_PDF)
                        dismissBottomSheet()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LazyItemScope.PdfReadingModeBottomSheetItem(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "PdfModeItemBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (enabled && selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
        } else {
            Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "PdfModeItemBorder"
    )
    val iconBg by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "PdfModeIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            selected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "PdfModeIconTint"
    )
    val titleColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val descriptionColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        enabled = enabled && !selected,
        modifier = Modifier
            .animateItem()
            .fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = if (enabled && selected) {
            BorderStroke(1.dp, borderColor)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = iconBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = icon),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = iconTint
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StyledText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = titleColor,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                )

                StyledText(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = descriptionColor
                    )
                )
            }

            if (selected) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_check_circle_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
