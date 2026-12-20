package com.byteflipper.everbook.presentation.audiobook

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Only attached to the cover, header and mini player, never the scrollable chapter list. */
@Composable
internal fun Modifier.playerSwipe(expand: Boolean, onSwipe: () -> Unit): Modifier {
    val action by rememberUpdatedState(onSwipe)
    return pointerInput(expand) {
        val threshold = (if (expand) 24.dp else 48.dp).toPx()
        var distance = 0f
        detectVerticalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = { if (distance >= threshold) action() },
            onVerticalDrag = { _, dy -> distance += if (expand) -dy else dy }
        )
    }
}
