/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.BuildConfig
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.components.common.adaptiveEdgeToEdgeContentPadding
import com.byteflipper.everbook.presentation.core.constants.provideContributorsPage
import com.byteflipper.everbook.presentation.core.constants.provideIssuesPage
import com.byteflipper.everbook.presentation.core.constants.provideSupportPage
import com.byteflipper.everbook.presentation.core.constants.provideTranslationPage
import com.byteflipper.everbook.presentation.settings.components.SettingsCardGap
import com.byteflipper.everbook.presentation.settings.components.SettingsSectionHorizontalPadding
import com.byteflipper.everbook.presentation.settings.components.settingsSegmentedShape
import com.byteflipper.everbook.ui.about.AboutEvent

private data class AboutEntry(
    val title: String,
    val description: String?,
    val leadingIcon: Int,
    val trailingIcon: Int? = null,
    val isEnabled: Boolean = true,
    val trailing: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit
)

@Composable
fun AboutLayout(
    paddingValues: PaddingValues,
    listState: LazyListState,
    isCheckingUpdate: Boolean,
    canLeaveReview: Boolean,
    navigateToBrowserPage: (AboutEvent.OnNavigateToBrowserPage) -> Unit,
    onCheckForUpdate: (AboutEvent.OnCheckForUpdate) -> Unit,
    onLeaveReview: (AboutEvent.OnLeaveReview) -> Unit,
    navigateToLicenses: () -> Unit,
    navigateToCredits: () -> Unit,
    navigateToChangelog: () -> Unit
) {
    val context = LocalContext.current

    val appEntries = buildList {
        add(
            AboutEntry(
                title = stringResource(id = R.string.app_version_option),
                description = stringResource(
                    id = if (isCheckingUpdate) {
                        R.string.app_version_option_desc_checking
                    } else {
                        R.string.app_version_option_desc_1
                    },
                    BuildConfig.VERSION_NAME
                ),
                leadingIcon = R.drawable.ic_system_update_rounded_24px,
                trailingIcon = if (isCheckingUpdate) null else R.drawable.ic_refresh_rounded_24px,
                isEnabled = !isCheckingUpdate,
                trailing = if (isCheckingUpdate) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                } else {
                    null
                },
                onClick = {
                    onCheckForUpdate(AboutEvent.OnCheckForUpdate(context = context))
                }
            )
        )
        add(
            AboutEntry(
                title = stringResource(id = R.string.changelog_option),
                description = stringResource(id = R.string.changelog_option_desc),
                leadingIcon = R.drawable.ic_new_releases_rounded_24px,
                trailingIcon = R.drawable.ic_chevron_forward_rounded_24px,
                onClick = navigateToChangelog
            )
        )
        if (canLeaveReview) {
            add(
                AboutEntry(
                    title = stringResource(id = R.string.leave_review_option),
                    description = stringResource(id = R.string.leave_review_option_desc),
                    leadingIcon = R.drawable.ic_star_rounded_24px,
                    trailingIcon = R.drawable.ic_open_in_new_rounded_24px,
                    onClick = {
                        onLeaveReview(AboutEvent.OnLeaveReview(context = context))
                    }
                )
            )
        }
    }

    val communityEntries = listOf(
        AboutEntry(
            title = stringResource(id = R.string.report_bug_option),
            description = stringResource(id = R.string.report_bug_option_desc),
            leadingIcon = R.drawable.ic_warning_rounded_24px,
            trailingIcon = R.drawable.ic_open_in_new_rounded_24px,
            onClick = {
                navigateToBrowserPage(
                    AboutEvent.OnNavigateToBrowserPage(
                        page = provideIssuesPage(),
                        context = context
                    )
                )
            }
        ),
        AboutEntry(
            title = stringResource(id = R.string.help_translate_option),
            description = stringResource(id = R.string.help_translate_option_desc),
            leadingIcon = R.drawable.ic_translate_rounded_24px,
            trailingIcon = R.drawable.ic_open_in_new_rounded_24px,
            onClick = {
                navigateToBrowserPage(
                    AboutEvent.OnNavigateToBrowserPage(
                        page = provideTranslationPage(),
                        context = context
                    )
                )
            }
        ),
        AboutEntry(
            title = stringResource(id = R.string.support_development_option),
            description = stringResource(id = R.string.support_development_option_desc),
            leadingIcon = R.drawable.ic_emoji_events_rounded_24px,
            trailingIcon = R.drawable.ic_open_in_new_rounded_24px,
            onClick = {
                navigateToBrowserPage(
                    AboutEvent.OnNavigateToBrowserPage(
                        page = provideSupportPage(),
                        context = context
                    )
                )
            }
        )
    )

    val projectEntries = listOf(
        AboutEntry(
            title = stringResource(id = R.string.contributors_option),
            description = stringResource(id = R.string.contributors_option_desc),
            leadingIcon = R.drawable.ic_person_rounded_24px,
            trailingIcon = R.drawable.ic_open_in_new_rounded_24px,
            onClick = {
                navigateToBrowserPage(
                    AboutEvent.OnNavigateToBrowserPage(
                        page = provideContributorsPage(),
                        context = context
                    )
                )
            }
        ),
        AboutEntry(
            title = stringResource(id = R.string.credits_option),
            description = stringResource(id = R.string.credits_option_desc),
            leadingIcon = R.drawable.ic_info_rounded_24px,
            trailingIcon = R.drawable.ic_chevron_forward_rounded_24px,
            onClick = navigateToCredits
        ),
        AboutEntry(
            title = stringResource(id = R.string.licenses_option),
            description = stringResource(id = R.string.licenses_option_desc),
            leadingIcon = R.drawable.ic_policy_rounded_24px,
            trailingIcon = R.drawable.ic_chevron_forward_rounded_24px,
            onClick = navigateToLicenses
        )
    )

    EdgeToEdgeContentBox(paddingValues = paddingValues) {
        LazyColumnWithScrollbar(
            parentModifier = Modifier.fillMaxSize(),
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = adaptiveEdgeToEdgeContentPadding(
                scaffoldPadding = paddingValues,
                start = SettingsSectionHorizontalPadding,
                top = 12.dp,
                end = SettingsSectionHorizontalPadding,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "about_hero") {
                AboutHeroHeader()
            }

            item(key = "about_app_group") {
                AboutSegmentedGroup(entries = appEntries)
            }

            item(key = "about_community_group") {
                AboutSegmentedGroup(entries = communityEntries)
            }

            item(key = "about_project_group") {
                AboutSegmentedGroup(entries = projectEntries)
            }

            item(key = "about_badges") {
                AboutBadges(navigateToBrowserPage = navigateToBrowserPage)
            }
        }
    }
}

@Composable
private fun AboutHeroHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.everbook),
            contentDescription = stringResource(id = R.string.app_icon_content_desc),
            modifier = Modifier
                .size(96.dp)
                .scale(1.65f)
        )

        Spacer(modifier = Modifier.height(10.dp))

        StyledText(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            ),
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            StyledText(
                text = "v${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AboutSegmentedGroup(entries: List<AboutEntry>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SettingsCardGap)
    ) {
        entries.forEachIndexed { index, entry ->
            AboutItem(
                title = entry.title,
                description = entry.description,
                leadingIcon = entry.leadingIcon,
                trailingIcon = entry.trailingIcon,
                shape = settingsSegmentedShape(index = index, count = entries.size),
                isOnClickEnabled = entry.isEnabled,
                trailing = entry.trailing,
                onClick = entry.onClick
            )
        }
    }
}
