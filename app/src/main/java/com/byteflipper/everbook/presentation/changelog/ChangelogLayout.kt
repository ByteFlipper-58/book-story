/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.changelog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.changelog.ChangelogBlock
import com.byteflipper.everbook.domain.changelog.ChangelogPage
import com.byteflipper.everbook.domain.changelog.ChangelogRelease
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.components.placeholder.EmptyPlaceholder
import com.byteflipper.everbook.presentation.core.constants.provideLanguages
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.byteflipper.everbook.ui.changelog.ChangelogEvent
import com.byteflipper.everbook.ui.changelog.ChangelogState
import java.util.Locale

private val ChangelogQuoteShape = RoundedCornerShape(16.dp)

@Composable
fun ChangelogLayout(
    state: ChangelogState,
    paddingValues: PaddingValues,
    listState: LazyListState,
    onEvent: (ChangelogEvent) -> Unit
) {
    when {
        state.isLoading -> ChangelogLoading(paddingValues)
        state.selectedRelease == null -> ChangelogEmpty(paddingValues = paddingValues)
        else -> ChangelogReleaseLayout(
            paddingValues = paddingValues,
            listState = listState,
            release = state.selectedRelease,
            onEvent = onEvent
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChangelogLoading(paddingValues: PaddingValues) {
    EdgeToEdgeContentBox(paddingValues = paddingValues, showBottomScrim = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(adaptiveEdgeToEdgeContentPadding(scaffoldPadding = paddingValues)),
            contentAlignment = Alignment.Center
        ) {
            LoadingIndicator(modifier = Modifier.size(48.dp))
        }
    }
}

@Composable
private fun ChangelogEmpty(paddingValues: PaddingValues) {
    EdgeToEdgeContentBox(paddingValues = paddingValues, showBottomScrim = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(adaptiveEdgeToEdgeContentPadding(scaffoldPadding = paddingValues))
        ) {
            EmptyPlaceholder(
                message = stringResource(id = R.string.changelog_empty),
                icon = painterResource(id = R.drawable.ic_new_releases_rounded_24px)
            )
        }
    }
}

@Composable
private fun ChangelogReleaseLayout(
    paddingValues: PaddingValues,
    listState: LazyListState,
    release: ChangelogRelease,
    onEvent: (ChangelogEvent) -> Unit
) {
    val pages = release.pages
    val showLanguageDock = release.availableLocales.size > 1
    val density = LocalDensity.current
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val dockHeightDp = if (showLanguageDock) {
        with(density) { dockHeightPx.toDp() }
    } else {
        0.dp
    }
    val scrimSurface = MaterialTheme.colorScheme.surface
    val bottomScrimBrush = remember(scrimSurface) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.35f to scrimSurface.copy(alpha = 0.28f),
            0.72f to scrimSurface.copy(alpha = 0.72f),
            1f to scrimSurface.copy(alpha = 0.94f)
        )
    }

    LaunchedEffect(release.versionCode, release.locale) {
        listState.scrollToItem(0)
    }

    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        showBottomScrim = !showLanguageDock
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumnWithScrollbar(
                parentModifier = Modifier.fillMaxSize(),
                modifier = Modifier.fillMaxSize(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
                contentPadding = adaptiveEdgeToEdgeContentPadding(
                    scaffoldPadding = paddingValues,
                    start = SettingsSectionHorizontalPadding,
                    top = 12.dp,
                    end = SettingsSectionHorizontalPadding,
                    bottom = if (showLanguageDock) {
                        maxOf(dockHeightDp, 56.dp) + 28.dp
                    } else {
                        24.dp
                    }
                )
            ) {
                itemsIndexed(
                    items = pages,
                    key = { index, page -> "${release.versionCode}-$index-${page.title}" }
                ) { index, page ->
                    ChangelogPageItem(
                        index = index,
                        page = page,
                        shape = settingsSegmentedShape(
                            index = index,
                            count = pages.size
                        )
                    )
                }
            }

            if (showLanguageDock) {
                val navBarBottom = WindowInsets.navigationBars
                    .asPaddingValues()
                    .calculateBottomPadding()
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(maxOf(dockHeightDp, 56.dp) + 36.dp + navBarBottom)
                        .background(bottomScrimBrush)
                )

                ChangelogFloatingLanguageDock(
                    release = release,
                    onEvent = onEvent,
                    onCapsuleHeightChanged = { dockHeightPx = it },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChangelogFloatingLanguageDock(
    release: ChangelogRelease,
    onEvent: (ChangelogEvent) -> Unit,
    onCapsuleHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val languages = remember { provideLanguages().toMap() }
    val locales = release.availableLocales
    val rowState = rememberLazyListState()

    val selectedIndex = locales.indexOf(release.locale).coerceAtLeast(0)
    LaunchedEffect(selectedIndex) {
        rowState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }

    val toggleColors = FilledTonalToggleButtonDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

    val languageDockDescription = stringResource(id = R.string.changelog_language_title)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .semantics { contentDescription = languageDockDescription }
                .onSizeChanged { onCapsuleHeightChanged(it.height) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            LazyRow(
                state = rowState,
                modifier = Modifier
                    .padding(6.dp)
                    .clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(
                    items = locales,
                    key = { _, language -> language }
                ) { index, language ->
                    val selected = language == release.locale
                    val shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        locales.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    FilledTonalToggleButton(
                        checked = selected,
                        onCheckedChange = { checked ->
                            if (checked && !selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEvent(ChangelogEvent.OnSelectLanguage(language))
                            }
                        },
                        shapes = shapes,
                        colors = toggleColors,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        StyledText(
                            text = languages[language] ?: language.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogPageItem(
    index: Int,
    page: ChangelogPage,
    shape: RoundedCornerShape
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    StyledText(
                        text = (index + 1).toString().padStart(2, '0'),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                }

                StyledText(
                    text = page.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp
                    )
                )
            }

            page.blocks.forEach { block ->
                ChangelogBlockItem(block = block)
            }
        }
    }
}

@Composable
private fun ChangelogBlockItem(block: ChangelogBlock) {
    when (block) {
        is ChangelogBlock.Paragraph -> {
            StyledText(
                text = block.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            )
        }

        is ChangelogBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                block.items.forEach { bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                        )
                        StyledText(
                            text = bullet,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 22.sp
                            )
                        )
                    }
                }
            }
        }

        is ChangelogBlock.Heading -> {
            StyledText(
                text = block.text,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }

        is ChangelogBlock.Quote -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = ChangelogQuoteShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    StyledText(
                        text = block.text,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 22.sp
                        )
                    )
                }
            }
        }
    }
}
