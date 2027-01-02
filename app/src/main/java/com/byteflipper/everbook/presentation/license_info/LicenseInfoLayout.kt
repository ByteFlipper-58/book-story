/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.license_info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsCardOuterRadius
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.mikepenz.aboutlibraries.entity.Library

private val LicenseInfoSummaryShape = RoundedCornerShape(SettingsCardOuterRadius)

@Composable
fun LicenseInfoLayout(
    library: Library,
    paddingValues: PaddingValues,
    listState: LazyListState
) {
    val licenses = remember(library) { library.licenses.toList() }
    val author = remember(library) {
        library.developers
            .mapNotNull { it.name?.takeIf(String::isNotBlank) }
            .joinToString(", ")
            .ifBlank { library.organization?.name.orEmpty() }
    }
    val version = library.artifactVersion?.takeIf { it.isNotBlank() }

    EdgeToEdgeContentBox(paddingValues = paddingValues) {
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
                bottom = 24.dp
            )
        ) {
            if (author.isNotBlank() || version != null) {
                item(key = "license_info_summary") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LicenseInfoSummaryShape,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (author.isNotBlank()) {
                                    StyledText(
                                        text = author,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        maxLines = 2
                                    )
                                }
                                StyledText(
                                    text = library.uniqueId,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 2
                                )
                            }

                            if (version != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    StyledText(
                                        text = version,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            itemsIndexed(
                items = licenses,
                key = { _, it -> it.name }
            ) { index, license ->
                LicenseInfoItem(
                    license = license,
                    shape = settingsSegmentedShape(
                        index = index,
                        count = licenses.size
                    ),
                    initiallyExpanded = licenses.size == 1
                )
            }
        }
    }
}