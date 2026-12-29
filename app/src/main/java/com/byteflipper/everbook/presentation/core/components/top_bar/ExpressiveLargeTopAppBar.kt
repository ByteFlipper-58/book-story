/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.top_bar

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.presentation.core.components.common.Tooltip
import com.byteflipper.everbook.presentation.core.components.common.topBarEdgeToEdgeInsets

/**
 * Scroll-aware tonal pill container color provided by [ExpressiveLargeTopAppBar] so back and
 * action buttons smoothly elevate (`surfaceContainerHigh` -> `surfaceContainerHighest`) just
 * like [com.byteflipper.everbook.presentation.book_info.BookInfoTopBar].
 */
val LocalTopBarPillContainerColor = compositionLocalOf<Color?> { null }

/**
 * Borderless circular tonal action button for secondary top app bars matching
 * [com.byteflipper.everbook.presentation.navigator.NavigatorBackIconButton] and
 * [com.byteflipper.everbook.presentation.book_info.BookInfoTopBar].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TopBarActionIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = LocalTopBarPillContainerColor.current
        ?: MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    iconContent: @Composable () -> Unit
) {
    Tooltip(text = contentDescription, enabled = enabled) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(12.dp)
            ),
            modifier = modifier
                .padding(horizontal = 4.dp)
                .size(40.dp)
                .focusProperties { canFocus = false },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = containerColor,
                contentColor = contentColor
            )
        ) {
            iconContent()
        }
    }
}

@Composable
fun TopBarActionIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = LocalTopBarPillContainerColor.current
        ?: MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    TopBarActionIconButton(
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Adaptive Material 3 Expressive top app bar for secondary screens (settings, about,
 * statistics, licenses, dialogs).
 *
 * Uses [LargeFlexibleTopAppBar] on portrait phones and tablets, and automatically switches
 * to a pinned single-row [TopAppBar] in compact-height phone landscape (`screenHeightDp < 480`).
 * Defaults to transparent container colors so full-bleed scrollable content glides smoothly
 * underneath an overlaid [EdgeToEdgeTopScrim] with symmetric landscape safe insets, while
 * keeping back and action buttons styled as borderless tonal pills matching BookInfoTopBar.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLargeTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    containerColor: Color = Color.Transparent,
    scrolledContainerColor: Color = Color.Transparent,
    windowInsets: WindowInsets = topBarEdgeToEdgeInsets()
) {
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = containerColor,
        scrolledContainerColor = scrolledContainerColor
    )
    val isScrolled = scrollBehavior?.state?.let {
        it.overlappedFraction > 0.01f ||
            it.collapsedFraction > 0.01f ||
            it.contentOffset < -1f
    } ?: false
    val pillContainerColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "SecondaryTopBarPillContainer"
    )

    SideEffect {
        if (compactHeight && scrollBehavior != null) {
            // Lock heightOffsetLimit/heightOffset to 0 so the parent Scaffold's
            // exitUntilCollapsedScrollBehavior never consumes pre-scroll or collapses the
            // single-row bar off-screen in landscape while still updating contentOffset.
            if (scrollBehavior.state.heightOffsetLimit != 0f) {
                scrollBehavior.state.heightOffsetLimit = 0f
            }
            if (scrollBehavior.state.heightOffset != 0f) {
                scrollBehavior.state.heightOffset = 0f
            }
        }
    }

    CompositionLocalProvider(LocalTopBarPillContainerColor provides pillContainerColor) {
        if (compactHeight) {
            // Pass scrollBehavior = null so Material 3 SingleRowTopAppBar never attaches
            // adjustHeightOffsetLimit (which overwrites heightOffsetLimit to -barHeight)
            // and always keeps the back button, title, actions, and top scrim pinned.
            if (subtitle != null) {
                TopAppBar(
                    title = title,
                    subtitle = subtitle,
                    modifier = modifier,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    windowInsets = windowInsets,
                    colors = colors,
                    scrollBehavior = null
                )
            } else {
                TopAppBar(
                    title = title,
                    modifier = modifier,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    windowInsets = windowInsets,
                    colors = colors,
                    scrollBehavior = null
                )
            }
        } else {
            LargeFlexibleTopAppBar(
                title = title,
                modifier = modifier,
                subtitle = subtitle,
                navigationIcon = navigationIcon,
                actions = actions,
                windowInsets = windowInsets,
                colors = colors,
                scrollBehavior = scrollBehavior
            )
        }
    }
}
