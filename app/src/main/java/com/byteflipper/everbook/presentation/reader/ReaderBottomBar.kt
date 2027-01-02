/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.Checkpoint
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.domain.translation.TranslationProviderMode
import com.byteflipper.everbook.domain.util.Direction
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.util.LocalActivity
import com.byteflipper.everbook.ui.reader.ReaderBookTranslationState
import com.byteflipper.everbook.ui.reader.ReaderEvent
import com.byteflipper.everbook.ui.theme.HorizontalExpandingTransition

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReaderBottomBar(
    menuVisibility: (ReaderEvent.OnMenuVisibility) -> Unit,
    fullscreenMode: Boolean,
    book: Book,
    hasChapters: Boolean,
    progress: String,
    text: List<ReaderText>,
    listState: LazyListState,
    displayContent: ReaderDisplayContent,
    lockMenu: Boolean,
    isParsing: Boolean,
    bookTranslation: ReaderBookTranslationState,
    checkpoint: Checkpoint,
    bottomBarPadding: Dp,
    restoreCheckpoint: (ReaderEvent.OnRestoreCheckpoint) -> Unit,
    scroll: (ReaderEvent.OnScroll) -> Unit,
    changeProgress: (ReaderEvent.OnChangeProgress) -> Unit,
    showChaptersDrawer: (ReaderEvent.OnShowChaptersDrawer) -> Unit,
    onSetAutoScrolling: (ReaderEvent.OnSetAutoScrolling) -> Unit,
    showBookTranslationBottomSheet: (ReaderEvent.OnShowBookTranslationBottomSheet) -> Unit,
    showOriginalBook: (ReaderEvent.OnShowOriginalBook) -> Unit,
    showTranslatedBook: (ReaderEvent.OnShowTranslatedBook) -> Unit,
    showSettingsBottomSheet: (ReaderEvent.OnShowSettingsBottomSheet) -> Unit,
    ttsEnabled: Boolean = true,
    ttsPlaying: Boolean = false,
    ttsLoading: Boolean = false,
    ttsSessionActive: Boolean = false,
    onTtsPlay: () -> Unit = {},
    onTtsStop: () -> Unit = {}
) {
    val activity = LocalActivity.current
    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val actionButtonSize = if (compactHeight) 40.dp else 44.dp
    val isTranslationActive = bookTranslation.isTranslatedBookVisible ||
        bookTranslation.runningTranslation != null ||
        bookTranslation.isStarting ||
        bookTranslation.isApplyingTranslation

    val firstVisibleItemIndex = remember(displayContent) {
        derivedStateOf {
            displayContent.displayIndexToTextIndex(listState.firstVisibleItemIndex)
        }
    }
    val arrowDirection = remember(checkpoint.index, firstVisibleItemIndex.value) {
        derivedStateOf {
            val checkpointIndex = checkpoint.index
            val index = firstVisibleItemIndex.value

            when {
                checkpointIndex > index -> Direction.END
                checkpointIndex < index -> Direction.START
                else -> Direction.NEUTRAL
            }
        }
    }
    val checkpointProgress = remember(checkpoint.index, text.lastIndex) {
        derivedStateOf {
            val lastIndex = text.lastIndex.takeIf { it > 0 } ?: return@derivedStateOf 0f
            ((checkpoint.index / lastIndex.toFloat()) * 0.987f).coerceIn(0f, 0.987f)
        }
    }

    ReaderDockSurface(bottomBarPadding = bottomBarPadding) {
        val expandSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
        AnimatedVisibility(
            visible = bookTranslation.shouldShowReaderBookTranslationStatus,
            enter = expandVertically(animationSpec = expandSpec, expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(animationSpec = expandSpec, shrinkTowards = Alignment.Top) + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ReaderDockTranslationRow(
                    state = bookTranslation,
                    enabled = !lockMenu,
                    compactHeight = compactHeight,
                    onShowOriginal = { showOriginalBook(ReaderEvent.OnShowOriginalBook) },
                    onShowTranslated = { showTranslatedBook(ReaderEvent.OnShowTranslatedBook) },
                    onOpenPanel = {
                        showBookTranslationBottomSheet(ReaderEvent.OnShowBookTranslationBottomSheet)
                    }
                )
                Spacer(Modifier.height(if (compactHeight) 8.dp else 10.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compactHeight) 34.dp else 38.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalExpandingTransition(
                visible = arrowDirection.value == Direction.START,
                startDirection = true
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ReaderDockActionButton(
                        contentDescription = stringResource(id = R.string.checkpoint_back_content_desc),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        size = 34.dp,
                        onClick = { restoreCheckpoint(ReaderEvent.OnRestoreCheckpoint) }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                ReaderProgressIndicator(
                    book = book,
                    lockMenu = lockMenu,
                    isParsing = isParsing,
                    listState = listState,
                    displayContent = displayContent,
                    scroll = scroll,
                    changeProgress = changeProgress,
                    height = if (compactHeight) 30.dp else 32.dp
                )

                if (arrowDirection.value != Direction.NEUTRAL) {
                    Box(
                        modifier = Modifier.matchParentSize(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        ReaderBottomBarSliderIndicator(
                            progress = checkpointProgress.value,
                            bookProgress = book.progress,
                            height = if (compactHeight) 30.dp else 32.dp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                            shape = CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = progress,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1
                    )
                }
            }

            HorizontalExpandingTransition(
                visible = arrowDirection.value == Direction.END,
                startDirection = false
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(8.dp))
                    ReaderDockActionButton(
                        contentDescription = stringResource(id = R.string.checkpoint_forward_content_desc),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        size = 34.dp,
                        onClick = { restoreCheckpoint(ReaderEvent.OnRestoreCheckpoint) }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_forward_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(if (compactHeight) 8.dp else 10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasChapters) {
                ReaderDockActionButton(
                    contentDescription = stringResource(id = R.string.chapters_content_desc),
                    enabled = !lockMenu,
                    size = actionButtonSize,
                    onClick = { showChaptersDrawer(ReaderEvent.OnShowChaptersDrawer) }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_menu_rounded_24px),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            ReaderDockActionButton(
                contentDescription = stringResource(id = R.string.auto_scroll_button),
                enabled = !lockMenu,
                size = actionButtonSize,
                onClick = {
                    onSetAutoScrolling(ReaderEvent.OnSetAutoScrolling(true))
                    menuVisibility(
                        ReaderEvent.OnMenuVisibility(
                            show = false,
                            fullscreenMode = fullscreenMode,
                            saveCheckpoint = false,
                            activity = activity
                        )
                    )
                }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_speed),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (ttsEnabled || ttsSessionActive) {
                val ttsActive = ttsSessionActive || ttsPlaying || ttsLoading
                ReaderDockActionButton(
                    contentDescription = stringResource(
                        id = if (ttsSessionActive) R.string.tts_stop_content_desc
                        else R.string.tts_play_content_desc
                    ),
                    enabled = !lockMenu,
                    size = actionButtonSize,
                    containerColor = if (ttsActive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (ttsActive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    onClick = {
                        if (ttsSessionActive) {
                            onTtsStop()
                        } else {
                            onTtsPlay()
                            menuVisibility(
                                ReaderEvent.OnMenuVisibility(
                                    show = false,
                                    fullscreenMode = fullscreenMode,
                                    saveCheckpoint = false,
                                    activity = activity
                                )
                            )
                        }
                    }
                ) {
                    if (ttsLoading && !ttsSessionActive) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                id = if (ttsSessionActive) R.drawable.ic_stop_rounded_24px
                                else R.drawable.ic_record_voice_over_rounded_24px
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            ReaderDockActionButton(
                contentDescription = stringResource(id = R.string.book_translation_content_desc),
                enabled = !lockMenu,
                size = actionButtonSize,
                containerColor = if (isTranslationActive) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    Color.Transparent
                },
                contentColor = if (isTranslationActive) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                onClick = {
                    showBookTranslationBottomSheet(ReaderEvent.OnShowBookTranslationBottomSheet)
                }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_translate_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }

            ReaderDockActionButton(
                contentDescription = stringResource(id = R.string.open_reader_settings_content_desc),
                enabled = !lockMenu,
                size = actionButtonSize,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { showSettingsBottomSheet(ReaderEvent.OnShowSettingsBottomSheet) }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_settings_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReaderDockTranslationRow(
    state: ReaderBookTranslationState,
    enabled: Boolean,
    compactHeight: Boolean,
    onShowOriginal: () -> Unit,
    onShowTranslated: () -> Unit,
    onOpenPanel: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rowHeight = if (compactHeight) 34.dp else 38.dp
    val showModeSwitcher = state.canShowTranslationModeSwitcher
    val modeEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val modeSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    AnimatedContent(
        targetState = showModeSwitcher,
        transitionSpec = {
            (fadeIn(modeEffectsSpec) +
                scaleIn(
                    initialScale = 0.96f,
                    animationSpec = modeSpatialSpec
                )) togetherWith
                (fadeOut(modeEffectsSpec) +
                    scaleOut(
                        targetScale = 0.96f,
                        animationSpec = modeSpatialSpec
                    ))
        },
        label = "DockTranslationModeTransition"
    ) { isSwitcher ->
        if (isSwitcher) {
            val isTranslated = state.isTranslatedBookVisible
            val toggleColors = FilledTonalToggleButtonDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalToggleButton(
                    checked = !isTranslated,
                    enabled = enabled,
                    onCheckedChange = {
                        if (isTranslated && !state.isApplyingTranslation) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShowOriginal()
                        }
                    },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    colors = toggleColors,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(rowHeight)
                ) {
                    TranslationSegmentLabel(
                        title = stringResource(id = R.string.book_translation_mode_original),
                        icon = R.drawable.ic_menu_book_rounded_24px,
                        selected = !isTranslated
                    )
                }

                FilledTonalToggleButton(
                    checked = isTranslated,
                    enabled = enabled,
                    onCheckedChange = {
                        if (!isTranslated && !state.isApplyingTranslation) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShowTranslated()
                        }
                    },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors = toggleColors,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(rowHeight)
                ) {
                    TranslationSegmentLabel(
                        title = stringResource(id = R.string.book_translation_mode_translated),
                        icon = R.drawable.ic_translate_rounded_24px,
                        selected = isTranslated,
                        loading = isTranslated && state.isApplyingTranslation
                    )
                }
            }
        } else {
            ReaderDockTranslationProgressPill(
                state = state,
                enabled = enabled,
                height = rowHeight,
                onClick = onOpenPanel
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TranslationSegmentLabel(
    title: String,
    @DrawableRes icon: Int,
    selected: Boolean,
    loading: Boolean = false
) {
    val iconEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val iconSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val iconSpatialSize = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(iconEffectsSpec) +
                scaleIn(
                    initialScale = 0.72f,
                    animationSpec = iconSpatialFloat
                ) +
                expandHorizontally(
                    animationSpec = iconSpatialSize,
                    expandFrom = Alignment.Start
                ),
            exit = fadeOut(iconEffectsSpec) +
                scaleOut(
                    targetScale = 0.72f,
                    animationSpec = iconSpatialFloat
                ) +
                shrinkHorizontally(
                    animationSpec = iconSpatialSize,
                    shrinkTowards = Alignment.Start
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = loading,
                    transitionSpec = {
                        fadeIn(iconEffectsSpec) togetherWith fadeOut(iconEffectsSpec)
                    },
                    label = "TranslationSegmentIcon"
                ) { isLoading ->
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = icon),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
        }

        StyledText(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReaderDockTranslationProgressPill(
    state: ReaderBookTranslationState,
    enabled: Boolean,
    height: Dp,
    onClick: () -> Unit
) {
    val statusText = state.resolveTranslationStatusText()
    val showSpinner = state.isStarting || state.isApplyingTranslation || state.runningTranslation != null
    val progress = state.resolveTranslationProgress()
    val pillEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val animatedProgress by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = pillEffectsSpec,
        label = "DockTranslationProgress"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "DockTranslationPillScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (progress != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (showSpinner) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    painter = if (state.rateLimitedTranslation != null) {
                        painterResource(R.drawable.ic_warning_rounded_24px)
                    } else {
                        painterResource(R.drawable.ic_translate_rounded_24px)
                    },
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AnimatedContent(
                targetState = statusText,
                transitionSpec = {
                    fadeIn(pillEffectsSpec) togetherWith fadeOut(pillEffectsSpec)
                },
                label = "DockTranslationStatusText"
            ) { text ->
                StyledText(
                    text = text,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

internal val ReaderBookTranslationState.shouldShowReaderBookTranslationStatus: Boolean
    get() = isTranslatedBookVisible ||
        completedTranslation != null ||
        rateLimitedTranslation != null ||
        isStarting ||
        isApplyingTranslation ||
        runningTranslation != null ||
        pausedTranslation != null

internal val ReaderBookTranslationState.canShowTranslationModeSwitcher: Boolean
    get() = !isStarting &&
        runningTranslation == null &&
        pausedTranslation == null &&
        (isTranslatedBookVisible || completedTranslation != null)

internal val ReaderBookTranslationState.shouldShowDetachedTranslationProgress: Boolean
    get() = isStarting ||
        isApplyingTranslation ||
        runningTranslation != null ||
        pausedTranslation != null ||
        (rateLimitedTranslation != null && !isTranslatedBookVisible)

internal fun ReaderBookTranslationState.resolveTranslationProgress(): Float? {
    val progressTranslation = runningTranslation ?: currentTranslation?.takeIf {
        isApplyingTranslation || it.canResume || it.canRead || it.isRateLimited
    }
    val showProgress = runningTranslation != null ||
        pausedTranslation != null ||
        (rateLimitedTranslation != null && !isTranslatedBookVisible) ||
        isApplyingTranslation
    return progressTranslation?.takeIf { showProgress }?.progress?.coerceIn(0f, 1f)
}

@Composable
internal fun ReaderBookTranslationState.resolveTranslationStatusText(): String {
    val running = runningTranslation
    val paused = pausedTranslation
    val rateLimited = rateLimitedTranslation
    return when {
        isApplyingTranslation -> stringResource(id = R.string.book_translation_applying)
        isDownloadingModel && currentTranslation?.providerMode == TranslationProviderMode.IN_APP ->
            stringResource(id = R.string.translation_downloading_model)
        running != null -> stringResource(
            id = R.string.book_translation_progress,
            running.completedUnits,
            running.totalUnits
        )
        paused != null -> stringResource(
            id = R.string.book_translation_paused_progress,
            paused.completedUnits,
            paused.totalUnits
        )
        isTranslatedBookVisible -> stringResource(id = R.string.book_translation_show_original)
        rateLimited != null && rateLimited.completedUnits > 0 -> stringResource(
            id = R.string.book_translation_google_rate_limited_progress,
            rateLimited.completedUnits,
            rateLimited.totalUnits
        )
        rateLimited != null -> stringResource(id = R.string.book_translation_google_rate_limited)
        completedTranslation != null -> stringResource(id = R.string.book_translation_show_translation)
        isStarting -> stringResource(id = R.string.book_translation_notification_title)
        else -> stringResource(id = R.string.book_translation_indicator)
    }
}
