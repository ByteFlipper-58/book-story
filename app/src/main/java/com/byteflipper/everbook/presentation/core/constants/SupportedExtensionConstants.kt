/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.constants

fun provideEbookExtensions() = listOf(
    ".epub",
    ".pdf",
    ".fb2",
    ".txt",
    ".html",
    ".htm",
    ".md"
)

fun provideAudioExtensions() = listOf(
    ".m4b",
    ".m4a",
    ".mp3",
    ".opus",
    ".ogg",
    ".flac",
    ".aac",
    ".wav"
)

fun provideExtensions() = provideEbookExtensions() + provideAudioExtensions()

fun provideImageExtensions() = listOf(
    ".png",
    ".jpg",
    ".jpeg",
    ".gif"
)

fun String.isAudioFileName(): Boolean {
    val lower = lowercase().trim()
    return provideAudioExtensions().any { lower.endsWith(it) }
}

fun String.isEbookFileName(): Boolean {
    val lower = lowercase().trim()
    return provideEbookExtensions().any { lower.endsWith(it) }
}

fun String.isMp4AudioFileName(): Boolean {
    val lower = lowercase().trim()
    return lower.endsWith(".m4b") || lower.endsWith(".m4a") || lower.endsWith(".mp4")
}
