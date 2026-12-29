/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.byteflipper.everbook.domain.ui.ThemeContrast

private val ThemeColorAnimationSpec = MotionScheme.expressive().defaultEffectsSpec<Color>()

@Composable
private fun animateColor(targetColor: Color): Color {
    return animateColorAsState(
        targetValue = targetColor,
        animationSpec = ThemeColorAnimationSpec,
        label = "theme_color"
    ).value
}

@Composable
fun animateColorScheme(targetColorScheme: ColorScheme): ColorScheme {
    return targetColorScheme.copy(
        primary = animateColor(targetColor = targetColorScheme.primary),
        onPrimary = animateColor(targetColor = targetColorScheme.onPrimary),
        primaryContainer = animateColor(targetColor = targetColorScheme.primaryContainer),
        onPrimaryContainer = animateColor(targetColor = targetColorScheme.onPrimaryContainer),
        secondary = animateColor(targetColor = targetColorScheme.secondary),
        onSecondary = animateColor(targetColor = targetColorScheme.onSecondary),
        secondaryContainer = animateColor(targetColor = targetColorScheme.secondaryContainer),
        onSecondaryContainer = animateColor(targetColor = targetColorScheme.onSecondaryContainer),
        tertiary = animateColor(targetColor = targetColorScheme.tertiary),
        onTertiary = animateColor(targetColor = targetColorScheme.onTertiary),
        tertiaryContainer = animateColor(targetColor = targetColorScheme.tertiaryContainer),
        onTertiaryContainer = animateColor(targetColor = targetColorScheme.onTertiaryContainer),
        error = animateColor(targetColor = targetColorScheme.error),
        errorContainer = animateColor(targetColor = targetColorScheme.errorContainer),
        onError = animateColor(targetColor = targetColorScheme.onError),
        onErrorContainer = animateColor(targetColor = targetColorScheme.onErrorContainer),
        background = animateColor(targetColor = targetColorScheme.background),
        onBackground = animateColor(targetColor = targetColorScheme.onBackground),
        surface = animateColor(targetColor = targetColorScheme.surface),
        onSurface = animateColor(targetColor = targetColorScheme.onSurface),
        surfaceVariant = animateColor(targetColor = targetColorScheme.surfaceVariant),
        onSurfaceVariant = animateColor(targetColor = targetColorScheme.onSurfaceVariant),
        outline = animateColor(targetColor = targetColorScheme.outline),
        inverseOnSurface = animateColor(targetColor = targetColorScheme.inverseOnSurface),
        inverseSurface = animateColor(targetColor = targetColorScheme.inverseSurface),
        inversePrimary = animateColor(targetColor = targetColorScheme.inversePrimary),
        surfaceTint = animateColor(targetColor = targetColorScheme.surfaceTint),
        outlineVariant = animateColor(targetColor = targetColorScheme.outlineVariant),
        scrim = animateColor(targetColor = targetColorScheme.scrim),
        surfaceBright = animateColor(targetColor = targetColorScheme.surfaceBright),
        surfaceDim = animateColor(targetColor = targetColorScheme.surfaceDim),
        surfaceContainer = animateColor(targetColor = targetColorScheme.surfaceContainer),
        surfaceContainerHigh = animateColor(targetColor = targetColorScheme.surfaceContainerHigh),
        surfaceContainerHighest = animateColor(targetColor = targetColorScheme.surfaceContainerHighest),
        surfaceContainerLow = animateColor(targetColor = targetColorScheme.surfaceContainerLow),
        surfaceContainerLowest = animateColor(targetColor = targetColorScheme.surfaceContainerLowest),
        primaryFixed = animateColor(targetColor = targetColorScheme.primaryFixed),
        primaryFixedDim = animateColor(targetColor = targetColorScheme.primaryFixedDim),
        onPrimaryFixed = animateColor(targetColor = targetColorScheme.onPrimaryFixed),
        onPrimaryFixedVariant = animateColor(targetColor = targetColorScheme.onPrimaryFixedVariant),
        secondaryFixed = animateColor(targetColor = targetColorScheme.secondaryFixed),
        secondaryFixedDim = animateColor(targetColor = targetColorScheme.secondaryFixedDim),
        onSecondaryFixed = animateColor(targetColor = targetColorScheme.onSecondaryFixed),
        onSecondaryFixedVariant = animateColor(targetColor = targetColorScheme.onSecondaryFixedVariant),
        tertiaryFixed = animateColor(targetColor = targetColorScheme.tertiaryFixed),
        tertiaryFixedDim = animateColor(targetColor = targetColorScheme.tertiaryFixedDim),
        onTertiaryFixed = animateColor(targetColor = targetColorScheme.onTertiaryFixed),
        onTertiaryFixedVariant = animateColor(targetColor = targetColorScheme.onTertiaryFixedVariant),
    )
}

@Composable
fun animatedColorScheme(
    theme: Theme,
    isDark: Boolean,
    isPureDark: Boolean,
    themeContrast: ThemeContrast
): ColorScheme {
    val colorScheme = colorScheme(
        theme = theme,
        darkTheme = isDark,
        isPureDark = isPureDark,
        themeContrast = themeContrast
    )

    return animateColorScheme(targetColorScheme = colorScheme)
}