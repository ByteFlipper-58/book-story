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

package com.byteflipper.everbook.presentation.settings.tts.voice_selection

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.translation.provideLanguages
import com.byteflipper.everbook.domain.tts.TtsVoiceFilters
import com.byteflipper.everbook.domain.tts.TtsVoiceSort
import com.byteflipper.everbook.domain.tts.TtsVoiceVisibility
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun TtsVoiceFiltersBottomSheet(
    appLanguageCode: String,
    isSystemProvider: Boolean = false,
    draft: TtsVoiceFilters,
    onDraftChange: (TtsVoiceFilters) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val languageOptions = remember(appLanguageCode) {
        buildLanguageOptions(appLanguageCode)
    }
    val commonTags = remember {
        listOf(
            "male", "female", "narration", "storytelling", "character-voice",
            "energetic", "calm", "deep", "young", "old", "anime", "entertainment"
        )
    }

    val visibleActiveCount = remember(draft, isSystemProvider) {
        if (isSystemProvider) {
            var count = 0
            if (!draft.language.isNullOrBlank()) count++
            if (draft.sort != TtsVoiceSort.POPULAR) count++
            count
        } else {
            draft.activeCount()
        }
    }

    val dismissAnimated: () -> Unit = {
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                onDismiss()
            }
        }
    }

    val applyAnimated: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            onApply()
        }
    }

    val selectedLanguageLabel = remember(draft.language, languageOptions) {
        draft.language?.let { code ->
            languageOptions.firstOrNull { it.code == code }?.label ?: code.uppercase(Locale.ROOT)
        }
    }
    val selectedTitleLanguageLabel = remember(draft.titleLanguage, languageOptions) {
        draft.titleLanguage?.let { code ->
            languageOptions.firstOrNull { it.code == code }?.label ?: code.uppercase(Locale.ROOT)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = {
            BottomSheetDefaults.modalWindowInsets.union(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
            )
        },
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            ExpressiveFiltersHeader(
                isSystemProvider = isSystemProvider,
                activeCount = visibleActiveCount,
                onDismiss = dismissAnimated
            )

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isSystemProvider) {
                    ExpressiveSwitchCard(
                        icon = R.drawable.ic_person_rounded_24px,
                        title = stringResource(id = R.string.tts_voice_filter_self_only),
                        description = stringResource(id = R.string.tts_voice_filter_self_only_desc),
                        checked = draft.selfOnly,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDraftChange(draft.copy(selfOnly = checked))
                        }
                    )
                }

                ExpressiveFilterSectionCard(
                    icon = R.drawable.ic_trending_up_rounded_24px,
                    title = stringResource(id = R.string.tts_voice_filter_sort)
                ) {
                    val sortItems = listOf(
                        TtsVoiceSort.SCORE to stringResource(id = R.string.tts_voice_sort_score),
                        TtsVoiceSort.POPULAR to stringResource(id = R.string.tts_voice_sort_popular),
                        TtsVoiceSort.NEWEST to stringResource(id = R.string.tts_voice_sort_newest)
                    )
                    ExpressiveConnectedToggleRow(
                        items = sortItems,
                        selectedItem = draft.sort,
                        onSelect = { sort ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDraftChange(draft.copy(sort = sort))
                        }
                    )
                }

                ExpressiveFilterSectionCard(
                    icon = R.drawable.ic_language_rounded_24px,
                    title = stringResource(id = R.string.tts_voice_filter_language),
                    selectedBadge = selectedLanguageLabel
                        ?: stringResource(id = R.string.tts_voice_filter_all_languages)
                ) {
                    ExpressiveOptionStrip {
                        ExpressiveOptionPill(
                            checked = draft.language == null,
                            label = stringResource(id = R.string.tts_voice_filter_all_languages),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDraftChange(draft.copy(language = null))
                            }
                        )
                        languageOptions.forEach { option ->
                            val label = if (option.isAppLanguage) {
                                stringResource(
                                    id = R.string.tts_voice_filter_app_language,
                                    option.label
                                )
                            } else {
                                option.label
                            }
                            ExpressiveOptionPill(
                                checked = draft.language == option.code,
                                label = label,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDraftChange(draft.copy(language = option.code))
                                }
                            )
                        }
                    }
                }

                if (!isSystemProvider) {
                    ExpressiveFilterSectionCard(
                        icon = R.drawable.ic_translate_rounded_24px,
                        title = stringResource(id = R.string.tts_voice_filter_title_language),
                        selectedBadge = selectedTitleLanguageLabel
                            ?: stringResource(id = R.string.tts_voice_filter_any)
                    ) {
                        ExpressiveOptionStrip {
                            ExpressiveOptionPill(
                                checked = draft.titleLanguage == null,
                                label = stringResource(id = R.string.tts_voice_filter_any),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDraftChange(draft.copy(titleLanguage = null))
                                }
                            )
                            languageOptions.forEach { option ->
                                ExpressiveOptionPill(
                                    checked = draft.titleLanguage == option.code,
                                    label = option.label,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDraftChange(draft.copy(titleLanguage = option.code))
                                    }
                                )
                            }
                        }
                    }

                    ExpressiveFilterSectionCard(
                        icon = R.drawable.ic_category_rounded_24px,
                        title = stringResource(id = R.string.tts_voice_filter_tag),
                        selectedBadge = draft.tag.takeIf { it.isNotBlank() }
                    ) {
                        ExpressiveOptionStrip {
                            ExpressiveOptionPill(
                                checked = draft.tag.isBlank(),
                                label = stringResource(id = R.string.tts_voice_filter_any),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDraftChange(draft.copy(tag = ""))
                                }
                            )
                            commonTags.forEach { tag ->
                                ExpressiveOptionPill(
                                    checked = draft.tag.equals(tag, ignoreCase = true),
                                    label = tag,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDraftChange(draft.copy(tag = tag))
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        ExpressivePillInputField(
                            value = draft.tag,
                            onValueChange = { onDraftChange(draft.copy(tag = it.trim())) },
                            placeholder = stringResource(id = R.string.tts_voice_filter_tag_custom),
                            leadingIcon = R.drawable.ic_bookmark_rounded_24px,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    AnimatedContent(
                        targetState = draft.selfOnly,
                        transitionSpec = {
                            (fadeIn(tween(200)) togetherWith fadeOut(tween(150)))
                                .using(SizeTransform(clip = false))
                        },
                        label = "voice_filters_self_only_section"
                    ) { selfOnly ->
                        if (!selfOnly) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ExpressiveFilterSectionCard(
                                    icon = R.drawable.ic_person_rounded_24px,
                                    title = stringResource(id = R.string.tts_voice_filter_author_id)
                                ) {
                                    ExpressivePillInputField(
                                        value = draft.authorId,
                                        onValueChange = {
                                            onDraftChange(draft.copy(authorId = it.trim()))
                                        },
                                        placeholder = stringResource(
                                            id = R.string.tts_voice_filter_author_id_hint
                                        ),
                                        leadingIcon = R.drawable.ic_search_rounded_24px,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }

                                ExpressiveSwitchCard(
                                    icon = R.drawable.ic_check_circle_rounded_24px,
                                    title = stringResource(id = R.string.tts_voice_filter_licensed),
                                    description = stringResource(
                                        id = R.string.tts_voice_filter_licensed_desc
                                    ),
                                    checked = draft.licensedOnly,
                                    onCheckedChange = { checked ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDraftChange(draft.copy(licensedOnly = checked))
                                    }
                                )
                            }
                        } else {
                            ExpressiveFilterSectionCard(
                                icon = R.drawable.ic_visibility_rounded_24px,
                                title = stringResource(id = R.string.tts_voice_filter_visibility)
                            ) {
                                val visibilityItems = listOf(
                                    TtsVoiceVisibility.ANY to stringResource(id = R.string.tts_voice_filter_any),
                                    TtsVoiceVisibility.PUBLIC to stringResource(id = R.string.tts_voice_visibility_public),
                                    TtsVoiceVisibility.UNLIST to stringResource(id = R.string.tts_voice_visibility_unlist),
                                    TtsVoiceVisibility.PRIVATE to stringResource(id = R.string.tts_voice_visibility_private)
                                )
                                ExpressiveConnectedToggleRow(
                                    items = visibilityItems,
                                    selectedItem = draft.visibility,
                                    onSelect = { visibility ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDraftChange(draft.copy(visibility = visibility))
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            )

            ExpressiveFiltersActionBar(
                onReset = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReset()
                },
                onApply = applyAnimated
            )
        }
    }
}

@Composable
private fun ExpressiveFiltersHeader(
    isSystemProvider: Boolean,
    activeCount: Int,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_tune_rounded_24px),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(21.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StyledText(
                    text = stringResource(id = R.string.tts_voice_filters_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                AnimatedVisibility(
                    visible = activeCount > 0,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        StyledText(
                            text = activeCount.toString(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            StyledText(
                text = if (isSystemProvider) {
                    stringResource(id = R.string.tts_provider_system)
                } else {
                    stringResource(id = R.string.tts_voice_filters_subtitle)
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            onClick = onDismiss,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_close_rounded_24px),
                    contentDescription = stringResource(id = R.string.cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpressiveFilterSectionCard(
    @DrawableRes icon: Int,
    title: String,
    selectedBadge: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                StyledText(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!selectedBadge.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    ) {
                        StyledText(
                            text = selectedBadge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun ExpressiveSwitchCard(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = tween(200),
        label = "filter_switch_card_bg"
    )
    val badgeColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(200),
        label = "filter_switch_badge_bg"
    )
    val badgeIconTint by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "filter_switch_badge_fg"
    )

    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialShapes.Clover4Leaf.toShape())
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = badgeIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StyledText(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                StyledText(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = if (checked) {
                    {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun <T> ExpressiveConnectedToggleRow(
    items: List<Pair<T, String>>,
    selectedItem: T,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, (item, label) ->
            val checked = selectedItem == item
            val shapes: ToggleButtonShapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            FilledTonalToggleButton(
                checked = checked,
                onCheckedChange = { onSelect(item) },
                shapes = shapes,
                colors = FilledTonalToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                AnimatedVisibility(
                    visible = checked,
                    enter = fadeIn(tween(140)) + expandHorizontally(),
                    exit = fadeOut(tween(100)) + shrinkHorizontally()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                }
                StyledText(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ExpressiveOptionStrip(
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun ExpressiveOptionPill(
    checked: Boolean,
    label: String,
    onClick: () -> Unit
) {
    FilledTonalToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = ToggleButtonShapes(
            shape = RoundedCornerShape(14.dp),
            pressedShape = RoundedCornerShape(10.dp),
            checkedShape = CircleShape
        ),
        colors = FilledTonalToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = fadeIn(tween(140)) + expandHorizontally(),
            exit = fadeOut(tween(100)) + shrinkHorizontally()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_check_rounded_24px),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
        StyledText(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ExpressivePillInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    @DrawableRes leadingIcon: Int,
    modifier: Modifier = Modifier
) {
    val keyboardManager = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val tapInteraction = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = tween(180),
        label = "filter_input_border"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = tapInteraction,
                    indication = null,
                    onClick = { focusRequester.requestFocus() }
                )
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = leadingIcon),
                contentDescription = null,
                tint = if (isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = { keyboardManager?.hide() }
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused }
                    .padding(vertical = 8.dp),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            StyledText(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium.copy(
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
                visible = value.isNotEmpty(),
                enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.8f),
                exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.8f)
            ) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close_rounded_24px),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (value.isEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}

@Composable
private fun ExpressiveFiltersActionBar(
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            onClick = onReset,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.height(50.dp),
            contentPadding = PaddingValues(horizontal = 18.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_restart_alt_rounded_24px),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StyledText(
                text = stringResource(id = R.string.tts_voice_filters_reset),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }

        Button(
            onClick = onApply,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            contentPadding = PaddingValues(horizontal = 20.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_check_rounded_24px),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StyledText(
                text = stringResource(id = R.string.tts_voice_filters_apply),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }
    }
}

private data class LanguageOption(
    val code: String,
    val label: String,
    val isAppLanguage: Boolean
)

private fun buildLanguageOptions(appLanguageCode: String): List<LanguageOption> {
    val appCode = appLanguageCode.lowercase(Locale.ROOT).take(2)
    val names = LinkedHashMap<String, String>()
    provideLanguages().forEach { (code, name) -> names[code] = name }
    listOf("ja", "ko", "zh", "en", "ru", "es", "fr", "de", "pt", "it", "pl", "uk", "tr", "ar", "hi")
        .forEach { code ->
            if (!names.containsKey(code)) {
                names[code] = Locale.forLanguageTag(code)
                    .getDisplayLanguage(Locale.getDefault())
                    .replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                    }
                    .ifBlank { code.uppercase(Locale.ROOT) }
            }
        }
    val ordered = LinkedHashSet<String>()
    if (appCode.isNotBlank()) ordered.add(appCode)
    ordered.addAll(names.keys)
    return ordered.mapNotNull { code ->
        LanguageOption(
            code = code,
            label = names[code] ?: return@mapNotNull null,
            isAppLanguage = code == appCode
        )
    }
}
