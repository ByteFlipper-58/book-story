/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.navigator

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.domain.navigator.Navigator

val LocalNavigator = compositionLocalOf<Navigator> { error("Navigator was not passed.") }

/**
 * Total height occupied at the bottom of the screen by the overlaid floating navigation dock
 * (and any floating playback bar stacked above it) on compact screens, or 0.dp when docked/rail.
 */
val LocalFloatingNavBottomInset = compositionLocalOf { 0.dp }

/**
 * True when compact floating capsule navigation is active (phone layout), so overlaid mini-players
 * match the floating capsule styling instead of edge-to-edge docked bars.
 */
val LocalFloatingNavEnabled = compositionLocalOf { false }