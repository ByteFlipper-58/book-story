/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.settings.reader.font.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.byteflipper.everbook.R
import com.byteflipper.everbook.data.font.CustomFontStore
import com.byteflipper.everbook.presentation.core.components.common.AnimatedVisibility
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.constants.provideFonts
import com.byteflipper.everbook.presentation.settings.components.SettingsSubcategoryTitle
import com.byteflipper.everbook.ui.main.MainEvent
import com.byteflipper.everbook.ui.main.MainModel

@Composable
fun FontFamilyOption() {
    val mainModel = hiltViewModel<MainModel>()
    val state = mainModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshToken by remember { mutableStateOf(0) }
    val fonts = remember(context, refreshToken) { provideFonts(context) }
    val importFonts = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val importedFonts = withContext(Dispatchers.IO) {
                    uris.mapNotNull { CustomFontStore.import(context, it) }
                }
                if (importedFonts.isNotEmpty()) {
                    refreshToken++
                    mainModel.onEvent(MainEvent.OnChangeFontFamily(importedFonts.last().id))
                }
            }
        }
    }

    val fontFamily = remember(state.value.fontFamily, fonts) {
        fonts.run {
            find {
                it.id == state.value.fontFamily
            } ?: get(0)
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        SettingsSubcategoryTitle(
            title = stringResource(R.string.font_family_option),
            padding = 0.dp
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            fonts.forEach { item ->
                val selected = item.id == fontFamily.id
                ExpressiveFontChip(
                    title = item.fontName.asString(),
                    font = item.font,
                    selected = selected,
                    canRemove = selected && item.id.startsWith("custom:"),
                    onClick = { mainModel.onEvent(MainEvent.OnChangeFontFamily(item.id)) },
                    onRemove = {
                        CustomFontStore.delete(context, item.id)
                        refreshToken++
                        val fallbackId = fonts.firstOrNull { it.id != item.id }?.id
                            ?: provideFonts().first().id
                        mainModel.onEvent(MainEvent.OnChangeFontFamily(fallbackId))
                    }
                )
            }
            ImportFontChip(
                onClick = {
                    importFonts.launch(
                        arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype")
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveFontChip(
    title: String,
    font: FontFamily,
    selected: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 20.dp else 12.dp,
        animationSpec = spatialSpec,
        label = "FontChipCornerRadius"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = colorSpec,
        label = "FontChipContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "FontChipContent"
    )

    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .clickable(enabled = !selected, onClick = onClick)
            .padding(
                start = if (selected) 12.dp else 14.dp,
                end = if (canRemove) 8.dp else 14.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally() + scaleIn() + fadeIn(),
            exit = shrinkHorizontally() + scaleOut() + fadeOut()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_done_rounded_24px),
                    contentDescription = stringResource(id = R.string.selected_content_desc),
                    modifier = Modifier.size(16.dp),
                    tint = contentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
        }

        StyledText(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = font,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        AnimatedVisibility(
            visible = canRemove,
            enter = expandHorizontally() + scaleIn() + fadeIn(),
            exit = shrinkHorizontally() + scaleOut() + fadeOut()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(contentColor.copy(alpha = 0.14f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_rounded_24px),
                        contentDescription = stringResource(R.string.remove_font),
                        modifier = Modifier.size(14.dp),
                        tint = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportFontChip(
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add_rounded_24px),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        StyledText(
            text = stringResource(R.string.import_font),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            maxLines = 1
        )
    }
}
