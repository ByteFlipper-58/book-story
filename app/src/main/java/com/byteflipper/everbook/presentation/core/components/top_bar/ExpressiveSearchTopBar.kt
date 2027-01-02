/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.core.components.top_bar

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.Tooltip
import com.byteflipper.everbook.presentation.navigator.LocalFloatingNavStartInset
import com.byteflipper.everbook.presentation.navigator.LocalFloatingTopBarInset
import com.byteflipper.everbook.presentation.navigator.navigatorBottomSheetChannel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

private enum class SearchTopBarMode {
    IDLE,
    SEARCH,
    SELECTION
}

/**
 * Hosts full-bleed scrollable screen content underneath an overlaid transparent floating top bar
 * and a soft top gradient scrim mirroring the floating bottom navigation dock.
 *
 * Publishes the measured top chrome height via [LocalFloatingTopBarInset] so scrolling lists and
 * pull-to-refresh indicators clear the floating chrome at rest while gliding softly behind it.
 */
@Composable
fun FloatingTopBarHost(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topInset = with(density) { topBarHeightPx.toDp() }
    val scrimSurface = MaterialTheme.colorScheme.surface

    CompositionLocalProvider(LocalFloatingTopBarInset provides topInset) {
        Box(modifier = modifier.fillMaxSize()) {
            content()

            // Soft non-interactive top gradient scrim mirroring the bottom floating dock scrim.
            if (topInset > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(topInset + 22.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to scrimSurface.copy(alpha = 0.94f),
                                0.56f to scrimSurface.copy(alpha = 0.66f),
                                0.84f to scrimSurface.copy(alpha = 0.22f),
                                1f to Color.Transparent
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topBarHeightPx = it.height }
            ) {
                topBar()
            }
        }
    }
}

