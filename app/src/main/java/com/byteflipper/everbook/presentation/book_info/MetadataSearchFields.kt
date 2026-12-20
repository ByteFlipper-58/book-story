/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.byteflipper.everbook.presentation.book_info

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.StyledText

private enum class ActiveMetadataSearchField {
    TITLE,
    AUTHOR
}

/**
 * Single-row Material 3 Expressive morphing search bar:
 * - Left pill: Author (collapses into a 50dp circular toggle button when Title is active;
 *   shows a subtle accent tint + dot when an author filter is set).
 * - Right pill: Book title / ISBN (collapses into a 50dp circular toggle button when Author is active).
 * Tapping the collapsed circle smoothly spring-morphs widths so the tapped field expands and focuses.
 */
@Composable
internal fun MorphingMetadataSearchRow(
    titleQuery: String,
    authorQuery: String,
    isbnHint: String?,
    enabled: Boolean,
    canSubmit: Boolean,
    onTitleChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onClearAuthor: () -> Unit,
    onSubmit: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var activeField by remember { mutableStateOf(ActiveMetadataSearchField.TITLE) }
    var userSwitchedField by remember { mutableStateOf(false) }

    val titleFocusRequester = remember { FocusRequester() }
    val authorFocusRequester = remember { FocusRequester() }

    val rawAuthorProgress by animateFloatAsState(
        targetValue = if (activeField == ActiveMetadataSearchField.AUTHOR) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = 290f
        ),
        label = "metadata_search_morph_progress"
    )
    val authorProgress = rawAuthorProgress.coerceIn(0f, 1f)
    val titleProgress = 1f - authorProgress
    val authorOvershoot = rawAuthorProgress - authorProgress
    val titleOvershoot = -authorOvershoot

    val pillHeight = 50.dp
    val collapsedWidth = 50.dp
    val spacing = 8.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        val expandedWidth = (maxWidth - collapsedWidth - spacing).coerceAtLeast(collapsedWidth)
        val authorWidth = lerp(collapsedWidth, expandedWidth, authorProgress)
        val titleWidth = lerp(collapsedWidth, expandedWidth, titleProgress)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT PILL: Author search (collapses to circular button when Title is active)
            MorphingFieldPill(
                width = authorWidth,
                height = pillHeight,
                expandProgress = authorProgress,
                springOvershoot = authorOvershoot,
                isExpanded = activeField == ActiveMetadataSearchField.AUTHOR,
                hasValue = authorQuery.isNotBlank(),
                collapsedIcon = R.drawable.ic_person_rounded_24px,
                expandedIcon = R.drawable.ic_person_rounded_24px,
                collapsedContentDescription = stringResource(id = R.string.metadata_author_hint),
                placeholder = stringResource(id = R.string.metadata_author_hint),
                value = authorQuery,
                badgeText = null,
                focusRequester = authorFocusRequester,
                autoFocusWhenExpanded = userSwitchedField && activeField == ActiveMetadataSearchField.AUTHOR,
                onAutoFocusHandled = { userSwitchedField = false },
                capitalization = KeyboardCapitalization.Words,
                enabled = enabled,
                canSubmit = canSubmit,
                onExpandRequest = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    userSwitchedField = true
                    activeField = ActiveMetadataSearchField.AUTHOR
                },
                onValueChange = onAuthorChange,
                clearDescription = stringResource(R.string.metadata_clear_author_content_desc),
                onClear = onClearAuthor,
                onSubmit = onSubmit
            )

            // RIGHT PILL: Book title / ISBN search (collapses to circular button when Author is active)
            MorphingFieldPill(
                width = titleWidth,
                height = pillHeight,
                expandProgress = titleProgress,
                springOvershoot = titleOvershoot,
                isExpanded = activeField == ActiveMetadataSearchField.TITLE,
                hasValue = titleQuery.isNotBlank(),
                collapsedIcon = R.drawable.ic_menu_book_rounded_24px,
                expandedIcon = R.drawable.ic_search_rounded_24px,
                collapsedContentDescription = stringResource(id = R.string.metadata_search_title_hint),
                placeholder = stringResource(id = R.string.metadata_search_title_hint),
                value = titleQuery,
                badgeText = isbnHint?.let { "ISBN" },
                focusRequester = titleFocusRequester,
                autoFocusWhenExpanded = userSwitchedField && activeField == ActiveMetadataSearchField.TITLE,
                onAutoFocusHandled = { userSwitchedField = false },
                capitalization = KeyboardCapitalization.Sentences,
                enabled = enabled,
                canSubmit = canSubmit,
                onExpandRequest = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    userSwitchedField = true
                    activeField = ActiveMetadataSearchField.TITLE
                },
                onValueChange = onTitleChange,
                clearDescription = stringResource(R.string.metadata_clear_query_content_desc),
                onClear = { onTitleChange("") },
                onSubmit = onSubmit
            )
        }
    }
}

