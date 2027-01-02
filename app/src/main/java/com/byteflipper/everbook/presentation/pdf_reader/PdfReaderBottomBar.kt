/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.pdf_reader
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.util.calculateProgress
import com.byteflipper.everbook.presentation.reader.ReaderDockActionButton
import com.byteflipper.everbook.presentation.reader.ReaderDockSurface
import com.byteflipper.everbook.ui.pdf_reader.PdfReaderEvent
import com.byteflipper.everbook.ui.pdf_reader.PdfReaderModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderBottomBar(
    pageIndex: Int,
    pageCount: Int,
    zoom: Float,
    bottomBarPadding: Dp,
    showZoomControls: Boolean,
    scrollToPage: (PdfReaderEvent.OnScrollToPage) -> Unit,
    changeZoom: (PdfReaderEvent.OnChangeZoom) -> Unit,
    showSettingsBottomSheet: (PdfReaderEvent.OnShowSettingsBottomSheet) -> Unit
) {
    val progress = remember(pageIndex, pageCount) {
        if (pageCount <= 0) "0%"
        else "${(pageIndex / (pageCount - 1).coerceAtLeast(1).toFloat()).calculateProgress(1)}%"
    }
    val pageLabel = remember(pageIndex, pageCount, progress) {
        "$progress · ${pageIndex + 1} / $pageCount"
    }

    ReaderDockSurface(bottomBarPadding = bottomBarPadding) {
        if (pageCount > 0) {
            val maxPage = (pageCount - 1).coerceAtLeast(0).toFloat()
            val sliderState = remember(maxPage) {
                SliderState(
                    value = pageIndex.toFloat().coerceIn(0f, maxPage),
                    trackRange = 0f..maxPage
                )
            }
            LaunchedEffect(pageIndex, maxPage) {
                val target = pageIndex.toFloat().coerceIn(0f, maxPage)
                if (sliderState.value != target) {
                    sliderState.value = target
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Slider(
                    state = sliderState,
                    onValueChange = {
                        sliderState.value = it
                        scrollToPage(PdfReaderEvent.OnScrollToPage(it.roundToInt()))
                    },
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        thumbColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledActiveTrackColor = MaterialTheme.colorScheme.primary,
                        disabledThumbColor = MaterialTheme.colorScheme.primary,
                        disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    StyledText(
                        text = pageLabel,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (showZoomControls) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.End
            }
        ) {
            if (showZoomControls) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ReaderDockActionButton(
                        contentDescription = stringResource(id = R.string.zoom_out_content_desc),
                        enabled = zoom > PdfReaderModel.MIN_ZOOM,
                        size = 36.dp,
                        onClick = {
                            changeZoom(
                                PdfReaderEvent.OnChangeZoom(
                                    pageIndex = pageIndex,
                                    zoom = zoom - 0.25f
                                )
                            )
                        }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_remove_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    StyledText(
                        text = "${(zoom * 100).roundToInt()}%",
                        modifier = Modifier
                            .widthIn(min = 52.dp)
                            .clip(CircleShape)
                            .clickable(enabled = zoom > PdfReaderModel.MIN_ZOOM) {
                                changeZoom(
                                    PdfReaderEvent.OnChangeZoom(
                                        pageIndex = pageIndex,
                                        zoom = PdfReaderModel.MIN_ZOOM
                                    )
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1
                    )

                    ReaderDockActionButton(
                        contentDescription = stringResource(id = R.string.zoom_in_content_desc),
                        enabled = zoom < PdfReaderModel.MAX_ZOOM,
                        size = 36.dp,
                        onClick = {
                            changeZoom(
                                PdfReaderEvent.OnChangeZoom(
                                    pageIndex = pageIndex,
                                    zoom = zoom + 0.25f
                                )
                            )
                        }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_add_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            ReaderDockActionButton(
                contentDescription = stringResource(id = R.string.open_reader_settings_content_desc),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { showSettingsBottomSheet(PdfReaderEvent.OnShowSettingsBottomSheet) }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_settings_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
