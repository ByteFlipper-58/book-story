/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.ReaderText.Chapter
import com.byteflipper.everbook.presentation.core.util.LocalActivity
import com.byteflipper.everbook.ui.reader.ReaderEvent
import com.byteflipper.everbook.ui.settings.SettingsEvent

@Composable
fun ReaderTopBar(
    book: Book,
    currentChapter: Chapter?,
    fastColorPresetChange: Boolean,
    currentChapterProgress: Float,
    isLoading: Boolean,
    lockMenu: Boolean,
    leave: (ReaderEvent.OnLeave) -> Unit,
    selectPreviousPreset: (SettingsEvent.OnSelectPreviousPreset) -> Unit,
    selectNextPreset: (SettingsEvent.OnSelectNextPreset) -> Unit,
    showBookmarksDrawer: (ReaderEvent.OnShowBookmarksDrawer) -> Unit,
    showPdfReadingModeBottomSheet: (ReaderEvent.OnShowPdfReadingModeBottomSheet) -> Unit,
    openAudio: (() -> Unit)? = null,
    navigateToBookInfo: (changePath: Boolean) -> Unit,
    navigateBack: () -> Unit
) {
    val activity = LocalActivity.current
    val isPdfFile = book.filePath.endsWith(".pdf", ignoreCase = true)
    var overflowExpanded by remember { mutableStateOf(false) }

    ReaderFloatingTopBarRow {
        ReaderFloatingCircleButton(
            icon = R.drawable.ic_arrow_back_rounded_24px,
            contentDescription = stringResource(id = R.string.go_back_content_desc),
            disableOnClick = true,
            onClick = {
                leave(
                    ReaderEvent.OnLeave(
                        activity = activity,
                        navigate = { navigateBack() }
                    )
                )
            }
        )

        ReaderFloatingTitleCapsule(
            title = book.title,
            subtitle = currentChapter?.title ?: stringResource(id = R.string.no_chapters),
            enabled = !lockMenu,
            chapterProgress = if (currentChapter != null) currentChapterProgress else null,
            modifier = Modifier.readerColorPresetChange(
                colorPresetChangeEnabled = fastColorPresetChange,
                isLoading = isLoading,
                selectPreviousPreset = selectPreviousPreset,
                selectNextPreset = selectNextPreset
            ),
            onClick = {
                leave(
                    ReaderEvent.OnLeave(
                        activity = activity,
                        navigate = { navigateToBookInfo(false) }
                    )
                )
            }
        )

        if (isPdfFile) {
            if (openAudio != null) {
                ReaderFloatingCircleButton(
                    icon = R.drawable.ic_headphones,
                    contentDescription = stringResource(id = R.string.audio_match),
                    enabled = !lockMenu,
                    onClick = openAudio
                )
            }

            ReaderFloatingCircleButton(
                icon = R.drawable.ic_picture_as_pdf_rounded_24px,
                contentDescription = stringResource(id = R.string.pdf_reading_mode_option),
                enabled = !lockMenu,
                onClick = {
                    showPdfReadingModeBottomSheet(
                        ReaderEvent.OnShowPdfReadingModeBottomSheet
                    )
                }
            )
        } else if (openAudio == null) {
            ReaderFloatingCircleButton(
                icon = R.drawable.ic_bookmark_rounded_24px,
                contentDescription = stringResource(id = R.string.bookmarks_content_desc),
                enabled = !lockMenu,
                onClick = { showBookmarksDrawer(ReaderEvent.OnShowBookmarksDrawer) }
            )
        } else {
            Box {
                ReaderFloatingCircleButton(
                    icon = R.drawable.ic_more_vert_rounded_24px,
                    contentDescription = stringResource(id = R.string.more_content_desc),
                    enabled = !lockMenu,
                    highlighted = overflowExpanded,
                    onClick = { overflowExpanded = true }
                )

                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false },
                    offset = DpOffset(x = 0.dp, y = 6.dp),
                    shape = RoundedCornerShape(22.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 3.dp,
                    shadowElevation = 8.dp
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(id = R.string.annotations),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bookmark_rounded_24px),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            overflowExpanded = false
                            showBookmarksDrawer(ReaderEvent.OnShowBookmarksDrawer)
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(id = R.string.audio_match),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_headphones),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            overflowExpanded = false
                            openAudio()
                        }
                    )
                }
            }
        }
    }
}