@Composable
private fun MorphingFieldPill(
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    expandProgress: Float,
    springOvershoot: Float,
    isExpanded: Boolean,
    hasValue: Boolean,
    collapsedIcon: Int,
    expandedIcon: Int,
    collapsedContentDescription: String,
    placeholder: String,
    value: String,
    badgeText: String?,
    focusRequester: FocusRequester,
    autoFocusWhenExpanded: Boolean,
    onAutoFocusHandled: () -> Unit,
    capitalization: KeyboardCapitalization,
    enabled: Boolean,
    canSubmit: Boolean,
    onExpandRequest: () -> Unit,
    onValueChange: (String) -> Unit,
    clearDescription: String,
    onClear: () -> Unit,
    onSubmit: () -> Unit
) {
    val collapsedInteraction = remember { MutableInteractionSource() }
    val collapsedPressed by collapsedInteraction.collectIsPressedAsState()
    val collapsedPressScale by animateFloatAsState(
        targetValue = if (collapsedPressed && !isExpanded) 0.87f else 1f,
        animationSpec = spring(
            dampingRatio = 0.48f,
            stiffness = 480f
        ),
        label = "morphing_collapsed_press_scale"
    )
    val submitInteraction = remember { MutableInteractionSource() }
    val submitPressed by submitInteraction.collectIsPressedAsState()
    val submitScale by animateFloatAsState(
        targetValue = if (submitPressed) 0.86f else 1f,
        animationSpec = spring(
            dampingRatio = 0.46f,
            stiffness = 500f
        ),
        label = "morphing_submit_press_scale"
    )

    // Convert spring overshoot into organic Material 3 Expressive squash-and-stretch + icon pop.
    val absOvershoot = kotlin.math.abs(springOvershoot).coerceAtMost(0.22f)
    val bounceScaleX = if (isExpanded) 1f + (springOvershoot.coerceIn(-0.08f, 0.14f) * 0.20f) else 1f + absOvershoot * 0.32f
    val bounceScaleY = if (isExpanded) 1f - (springOvershoot.coerceIn(-0.08f, 0.14f) * 0.12f) else 1f + absOvershoot * 0.32f
    val iconWobbleDeg = if (!isExpanded) (springOvershoot.coerceIn(-0.18f, 0.18f) * 42f) else 0f

    val containerColor by animateColorAsState(
        targetValue = when {
            isExpanded -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
            hasValue -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f)
        },
        animationSpec = tween(200),
        label = "morphing_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            hasValue -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
        },
        animationSpec = tween(200),
        label = "morphing_pill_border"
    )
    val collapsedIconTint by animateColorAsState(
        targetValue = if (hasValue) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "morphing_pill_icon_tint"
    )

    val expandedContentAlpha = ((expandProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
    val collapsedContentAlpha = ((0.45f - expandProgress) / 0.45f).coerceIn(0f, 1f)

    Surface(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                scaleX = bounceScaleX * collapsedPressScale
                scaleY = bounceScaleY * collapsedPressScale
            },
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 4.dp,
        border = BorderStroke(width = 1.dp, color = borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(
                    interactionSource = collapsedInteraction,
                    indication = LocalIndication.current,
                    enabled = enabled && !isExpanded,
                    role = Role.Button,
                    onClick = onExpandRequest
                ),
            contentAlignment = Alignment.Center
        ) {
            // Collapsed circular button state
            if (collapsedContentAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(collapsedContentAlpha),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(collapsedIcon),
                        contentDescription = collapsedContentDescription,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                rotationZ = iconWobbleDeg
                            },
                        tint = collapsedIconTint
                    )
                    // Active filter dot so user sees at a glance that collapsed field has text
                    if (hasValue) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }

            // Expanded pill text field state
            if (expandedContentAlpha > 0.01f) {
                LaunchedEffect(autoFocusWhenExpanded) {
                    if (autoFocusWhenExpanded) {
                        runCatching { focusRequester.requestFocus() }
                        onAutoFocusHandled()
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(expandedContentAlpha)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled && isExpanded,
                            onClick = { runCatching { focusRequester.requestFocus() } }
                        )
                        .padding(start = 15.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(expandedIcon),
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled && isExpanded,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = capitalization,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = { if (canSubmit) onSubmit() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .padding(vertical = 10.dp),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (value.isEmpty()) {
                                    StyledText(
                                        text = placeholder,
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
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = value.isNotEmpty(),
                        enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.82f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.82f)
                    ) {
                        IconButton(
                            enabled = enabled && isExpanded,
                            onClick = onClear,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close_rounded_24px),
                                contentDescription = clearDescription,
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (enabled && canSubmit) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = submitScale
                                scaleY = submitScale
                            }
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = submitInteraction,
                                indication = LocalIndication.current,
                                enabled = enabled && isExpanded && canSubmit,
                                onClick = onSubmit
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_forward_rounded_24px),
                                contentDescription = stringResource(id = R.string.metadata_search_action),
                                modifier = Modifier.size(19.dp),
                                tint = if (enabled && canSubmit) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
