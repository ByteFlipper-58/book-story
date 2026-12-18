/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.tts.TtsSleepTimerMode
import com.byteflipper.everbook.domain.ui.UIText

@Preview(name = "Phone", widthDp = 384, heightDp = 832)
@Preview(name = "Compact", widthDp = 320, heightDp = 640, fontScale = 1.15f)
@Preview(name = "Landscape", widthDp = 840, heightDp = 420)
@Preview(
    name = "Dark",
    widthDp = 384,
    heightDp = 832,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun FullscreenPlayerPreview() {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        ReaderTtsFullscreenPlayer(
            book = Book(
                title = "Мастер и Маргарита",
                author = UIText.StringValue("Михаил Булгаков"),
                description = null,
                filePath = "",
                coverImage = null,
                scrollIndex = 0,
                scrollOffset = 0,
                progress = 0f,
                lastOpened = null
            ),
            text = emptyList(),
            player = TtsPlayerUiState(
                status = com.byteflipper.everbook.domain.tts.TtsPlaybackStatus.Playing,
                ttsCurrentPositionMs = 1_920_000L,
                ttsTotalDurationMs = 5_400_000L,
                ttsVoiceName = "Голос по умолчанию"
            ),
            actions = TtsPlayerActions(),
            onCollapse = {},
            onOpenChapters = {}
        )
    }
}