/**
 * Material 3 Expressive split-capsule floating top bar for primary navigation screens.
 *
 * Idle layout:
 * - Left: standalone circular search button
 * - Center: floating capsule with screen title and optional count badge
 * - Right: floating actions capsule (filter / sweep + overflow menu)
 *
 * On search activation:
 * - Left search icon morphs smoothly (rotate + scale + fade) into Close `X`
 * - Right actions capsule smoothly collapses & fades out
 * - Center title capsule seamlessly expands into the search input field across the freed width
 *
 * On contextual multi-selection:
 * - All 3 capsules tint to `primaryContainer` with Close `X`, selected count, and contextual actions
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, FlowPreview::class)
@Composable
fun ExpressiveSearchTopBar(
    title: String,
    isScrolled: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    focusRequester: FocusRequester,
    onSearchVisibilityChange: (Boolean) -> Unit,
    onRequestFocus: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: String? = null,
    hasSelectedItems: Boolean = false,
    selectionTitle: String = "",
    onClearSelection: () -> Unit = {},
    idleActions: @Composable RowScope.() -> Unit = {},
    selectionActions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable ColumnScope.() -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val compactHeight = configuration.screenHeightDp < 480
    val isWideScreen = configuration.screenWidthDp >= 600
    val haptic = LocalHapticFeedback.current

    val mode = when {
        hasSelectedItems -> SearchTopBarMode.SELECTION
        showSearch -> SearchTopBarMode.SEARCH
        else -> SearchTopBarMode.IDLE
    }
    val isCloseIcon = mode != SearchTopBarMode.IDLE
    val showRightCapsule = isWideScreen || mode != SearchTopBarMode.SEARCH

    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val defaultSpatialFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val defaultSpatialIntSize = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

    val idleContainer = if (isScrolled) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val idleBorder = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isScrolled) 0.52f else 0.44f
    )

    val leftContainerColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.primaryContainer
            SearchTopBarMode.SEARCH -> MaterialTheme.colorScheme.secondaryContainer
            SearchTopBarMode.IDLE -> idleContainer
        },
        animationSpec = colorSpec,
        label = "SearchButtonContainer"
    )
    val leftContentColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.onPrimaryContainer
            SearchTopBarMode.SEARCH -> MaterialTheme.colorScheme.onSecondaryContainer
            SearchTopBarMode.IDLE -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "SearchButtonContent"
    )
    val leftBorderColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            SearchTopBarMode.SEARCH -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
            SearchTopBarMode.IDLE -> idleBorder
        },
        animationSpec = colorSpec,
        label = "SearchButtonBorder"
    )

    val centerContainerColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.primaryContainer
            SearchTopBarMode.SEARCH -> MaterialTheme.colorScheme.surfaceContainerHighest
            SearchTopBarMode.IDLE -> idleContainer
        },
        animationSpec = colorSpec,
        label = "CenterCapsuleContainer"
    )
    val centerContentColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "CenterCapsuleContent"
    )
    val centerBorderColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            SearchTopBarMode.SEARCH -> MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
            SearchTopBarMode.IDLE -> idleBorder
        },
        animationSpec = colorSpec,
        label = "CenterCapsuleBorder"
    )

    val rightContainerColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.primaryContainer
            else -> idleContainer
        },
        animationSpec = colorSpec,
        label = "RightCapsuleContainer"
    )
    val rightContentColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "RightCapsuleContent"
    )
    val rightBorderColor by animateColorAsState(
        targetValue = when (mode) {
            SearchTopBarMode.SELECTION -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else -> idleBorder
        },
        animationSpec = colorSpec,
        label = "RightCapsuleBorder"
    )

    val leftInteractionSource = remember { MutableInteractionSource() }
    val leftPressed by leftInteractionSource.collectIsPressedAsState()
    val leftScale by animateFloatAsState(
        targetValue = if (leftPressed) 0.91f else 1f,
        animationSpec = fastSpatialFloat,
        label = "SearchButtonPressScale"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (isCloseIcon) 90f else 0f,
        animationSpec = defaultSpatialFloat,
        label = "SearchToCloseRotation"
    )

    val topBarInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    val floatingStartInset = LocalFloatingNavStartInset.current
    val capsuleHeight = if (compactHeight) 48.dp else 52.dp
    val innerCapsuleHorizontalPadding = if (compactHeight) 4.dp else 6.dp
    val verticalPadding = if (compactHeight) 4.dp else 6.dp

    val leftActionDescription = stringResource(
        id = when (mode) {
            SearchTopBarMode.SELECTION -> R.string.clear_selected_items_content_desc
            SearchTopBarMode.SEARCH -> R.string.exit_search_content_desc
            SearchTopBarMode.IDLE -> R.string.search_content_desc
        }
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(topBarInsets),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 14.dp + floatingStartInset,
                    end = 14.dp,
                    top = verticalPadding,
                    bottom = verticalPadding
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = if (isWideScreen) 640.dp else 600.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Standalone circular Search <-> Close (X) button
                Tooltip(text = leftActionDescription) {
                    Surface(
                        modifier = Modifier
                            .size(capsuleHeight)
                            .graphicsLayer {
                                scaleX = leftScale
                                scaleY = leftScale
                            },
                        shape = CircleShape,
                        color = leftContainerColor,
                        contentColor = leftContentColor,
                        tonalElevation = if (mode == SearchTopBarMode.IDLE) 2.dp else 0.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(width = 1.dp, color = leftBorderColor)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = leftInteractionSource,
                                    indication = androidx.compose.material3.ripple(),
                                    role = Role.Button,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        when (mode) {
                                            SearchTopBarMode.SELECTION -> onClearSelection()
                                            SearchTopBarMode.SEARCH -> onSearchVisibilityChange(false)
                                            SearchTopBarMode.IDLE -> onSearchVisibilityChange(true)
                                        }
                                    }
                                )
                                .focusProperties { canFocus = false },
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isCloseIcon,
                                transitionSpec = {
                                    (fadeIn(fadeSpec) + scaleIn(
                                        initialScale = 0.55f,
                                        animationSpec = defaultSpatialFloat
                                    )).togetherWith(
                                        fadeOut(fadeSpec) + scaleOut(
                                            targetScale = 0.55f,
                                            animationSpec = defaultSpatialFloat
                                        )
                                    )
                                },
                                label = "SearchCloseIconMorph"
                            ) { showingClose ->
                                Icon(
                                    painter = painterResource(
                                        id = if (showingClose) {
                                            R.drawable.ic_close_rounded_24px
                                        } else {
                                            R.drawable.ic_search_rounded_24px
                                        }
                                    ),
                                    contentDescription = leftActionDescription,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            rotationZ = if (showingClose) {
                                                iconRotation - 90f
                                            } else {
                                                iconRotation
                                            }
                                        }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // 2. Center floating capsule: Title + count <-> Expanded Search input <-> Selection count
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(capsuleHeight),
                    shape = CircleShape,
                    color = centerContainerColor,
                    contentColor = centerContentColor,
                    tonalElevation = if (mode == SearchTopBarMode.SELECTION) 0.dp else 2.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(width = 1.dp, color = centerBorderColor)
                ) {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            (fadeIn(fadeSpec) + scaleIn(
                                initialScale = 0.94f,
                                animationSpec = fastSpatialFloat
                            )).togetherWith(
                                fadeOut(fadeSpec) + scaleOut(
                                    targetScale = 0.94f,
                                    animationSpec = fastSpatialFloat
                                )
                            )
                        },
                        label = "CenterCapsuleMode"
                    ) { targetMode ->
                        when (targetMode) {
                            SearchTopBarMode.IDLE -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StyledText(
                                        text = title,
                                        modifier = Modifier.weight(1f, fill = false),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        maxLines = 1
                                    )
                                    if (!badgeCount.isNullOrEmpty()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        StyledText(
                                            text = badgeCount,
                                            modifier = Modifier
                                                .background(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = CircleShape
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            SearchTopBarMode.SEARCH -> {
                                val keyboardManager = LocalSoftwareKeyboardController.current
                                val textFieldState = rememberTextFieldState(initialText = searchQuery)

                                LaunchedEffect(textFieldState) {
                                    snapshotFlow { textFieldState.text.toString() }
                                        .debounce(50)
                                        .collectLatest { latest ->
                                            if (latest == searchQuery) return@collectLatest
                                            onSearchQueryChange(latest)
                                        }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 18.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        state = textFieldState,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = ImeAction.Search
                                        ),
                                        onKeyboardAction = {
                                            onSearchQueryChange(textFieldState.text.toString())
                                            onSearch()
                                            keyboardManager?.hide()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(focusRequester)
                                            .onGloballyPositioned { onRequestFocus() },
                                        decorator = { innerTextField ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (textFieldState.text.isEmpty()) {
                                                    StyledText(
                                                        text = stringResource(id = R.string.search_field_empty),
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )

                                    AnimatedVisibility(
                                        visible = textFieldState.text.isNotEmpty(),
                                        enter = fadeIn(fadeSpec) + scaleIn(
                                            initialScale = 0.7f,
                                            animationSpec = fastSpatialFloat
                                        ),
                                        exit = fadeOut(fadeSpec) + scaleOut(
                                            targetScale = 0.7f,
                                            animationSpec = fastSpatialFloat
                                        )
                                    ) {
                                        ExpressiveCapsuleIconButton(
                                            icon = R.drawable.ic_cancel_rounded_24px,
                                            contentDescription = R.string.clear_selected_items_content_desc,
                                            iconSize = 19.dp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            onClick = {
                                                textFieldState.clearText()
                                                onSearchQueryChange("")
                                                onSearch()
                                            }
                                        )
                                    }
                                }
                            }

                            SearchTopBarMode.SELECTION -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StyledText(
                                        text = selectionTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Right floating actions capsule (smoothly collapses out in Search mode)
                AnimatedVisibility(
                    visible = showRightCapsule,
                    enter = expandHorizontally(
                        expandFrom = Alignment.End,
                        clip = false,
                        animationSpec = defaultSpatialIntSize
                    ) + fadeIn(fadeSpec) + scaleIn(
                        initialScale = 0.78f,
                        transformOrigin = TransformOrigin(1f, 0.5f),
                        animationSpec = defaultSpatialFloat
                    ),
                    exit = shrinkHorizontally(
                        shrinkTowards = Alignment.End,
                        clip = false,
                        animationSpec = defaultSpatialIntSize
                    ) + fadeOut(fadeSpec) + scaleOut(
                        targetScale = 0.78f,
                        transformOrigin = TransformOrigin(1f, 0.5f),
                        animationSpec = defaultSpatialFloat
                    )
                ) {
                    val rightCapsulePressState = remember { RightCapsulePressState() }
                    LaunchedEffect(hasSelectedItems, showRightCapsule) {
                        rightCapsulePressState.clear()
                    }
                    val fullCapsuleRadius = capsuleHeight / 2
                    val pressedCapsuleRadius = if (compactHeight) 15.dp else 16.dp
                    val rightCapsuleStartRadius by animateDpAsState(
                        targetValue = if (rightCapsulePressState.startPressed) {
                            pressedCapsuleRadius
                        } else {
                            fullCapsuleRadius
                        },
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "RightCapsuleStartRadius"
                    )
                    val rightCapsuleEndRadius by animateDpAsState(
                        targetValue = if (rightCapsulePressState.endPressed) {
                            pressedCapsuleRadius
                        } else {
                            fullCapsuleRadius
                        },
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "RightCapsuleEndRadius"
                    )
                    val rightCapsuleShape = RoundedCornerShape(
                        topStart = rightCapsuleStartRadius,
                        bottomStart = rightCapsuleStartRadius,
                        topEnd = rightCapsuleEndRadius,
                        bottomEnd = rightCapsuleEndRadius
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            modifier = Modifier.height(capsuleHeight),
                            shape = rightCapsuleShape,
                            color = rightContainerColor,
                            contentColor = rightContentColor,
                            tonalElevation = if (mode == SearchTopBarMode.SELECTION) 0.dp else 2.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(width = 1.dp, color = rightBorderColor)
                        ) {
                            CompositionLocalProvider(
                                LocalRightCapsulePressState provides rightCapsulePressState
                            ) {
                                AnimatedContent(
                                    targetState = hasSelectedItems,
                                    transitionSpec = {
                                        (fadeIn(fadeSpec) + scaleIn(
                                            initialScale = 0.85f,
                                            animationSpec = fastSpatialFloat
                                        )).togetherWith(fadeOut(fadeSpec))
                                    },
                                    label = "RightCapsuleActions"
                                ) { selecting ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = innerCapsuleHorizontalPadding),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selecting) {
                                            selectionActions()
                                        } else {
                                            idleActions()
                                            ExpressiveCapsuleIconButton(
                                                icon = R.drawable.ic_more_vert_rounded_24px,
                                                contentDescription = R.string.more_content_desc,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                edge = CapsuleEdge.End,
                                                onClick = { navigatorBottomSheetChannel.trySend(true) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        bottomContent()
    }
}

/** Which end of the floating actions capsule a button sits on; that end of the capsule morphs on press. */
enum class CapsuleEdge { None, Start, End }

