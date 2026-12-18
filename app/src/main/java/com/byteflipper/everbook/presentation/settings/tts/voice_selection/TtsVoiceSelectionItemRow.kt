/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.tts.voice_selection

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.tts.TtsVoice
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import java.util.Locale

@Composable
internal fun TtsVoiceSelectionItemRow(
    voice: TtsVoice,
    selected: Boolean,
    previewing: Boolean,
    onPreview: () -> Unit,
    onClick: () -> Unit
) {
    val languages = voice.languages.ifEmpty {
        listOfNotNull(voice.localeTag.takeIf { it.isNotBlank() })
    }
    val ownedBadge = stringResource(id = R.string.tts_voice_badge_owned)
    val networkLabel = if (voice.authorName.isBlank() && voice.languages.isNotEmpty()) {
        stringResource(
            id = if (voice.isNetwork) {
                R.string.tts_voice_system_network
            } else {
                R.string.tts_voice_system_local
            }
        )
    } else {
        ""
    }
    val subtitle = buildList {
        if (voice.authorName.isNotBlank()) add(voice.authorName)
        val langs = languages.take(3).joinToString(", ") { languageLabel(it) }
        if (langs.isNotBlank()) add(langs)
        if (networkLabel.isNotBlank()) add(networkLabel)
        if (voice.isOwned) add(ownedBadge)
        if (voice.description.isNotBlank()) add(voice.description)
    }.joinToString(" · ")

    TtsVoiceSelectionItemRow(
        title = voice.name,
        subtitle = subtitle.ifBlank { voice.id },
        selected = selected,
        previewing = previewing,
        marked = voice.isMarked,
        coverUrl = voice.coverImageUrl.takeIf { it.isNotBlank() },
        onPreview = onPreview,
        onClick = onClick
    )
}

@Composable
internal fun TtsVoiceSelectionItemRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    previewing: Boolean,
    marked: Boolean,
    coverUrl: String?,
    onPreview: (() -> Unit)?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VoiceLeadingIcon(
                coverUrl = coverUrl,
                selected = selected
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StyledText(
                        text = title,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    if (marked) {
                        Icon(
                            painter = painterResource(R.drawable.ic_bookmark_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                StyledText(
                    text = subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            if (onPreview != null) {
                IconButton(
                    onClick = onPreview,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            if (previewing) R.drawable.ic_pause_rounded_24px
                            else R.drawable.ic_play_arrow_rounded_24px
                        ),
                        contentDescription = stringResource(
                            id = R.string.tts_voice_preview_content_desc
                        ),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = 58.dp, end = 18.dp))
}

@Composable
private fun VoiceLeadingIcon(
    coverUrl: String?,
    selected: Boolean
) {
    val shape = RoundedCornerShape(8.dp)
    if (coverUrl != null) {
        val context = LocalContext.current
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(Uri.parse(coverUrl))
                .crossfade(true)
                .build(),
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .clip(shape),
            contentScale = ContentScale.Crop
        )
    } else {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = shape,
            color = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(
                        if (selected) R.drawable.ic_check_circle_rounded_24px
                        else R.drawable.ic_person_rounded_24px
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

private fun languageLabel(code: String): String {
    val normalized = code.trim().lowercase(Locale.ROOT).substringBefore('-')
    if (normalized.isBlank()) return code
    return runCatching {
        Locale.forLanguageTag(normalized).getDisplayLanguage(Locale.getDefault())
            .replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
            .ifBlank { code.uppercase(Locale.ROOT) }
    }.getOrDefault(code.uppercase(Locale.ROOT))
}
