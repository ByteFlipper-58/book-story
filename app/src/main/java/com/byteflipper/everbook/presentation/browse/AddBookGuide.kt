/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.FloatingIslandOption
import com.byteflipper.everbook.presentation.core.components.common.FloatingSegmentedIsland
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.rememberScanFolderPicker
import com.byteflipper.everbook.presentation.core.components.common.scanFolders
import com.byteflipper.everbook.presentation.core.constants.provideAudioExtensions
import com.byteflipper.everbook.presentation.core.constants.provideEbookExtensions
import com.byteflipper.everbook.presentation.navigator.NavigatorBackIconButton

internal enum class GuideFormat(val label: Int, val intro: Int, val finish: Int) {
    BOOK(R.string.guide_books, R.string.guide_book_intro, R.string.guide_book_finish),
    SINGLE(R.string.guide_single, R.string.guide_single_intro, R.string.guide_single_finish),
    TRACKS(R.string.guide_tracks, R.string.guide_tracks_intro, R.string.guide_tracks_finish),
    DISCS(R.string.guide_discs, R.string.guide_discs_intro, R.string.guide_discs_finish),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddBookGuide(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var folderReady by remember(context) { mutableStateOf(context.scanFolders().isNotEmpty()) }
    val chooseFolder = rememberScanFolderPicker { folderReady = true }
    var audio by rememberSaveable { mutableStateOf(false) }
    var format by rememberSaveable { mutableStateOf(GuideFormat.SINGLE) }
    val guide = if (audio) format else GuideFormat.BOOK
    val colors = MaterialTheme.colorScheme
    val compact = LocalConfiguration.current.screenHeightDp < 480
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(behavior.nestedScrollConnection),
            containerColor = colors.surface,
            floatingActionButtonPosition = FabPosition.Center,
            floatingActionButton = {
                FloatingSegmentedIsland(
                    options =
                        listOf(
                            FloatingIslandOption(false, stringResource(R.string.guide_books)),
                            FloatingIslandOption(true, stringResource(R.string.guide_audio)),
                        ),
                    selectedValue = audio,
                    onSelect = { audio = it },
                    equalWidth = true,
                )
            },
            topBar = {
                if (compact) {
                    TopAppBar(
                        title = { StyledText(stringResource(R.string.book_guide_title)) },
                        navigationIcon = { NavigatorBackIconButton(navigateBack = onDismiss) },
                    )
                } else
                    LargeTopAppBar(
                        title = { StyledText(stringResource(R.string.book_guide_title)) },
                        navigationIcon = { NavigatorBackIconButton(navigateBack = onDismiss) },
                        scrollBehavior = behavior,
                        colors =
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.surface,
                                scrolledContainerColor = colors.surfaceContainer,
                            ),
                    )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(key(audio) { rememberScrollState() })
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (audio) {
                        AudioFormatPicker(format) { format = it }
                        Spacer(Modifier.height(12.dp))
                    }
                    val shape = MaterialTheme.shapes.extraLarge
                    val joint = CornerSize(3.dp)
                    GuideRow(
                        shape.copy(bottomStart = joint, bottomEnd = joint),
                        if (audio) R.drawable.ic_headphones
                        else R.drawable.ic_menu_book_rounded_24px,
                        if (audio) R.string.guide_prepare else R.string.guide_find,
                        guide.intro,
                    ) {
                        GuideFormats(audio)
                        GuideFiles(guide)
                    }
                    if (audio) {
                        GuideRow(
                            shape.copy(joint, joint, joint, joint),
                            R.drawable.ic_image_rounded_24px,
                            R.string.guide_extras,
                            if (guide == GuideFormat.DISCS) R.string.guide_extras_discs
                            else R.string.guide_extras_folder,
                        ) {
                            GuideAttachment(
                                R.drawable.ic_image_rounded_24px,
                                "cover.jpg",
                                R.string.guide_cover,
                            )
                            GuideAttachment(
                                R.drawable.ic_description_rounded_24px,
                                "description.txt",
                                R.string.guide_description,
                            )
                            GuideText(stringResource(R.string.guide_extras_choice))
                        }
                    }
                    GuideRow(
                        shape.copy(joint, joint, joint, joint),
                        if (folderReady) R.drawable.ic_check_rounded_24px
                        else R.drawable.ic_folder_rounded_24px,
                        if (folderReady) R.string.guide_ready else R.string.guide_connect,
                        if (folderReady) R.string.guide_ready_body else R.string.guide_connect_body,
                    ) {
                        FilledTonalButton(onClick = chooseFolder) {
                            StyledText(
                                stringResource(
                                    if (folderReady) R.string.book_guide_another
                                    else R.string.book_guide_choose
                                )
                            )
                        }
                    }
                    GuideRow(
                        shape.copy(topStart = joint, topEnd = joint),
                        R.drawable.ic_local_library_rounded_24px,
                        if (audio) R.string.guide_listen else R.string.guide_read,
                        guide.finish,
                    ) {
                        if (guide == GuideFormat.TRACKS || guide == GuideFormat.DISCS) {
                            GuideText(
                                stringResource(
                                    R.string.guide_merge,
                                    stringResource(R.string.audio_import_merge),
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioFormatPicker(current: GuideFormat, select: (GuideFormat) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val options =
        listOf(
            GuideFormat.SINGLE to R.drawable.ic_headphones,
            GuideFormat.TRACKS to R.drawable.ic_folder_rounded_24px,
            GuideFormat.DISCS to R.drawable.ic_guide_discs,
        )
    StyledText(
        stringResource(R.string.guide_format),
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 12.dp),
        style = MaterialTheme.typography.titleMedium,
    )
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (option, icon) ->
            val selected = current == option
            val shape = MaterialTheme.shapes.large
            Surface(
                modifier =
                    Modifier.weight(1f).fillMaxHeight().clip(shape).selectable(
                        selected,
                        role = Role.RadioButton,
                    ) {
                        select(option)
                    },
                shape = shape,
                color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
                contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            ) {
                Column(
                    Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                    Icon(painterResource(icon), null, Modifier.size(26.dp))
                    StyledText(
                        stringResource(option.label),
                        style =
                            MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideRow(
    shape: androidx.compose.ui.graphics.Shape,
    icon: Int,
    title: Int,
    body: Int,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().padding(vertical = 1.dp),
        shape = shape,
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(painterResource(icon), null, Modifier.size(24.dp), colors.primary)
                StyledText(
                    stringResource(title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            stringResource(body).lines().forEach { GuideText(it) }
            content()
        }
    }
}

private val guideEmphasis = Regex("«[^»]+»|“[^”]+”")

@Composable
private fun GuideText(text: String) {
    val colors = MaterialTheme.colorScheme
    val emphasis = SpanStyle(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    StyledText(
        text =
            buildAnnotatedString {
                append(text)
                guideEmphasis.findAll(text).forEach {
                    addStyle(emphasis, it.range.first, it.range.last + 1)
                }
            },
        style = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurfaceVariant),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuideFormats(audio: Boolean) {
    val extensions =
        remember(audio) { if (audio) provideAudioExtensions() else provideEbookExtensions() }
    StyledText(stringResource(R.string.guide_formats), style = MaterialTheme.typography.titleSmall)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        extensions.forEach { extension ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                StyledText(
                    extension.removePrefix(".").uppercase(),
                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun GuideAttachment(icon: Int, name: String, description: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StyledText(name, style = MaterialTheme.typography.titleSmall)
            StyledText(
                stringResource(description),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
            )
        }
    }
}
