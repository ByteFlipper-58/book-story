/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.translation.TranslationProviderMode
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.modal_bottom_sheet.ModalBottomSheet
import com.byteflipper.everbook.presentation.core.util.localizedRuntimeMessage
import com.byteflipper.everbook.presentation.core.util.showToast
import com.byteflipper.everbook.ui.reader.ReaderTranslationState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReaderTranslationBottomSheet(
    translation: ReaderTranslationState,
    openExternalTranslator: () -> Unit,
    toggleTranslationOriginal: () -> Unit,
    dismissBottomSheet: () -> Unit
) {
    val context = LocalContext.current
    val displayedText = when {
        translation.showOriginal -> translation.text
        translation.isDownloadingModel &&
                translation.providerMode == TranslationProviderMode.IN_APP ->
            stringResource(id = R.string.translation_downloading_model)
        translation.isTranslating -> stringResource(id = R.string.translation_translating)
        translation.errorMessage != null -> localizedRuntimeMessage(translation.errorMessage)
        else -> translation.translatedText ?: translation.text
    }
    val canToggleOriginal = translation.translatedText != null || translation.errorMessage != null
    val canCopy = displayedText.isNotBlank() && !translation.isTranslating
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    ModalBottomSheet(
        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = dismissBottomSheet,
        sheetGesturesEnabled = true
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_translate_rounded_24px),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        StyledText(
                            text = stringResource(id = R.string.translation_selection_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (translation.providerMode == TranslationProviderMode.GOOGLE_TRANSLATE) {
                            StyledText(
                                text = stringResource(id = R.string.translation_powered_by_google),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Start
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = dismissBottomSheet,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close_rounded_24px),
                                contentDescription = stringResource(id = R.string.close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item {
                val isError = translation.errorMessage != null && !translation.showOriginal
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        if (translation.isTranslating) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                StyledText(
                                    text = displayedText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        } else {
                            AnimatedContent(
                                targetState = translation.showOriginal to displayedText,
                                transitionSpec = {
                                    fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
                                },
                                label = "SelectedTranslationContent"
                            ) { (_, currentText) ->
                                StyledText(
                                    text = currentText,
                                    modifier = Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (isError) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderTranslationPillAction(
                        text = stringResource(id = R.string.copy),
                        icon = R.drawable.ic_content_copy_rounded_24px,
                        enabled = canCopy,
                        highlighted = true,
                        onClick = {
                            copyTranslationText(context = context, text = displayedText)
                        }
                    )

                    ReaderTranslationPillAction(
                        text = stringResource(
                            id = if (translation.showOriginal) {
                                R.string.translation_show_translation
                            } else {
                                R.string.translation_show_original
                            }
                        ),
                        icon = if (translation.showOriginal) {
                            R.drawable.ic_translate_rounded_24px
                        } else {
                            R.drawable.ic_visibility_rounded_24px
                        },
                        enabled = canToggleOriginal,
                        highlighted = false,
                        onClick = toggleTranslationOriginal
                    )

                    ReaderTranslationPillAction(
                        text = stringResource(id = R.string.translation_open_external),
                        icon = R.drawable.ic_open_in_new_rounded_24px,
                        enabled = true,
                        highlighted = false,
                        onClick = openExternalTranslator
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderTranslationPillAction(
    text: String,
    @DrawableRes icon: Int,
    enabled: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
        highlighted -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        highlighted -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.height(40.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            StyledText(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = contentColor
                ),
                maxLines = 1
            )
        }
    }
}

private fun copyTranslationText(context: Context, text: String) {
    val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboardManager.setPrimaryClip(ClipData.newPlainText("translation", text))
    context.getString(R.string.copied).showToast(context = context, longToast = false)
}
