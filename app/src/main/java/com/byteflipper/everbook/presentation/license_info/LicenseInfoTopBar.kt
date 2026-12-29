/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.license_info

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mikepenz.aboutlibraries.entity.Library
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveLargeTopAppBar
import com.byteflipper.everbook.presentation.core.components.top_bar.TopBarActionIconButton
import com.byteflipper.everbook.presentation.navigator.NavigatorBackIconButton
import com.byteflipper.everbook.ui.about.AboutEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseInfoTopBar(
    library: Library,
    scrollBehavior: TopAppBarScrollBehavior,
    navigateToBrowserPage: (AboutEvent.OnNavigateToBrowserPage) -> Unit,
    navigateBack: () -> Unit
) {
    val context = LocalContext.current

    ExpressiveLargeTopAppBar(
        title = {
            StyledText(
                text = library.name,
                maxLines = 1
            )
        },
        navigationIcon = {
            NavigatorBackIconButton(navigateBack = navigateBack)
        },
        actions = {
            val website = library.website
            if (!website.isNullOrBlank()) {
                TopBarActionIconButton(
                    icon = R.drawable.ic_language_rounded_24px,
                    contentDescription = stringResource(id = R.string.open_in_web_content_desc),
                    onClick = {
                        navigateToBrowserPage(
                            AboutEvent.OnNavigateToBrowserPage(
                                page = website,
                                context = context
                            )
                        )
                    }
                )
            }
        },
        scrollBehavior = scrollBehavior
    )
}