private class RightCapsulePressState {
    var startPressed by mutableStateOf(false)
    var endPressed by mutableStateOf(false)

    fun setPressed(edge: CapsuleEdge, pressed: Boolean) {
        when (edge) {
            CapsuleEdge.Start -> startPressed = pressed
            CapsuleEdge.End -> endPressed = pressed
            CapsuleEdge.None -> Unit
        }
    }

    fun clear() {
        startPressed = false
        endPressed = false
    }
}

private val LocalRightCapsulePressState = staticCompositionLocalOf<RightCapsulePressState?> { null }

/**
 * Circular 40dp icon button tailored for floating top bar capsules. Reports press/hold state on
 * [edge] so the outer capsule itself morphs its corresponding side from pill to rounded-square.
 */
@Composable
fun ExpressiveCapsuleIconButton(
    @DrawableRes icon: Int,
    @StringRes contentDescription: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    color: Color = LocalContentColor.current,
    edge: CapsuleEdge = CapsuleEdge.None
) {
    val description = stringResource(id = contentDescription)
    val interactionSource = remember { MutableInteractionSource() }
    val pressState = LocalRightCapsulePressState.current

    LaunchedEffect(interactionSource, edge, pressState) {
        if (pressState == null || edge == CapsuleEdge.None) return@LaunchedEffect
        var releaseJob: Job? = null
        var pressStartedAt = 0L
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    releaseJob?.cancel()
                    pressStartedAt = SystemClock.uptimeMillis()
                    pressState.setPressed(edge, true)
                }

                is PressInteraction.Release -> {
                    releaseJob?.cancel()
                    val remaining = (120L - (SystemClock.uptimeMillis() - pressStartedAt))
                        .coerceAtLeast(0L)
                    if (remaining == 0L) {
                        pressState.setPressed(edge, false)
                    } else {
                        releaseJob = launch {
                            delay(remaining)
                            pressState.setPressed(edge, false)
                        }
                    }
                }

                is PressInteraction.Cancel -> {
                    releaseJob?.cancel()
                    pressState.setPressed(edge, false)
                }
            }
        }
    }
    DisposableEffect(edge, pressState) {
        onDispose {
            pressState?.setPressed(edge, false)
        }
    }

    Tooltip(text = description, enabled = enabled) {
        Box(
            modifier = modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                )
                .focusProperties { canFocus = false },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = description,
                modifier = Modifier.size(iconSize),
                tint = if (enabled) color else color.copy(alpha = 0.38f)
            )
        }
    }
}

/** Filter button for floating top bar capsules. Never highlighted, regardless of applied filters. */
@Composable
fun ExpressiveFilterToggleButton(
    @StringRes contentDescription: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    edge: CapsuleEdge = CapsuleEdge.Start
) {
    val haptic = LocalHapticFeedback.current
    ExpressiveCapsuleIconButton(
        icon = R.drawable.ic_filter_list_rounded_24px,
        contentDescription = contentDescription,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        edge = edge,
        modifier = modifier,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
    )
}
