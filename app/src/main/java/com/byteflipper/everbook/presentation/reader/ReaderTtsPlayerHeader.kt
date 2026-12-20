package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R

internal enum class FullscreenTtsCenterMode { COVER, LYRICS }

@Composable
internal fun FullscreenPlayerHeader(
    bookTitle: String,
    authorText: String,
    centerMode: FullscreenTtsCenterMode,
    compact: Boolean,
    onSelectCenterMode: (FullscreenTtsCenterMode) -> Unit,
    onOpenChapters: () -> Unit,
    onCollapse: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.padding(top = 2.dp, bottom = if (compact) 4.dp else 6.dp)
                .width(36.dp).height(4.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        )
        val density = LocalDensity.current
        var leftWidth by remember { mutableIntStateOf(0) }
        var rightWidth by remember { mutableIntStateOf(0) }
        val measuredEdge = with(density) { maxOf(leftWidth, rightWidth).toDp() }
        val edgePadding = if (leftWidth > 0 || rightWidth > 0) maxOf(measuredEdge + 8.dp, 48.dp)
            else if (compact) 84.dp else 92.dp
        Box(Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier.align(Alignment.CenterStart)
                    .onSizeChanged { leftWidth = it.width }.size(if (compact) 36.dp else 40.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_keyboard_arrow_down_rounded_24px),
                    stringResource(R.string.tts_fullscreen_close_content_desc),
                    Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = edgePadding)
                    .clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenChapters)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = bookTitle,
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth().basicMarquee(
                        iterations = Int.MAX_VALUE, initialDelayMillis = 1200, repeatDelayMillis = 1800
                    )
                )
                if (authorText.isNotBlank()) Text(
                    text = authorText, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth().basicMarquee(
                        iterations = Int.MAX_VALUE, initialDelayMillis = 1200, repeatDelayMillis = 1800
                    )
                )
            }
            FullscreenModeSwitcher(
                centerMode = centerMode,
                onSelectCenterMode = onSelectCenterMode,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .onSizeChanged { rightWidth = it.width }
            )
        }
    }
}

@Composable
internal fun FullscreenLandscapeHeader(
    bookTitle: String,
    authorText: String,
    compact: Boolean,
    onOpenChapters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenChapters)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = bookTitle,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = 1200,
                    repeatDelayMillis = 1800
                )
        )
        if (authorText.isNotBlank()) {
            Text(
                text = authorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1200,
                        repeatDelayMillis = 1800
                    )
            )
        }
    }
}

@Composable
internal fun FullscreenModeSwitcher(
    centerMode: FullscreenTtsCenterMode,
    onSelectCenterMode: (FullscreenTtsCenterMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
        modifier = modifier
    ) {
        val selectionOffset by animateDpAsState(
            if (centerMode == FullscreenTtsCenterMode.COVER) 0.dp else 32.dp,
            spring(dampingRatio = 0.8f, stiffness = 450f),
            label = "tts_center_mode_thumb"
        )
        Box(Modifier.padding(3.dp)) {
            Box(
                Modifier
                    .offset(x = selectionOffset)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FullscreenHeaderModeChip(
                    centerMode == FullscreenTtsCenterMode.COVER,
                    R.drawable.ic_image_rounded_24px,
                    stringResource(R.string.tts_fullscreen_mode_cover)
                ) { onSelectCenterMode(FullscreenTtsCenterMode.COVER) }
                FullscreenHeaderModeChip(
                    centerMode == FullscreenTtsCenterMode.LYRICS,
                    R.drawable.ic_subject_rounded_24px,
                    stringResource(R.string.tts_fullscreen_mode_lyrics)
                ) { onSelectCenterMode(FullscreenTtsCenterMode.LYRICS) }
            }
        }
    }
}

@Composable
private fun FullscreenHeaderModeChip(selected: Boolean, iconRes: Int, contentDesc: String, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 1.08f else 0.94f, spring(dampingRatio = 0.75f, stiffness = 450f),
        label = "tts_center_mode_icon_scale"
    )
    val foreground by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(180), label = "header_mode_fg"
    )
    Surface(onClick, Modifier.size(30.dp), shape = CircleShape, color = Color.Transparent) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(iconRes), contentDesc,
                Modifier.size(17.dp).graphicsLayer { scaleX = scale; scaleY = scale }, tint = foreground
            )
        }
    }
}
