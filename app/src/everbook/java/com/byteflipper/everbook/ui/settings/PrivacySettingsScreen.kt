/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.settings

import android.os.Parcelable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.navigator.Screen
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.PrivacyPolicyWebView
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.components.top_bar.ExpressiveLargeTopAppBar
import com.byteflipper.everbook.presentation.navigator.LocalNavigator
import com.byteflipper.everbook.presentation.navigator.NavigatorBackIconButton
import kotlinx.parcelize.Parcelize

@Parcelize
object PrivacySettingsScreen : Screen, Parcelable {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ExpressiveLargeTopAppBar(
                    title = { StyledText(stringResource(R.string.start_privacy_policy_title)) },
                    navigationIcon = { NavigatorBackIconButton(navigateBack = { navigator.pop() }) },
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            }
        ) { padding ->
            EdgeToEdgeContentBox(
                paddingValues = padding,
                showTopScrim = false,
                showBottomScrim = false
            ) {
                PrivacyPolicyWebView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            adaptiveEdgeToEdgeContentPadding(
                                scaffoldPadding = padding,
                                start = 16.dp,
                                end = 16.dp
                            )
                        )
                )
            }
        }
    }
}
