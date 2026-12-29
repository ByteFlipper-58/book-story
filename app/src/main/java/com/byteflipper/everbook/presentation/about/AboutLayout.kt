/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.BuildConfig
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.common.EdgeToEdgeContentBox
import com.byteflipper.everbook.presentation.core.components.common.LazyColumnWithScrollbar
import com.byteflipper.everbook.presentation.core.components.common.adaptiveHorizontalEdgePadding
import com.byteflipper.everbook.presentation.core.components.common.bottomEdgeToEdgeInsets
import com.byteflipper.everbook.presentation.core.constants.provideContributorsPage
import com.byteflipper.everbook.presentation.core.constants.provideIssuesPage
import com.byteflipper.everbook.presentation.core.constants.provideSupportPage
import com.byteflipper.everbook.presentation.core.constants.provideTranslationPage
import com.byteflipper.everbook.ui.about.AboutEvent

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
    val (edgeStart, edgeEnd) = adaptiveHorizontalEdgePadding(scaffoldPadding = paddingValues)
    val bottomSafePadding = bottomEdgeToEdgeInsets().asPaddingValues().calculateBottomPadding()

    EdgeToEdgeContentBox(
        paddingValues = paddingValues,
        bottomScrimColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        LazyColumnWithScrollbar(
            parentModifier = Modifier.fillMaxSize(),
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(top = paddingValues.calculateTopPadding())
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = edgeStart, end = edgeEnd),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painterResource(id = R.drawable.everbook),
                        contentDescription = stringResource(id = R.string.app_icon_content_desc),
                        modifier = Modifier
                            .padding(8.dp)
                            .size(121.dp)
                            .scale(2f),
                        //tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(
                            start = 16.dp + edgeStart,
                            end = 16.dp + edgeEnd,
                            top = 24.dp,
                            bottom = 16.dp + bottomSafePadding
                        )
                ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AboutItem(
                        title = stringResource(id = R.string.app_version_option),
                        description = stringResource(
                            id = if (isCheckingUpdate) {
                                R.string.app_version_option_desc_checking
                            } else {
                                R.string.app_version_option_desc_1
                            },
                            BuildConfig.VERSION_NAME
                        ),
                        trailing = if (isCheckingUpdate) {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        } else null,
                    ) {
                        if (!isCheckingUpdate) {
                            onCheckForUpdate(
                                AboutEvent.OnCheckForUpdate(context = context)
                            )
                        }
                    }

                    AboutItem(
                        title = stringResource(id = R.string.changelog_option),
                        description = stringResource(id = R.string.changelog_option_desc)
                    ) {
                        navigateToChangelog()
                    }

                    if (canLeaveReview) {
                        AboutItem(
                            title = stringResource(id = R.string.leave_review_option),
                            description = stringResource(id = R.string.leave_review_option_desc)
                        ) {
                            onLeaveReview(
                                AboutEvent.OnLeaveReview(context = context)
                            )
                        }
                    }

                    AboutItem(
                        title = stringResource(id = R.string.report_bug_option),
                        description = stringResource(id = R.string.report_bug_option_desc)
                    ) {
                        navigateToBrowserPage(
                            AboutEvent.OnNavigateToBrowserPage(
                                page = provideIssuesPage(),
                                context = context
                            )
                        )
                    }

                    AboutItem(
                        title = stringResource(id = R.string.contributors_option),
                        description = stringResource(id = R.string.contributors_option_desc)
                    ) {
                        navigateToBrowserPage(
                            AboutEvent.OnNavigateToBrowserPage(
                                page = provideContributorsPage(),
                                context = context
                            )
                        )
                    }

                    AboutItem(
                        title = stringResource(id = R.string.licenses_option),
                        description = stringResource(id = R.string.licenses_option_desc)
                    ) {
                        navigateToLicenses()
                    }

                    AboutItem(
                        title = stringResource(id = R.string.credits_option),
                        description = stringResource(id = R.string.credits_option_desc)
                    ) {
                        navigateToCredits()
                    }

                    AboutItem(
                        title = stringResource(id = R.string.help_translate_option),
                        description = stringResource(id = R.string.help_translate_option_desc)
                    ) {
                        navigateToBrowserPage(
                            AboutEvent.OnNavigateToBrowserPage(
                                page = provideTranslationPage(),
                                context = context
                            )
                        )
                    }

                    AboutItem(
                        title = stringResource(id = R.string.support_development_option),
                        description = stringResource(id = R.string.support_development_option_desc)
                    ) {
                        navigateToBrowserPage(
                            AboutEvent.OnNavigateToBrowserPage(
                                page = provideSupportPage(),
                                context = context
                            )
                        )
                    }

                    AboutBadges(
                        navigateToBrowserPage = navigateToBrowserPage
                    )
                }
            }
        }
        }
    }
}
