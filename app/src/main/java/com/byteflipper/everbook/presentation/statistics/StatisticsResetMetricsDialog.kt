/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.statistics

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.byteflipper.everbook.R
import com.byteflipper.everbook.presentation.core.components.dialog.Dialog

@Composable
internal fun ResetMetricsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        icon = R.drawable.ic_settings_backup_restore_rounded_24px,
        title = stringResource(id = R.string.statistics_reset_metrics_title),
        description = stringResource(id = R.string.statistics_reset_metrics_desc),
        actionEnabled = true,
        actionText = stringResource(id = R.string.statistics_reset_layout_action),
        destructive = true,
        onDismiss = onDismiss,
        onAction = onConfirm,
        withContent = false
    )
}
