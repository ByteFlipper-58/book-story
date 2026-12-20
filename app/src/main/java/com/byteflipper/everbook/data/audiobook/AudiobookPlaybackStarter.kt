/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import android.content.Context
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudiobookPlaybackStarter @Inject constructor() {

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    fun start(context: Context) {
        val intent = Intent(context, AudiobookPlaybackService::class.java)
        context.startService(intent)
    }

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    fun stop(context: Context) {
        context.stopService(Intent(context, AudiobookPlaybackService::class.java))
    }
}
