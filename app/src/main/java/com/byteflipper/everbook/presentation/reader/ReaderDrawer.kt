/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.reader.Bookmark as BookStoryBookmark
import com.byteflipper.everbook.domain.reader.ExpandableChapter
import com.byteflipper.everbook.domain.reader.ReaderText.Chapter
import com.byteflipper.everbook.domain.util.Drawer
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.modal_drawer.ModalDrawer
import com.byteflipper.everbook.presentation.core.components.modal_drawer.ModalDrawerSelectableItem
import com.byteflipper.everbook.presentation.core.util.calculateProgress
import com.byteflipper.everbook.ui.reader.ReaderEvent
import com.byteflipper.everbook.ui.reader.ReaderScreen
import java.util.UUID

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReaderDrawer(
    drawer: Drawer?,
    chapters: List<Chapter>,
    currentChapter: Chapter?,
    currentChapterProgress: Float,
    bookmarks: List<BookStoryBookmark>,
    highlightColors: List<Int>,
    scrollToChapter: (ReaderEvent.OnScrollToChapter) -> Unit,
    scrollToBookmark: (ReaderEvent.OnScrollToBookmark) -> Unit,
    deleteBookmark: (ReaderEvent.OnDeleteBookmark) -> Unit,
    changeHighlightColor: (ReaderEvent.OnChangeHighlightColor) -> Unit,
    editAnnotation: (ReaderEvent.OnEditAnnotation) -> Unit,
    dismissDrawer: (ReaderEvent.OnDismissDrawer) -> Unit
) {
    val show = drawer != null
    val haptic = LocalHapticFeedback.current
    var activeTab by remember { mutableIntStateOf(0) }

    // Both entry points share one drawer instance; only its initial tab changes.
    LaunchedEffect(drawer) {
        if (drawer != null) {
            activeTab = if (drawer == ReaderScreen.BOOKMARKS_DRAWER) 1 else 0
        }
    }

    val groupedChapters = remember(chapters) {
        buildList {
            var index = 0
            while (index < chapters.size) {
                val chapter = chapters[index]
                if (!chapter.nested) {
                    var childEnd = index + 1
                    while (childEnd < chapters.size && chapters[childEnd].nested) {
                        childEnd++
                    }
                    val children = if (childEnd > index + 1) {
                        chapters.subList(index + 1, childEnd).toList()
                    } else {
                        null
                    }
                    add(
                        ExpandableChapter(
                            parent = chapter,
                            expanded = false,
                            chapters = children
                        )
                    )
                    index = childEnd
                } else {
                    add(
                        ExpandableChapter(
                            parent = chapter.copy(nested = false),
                            expanded = false,
                            chapters = null
                        )
                    )
                    index++
                }
            }
        }
    }
    val expandedParentIds = remember(chapters) { mutableStateMapOf<UUID, Boolean>() }

    LaunchedEffect(show, currentChapter?.id) {
        if (!show) return@LaunchedEffect
        val currentId = currentChapter?.id ?: return@LaunchedEffect
        val parentGroup = groupedChapters.firstOrNull { group ->
            group.parent.id == currentId || group.chapters?.any { it.id == currentId } == true
        }
        if (parentGroup != null && !parentGroup.chapters.isNullOrEmpty()) {
            expandedParentIds[parentGroup.parent.id] = true
        }
    }

    val startIndex = remember(show, activeTab, groupedChapters, currentChapter?.id) {
        if (!show || activeTab != 0) return@remember 0
        val currentId = currentChapter?.id ?: return@remember 0
        var visibleIndex = 0
        for (group in groupedChapters) {
            if (group.parent.id == currentId) {
                return@remember visibleIndex
            }
            visibleIndex++
            val children = group.chapters
            if (!children.isNullOrEmpty()) {
                val childOffset = children.indexOfFirst { it.id == currentId }
                if (childOffset != -1) {
                    return@remember if (expandedParentIds[group.parent.id] == true) {
                        visibleIndex + childOffset
                    } else {
                        (visibleIndex - 1).coerceAtLeast(0)
                    }
                }
                if (expandedParentIds[group.parent.id] == true) {
                    visibleIndex += children.size
                }
            }
        }
        0
    }

    ModalDrawer(
        show = show,
        startIndex = startIndex,
        scrollResetKey = activeTab,
        onDismissRequest = { dismissDrawer(ReaderEvent.OnDismissDrawer) },
        header = {
            ReaderDrawerSegmentedTabs(
                activeTab = activeTab,
                chaptersCount = chapters.size,
                bookmarksCount = bookmarks.size,
                onSelectTab = { index ->
                    if (activeTab != index) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeTab = index
                    }
                }
            )
        }
    ) {
        if (activeTab == 0) {
            if (groupedChapters.isEmpty()) {
                item(key = "chapters_empty") {
                    ReaderDrawerEmptyState(
                        icon = R.drawable.ic_menu_rounded_24px,
                        message = stringResource(id = R.string.no_chapters)
                    )
                }
            } else {
                groupedChapters.forEach { expandableChapter ->
                    val children = expandableChapter.chapters
                    val isExpanded = expandedParentIds[expandableChapter.parent.id] == true
                    val isSelected = expandableChapter.parent.id == currentChapter?.id
                    item(key = expandableChapter.parent.id) {
                        val arrowRotation by animateFloatAsState(
                            targetValue = if (isExpanded) 0f else -180f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "chapterExpandArrow"
                        )
                        ModalDrawerSelectableItem(
                            selected = isSelected,
                            onClick = {
                                scrollToChapter(
                                    ReaderEvent.OnScrollToChapter(
                                        chapter = expandableChapter.parent
                                    )
                                )
                                dismissDrawer(ReaderEvent.OnDismissDrawer)
                            }
                        ) {
                            StyledText(
                                text = expandableChapter.parent.title,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (isSelected) {
                                Spacer(modifier = Modifier.width(10.dp))
                                ChapterProgressBadge(
                                    progressText = "${currentChapterProgress.calculateProgress(0)}%"
                                )
                            }

                            if (!children.isNullOrEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        expandedParentIds[expandableChapter.parent.id] = !isExpanded
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_drop_up_rounded_24px),
                                        modifier = Modifier
                                            .size(22.dp)
                                            .rotate(arrowRotation),
                                        contentDescription = stringResource(
                                            id = if (isExpanded) R.string.collapse_content_desc
                                            else R.string.expand_content_desc
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (!children.isNullOrEmpty() && isExpanded) {
                        items(
                            items = children,
                            key = { it.id }
                        ) { chapter ->
                            val isChildSelected = chapter.id == currentChapter?.id
                            ModalDrawerSelectableItem(
                                selected = isChildSelected,
                                onClick = {
                                    scrollToChapter(
                                        ReaderEvent.OnScrollToChapter(
                                            chapter = chapter
                                        )
                                    )
                                    dismissDrawer(ReaderEvent.OnDismissDrawer)
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 6.dp, end = 12.dp)
                                        .width(2.dp)
                                        .height(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isChildSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                            }
                                        )
                                )

                                StyledText(
                                    text = chapter.title,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (isChildSelected) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    ChapterProgressBadge(
                                        progressText = "${currentChapterProgress.calculateProgress(0)}%"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (bookmarks.isEmpty()) {
                item(key = "annotations_empty") {
                    ReaderDrawerEmptyState(
                        icon = R.drawable.ic_bookmark_rounded_24px,
                        message = stringResource(id = R.string.annotations_empty)
                    )
                }
            } else {
                items(bookmarks, key = { it.id }) { bookmark ->
                    AnnotationDrawerCard(
                        bookmark = bookmark,
                        highlightColors = highlightColors,
                        onClick = {
                            dismissDrawer(ReaderEvent.OnDismissDrawer)
                            scrollToBookmark(ReaderEvent.OnScrollToBookmark(bookmark))
                        },
                        changeHighlightColor = changeHighlightColor,
                        editAnnotation = editAnnotation,
                        deleteBookmark = deleteBookmark
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReaderDrawerSegmentedTabs(
    activeTab: Int,
    chaptersCount: Int,
    bookmarksCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val toggleColors = FilledTonalToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )

        FilledTonalToggleButton(
            checked = activeTab == 0,
            onCheckedChange = { onSelectTab(0) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            colors = toggleColors,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
        ) {
            DrawerTabLabel(
                title = stringResource(id = R.string.chapters),
                count = chaptersCount,
                selected = activeTab == 0
            )
        }

        FilledTonalToggleButton(
            checked = activeTab == 1,
            onCheckedChange = { onSelectTab(1) },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            colors = toggleColors,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
        ) {
            DrawerTabLabel(
                title = stringResource(id = R.string.annotations),
                count = bookmarksCount,
                selected = activeTab == 1
            )
        }
    }
}

@Composable
private fun DrawerTabLabel(
    title: String,
    count: Int,
    selected: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        StyledText(
            text = title,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (count > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            StyledText(
                text = count.toString(),
                modifier = Modifier
                    .background(
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        shape = CircleShape
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChapterProgressBadge(progressText: String) {
    StyledText(
        text = progressText,
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f),
                shape = CircleShape
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        maxLines = 1
    )
}

@Composable
private fun ReaderDrawerEmptyState(
    @DrawableRes icon: Int,
    message: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StyledText(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnnotationDrawerCard(
    bookmark: BookStoryBookmark,
    highlightColors: List<Int>,
    onClick: () -> Unit,
    changeHighlightColor: (ReaderEvent.OnChangeHighlightColor) -> Unit,
    editAnnotation: (ReaderEvent.OnEditAnnotation) -> Unit,
    deleteBookmark: (ReaderEvent.OnDeleteBookmark) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 14.dp else 20.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "AnnotationCardCorner"
    )
    val shape = RoundedCornerShape(cornerRadius)

    val percent = "${bookmark.progress.calculateProgress(0)}%"
    val subtitle = if (bookmark.chapterTitle.isBlank()) {
        percent
    } else {
        "${bookmark.chapterTitle} · $percent"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnnotationTypeIndicator(bookmark = bookmark)
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                StyledText(
                    text = bookmark.quotedText.ifBlank {
                        stringResource(id = R.string.bookmark)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                StyledText(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (bookmark.hasNote) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        StyledText(
                            text = bookmark.note.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnnotationActionsMenu(
                bookmark = bookmark,
                highlightColors = highlightColors,
                changeHighlightColor = changeHighlightColor,
                editAnnotation = editAnnotation,
                deleteBookmark = deleteBookmark
            )
        }
    }
}

@Composable
private fun AnnotationActionsMenu(
    bookmark: BookStoryBookmark,
    highlightColors: List<Int>,
    changeHighlightColor: (ReaderEvent.OnChangeHighlightColor) -> Unit,
    editAnnotation: (ReaderEvent.OnEditAnnotation) -> Unit,
    deleteBookmark: (ReaderEvent.OnDeleteBookmark) -> Unit
) {
    var expanded by remember(bookmark.id) { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert_rounded_24px),
                contentDescription = stringResource(id = R.string.show_more_content_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(x = 0.dp, y = 4.dp),
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp
        ) {
            if (bookmark.isHighlight) {
                HighlightColorSwatches(
                    selectedArgb = bookmark.colorArgb,
                    colors = highlightColors,
                    onSelect = { argb ->
                        changeHighlightColor(
                            ReaderEvent.OnChangeHighlightColor(bookmark.id, argb)
                        )
                    }
                )
            }
            DropdownMenuItem(
                text = { StyledText(text = stringResource(id = R.string.edit_annotation)) },
                onClick = {
                    expanded = false
                    editAnnotation(ReaderEvent.OnEditAnnotation(bookmark))
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit_rounded_24px),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            DropdownMenuItem(
                text = { StyledText(text = stringResource(id = R.string.delete)) },
                onClick = {
                    expanded = false
                    deleteBookmark(ReaderEvent.OnDeleteBookmark(bookmark.id))
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_rounded_24px),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun AnnotationTypeIndicator(bookmark: BookStoryBookmark) {
    val color = when {
        bookmark.isHighlight -> ReaderHighlightColors.colorFor(bookmark.colorArgb)
        bookmark.hasNote -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        when {
            bookmark.hasNote -> Icon(
                painter = painterResource(R.drawable.ic_edit_note_rounded_24px),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onPrimary
            )
            bookmark.isHighlight -> Unit
            else -> Icon(
                painter = painterResource(R.drawable.ic_bookmark_rounded_24px),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HighlightColorSwatches(
    selectedArgb: Int?,
    colors: List<Int>,
    onSelect: (Int) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .width(240.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(colors) { argb ->
            ReaderHighlightColorSwatch(
                color = Color(argb),
                selected = argb == selectedArgb,
                size = 22.dp,
                onClick = { onSelect(argb) }
            )
        }
    }
}
