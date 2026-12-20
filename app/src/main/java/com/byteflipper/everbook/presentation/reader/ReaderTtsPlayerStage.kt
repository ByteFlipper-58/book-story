package com.byteflipper.everbook.presentation.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.byteflipper.everbook.R
import com.byteflipper.everbook.domain.library.book.Book
import com.byteflipper.everbook.domain.reader.ReaderText
import com.byteflipper.everbook.presentation.core.components.common.AsyncCoverImage

@Composable
internal fun FullscreenCenterStage(
    centerMode: FullscreenTtsCenterMode,
    book: Book,
    text: List<ReaderText>,
    player: TtsPlayerUiState,
    compactHeight: Boolean,
    landscape: Boolean = false,
    explicitCoverSide: Dp? = null,
    onSwitchToLyrics: () -> Unit,
    onSeekToReaderIndex: (Int) -> Unit
) {
    val timingDescription = when (player.timingQuality) {
        com.byteflipper.everbook.domain.tts.TtsTimingQuality.APPROXIMATE ->
            stringResource(R.string.tts_timing_approximate)
        com.byteflipper.everbook.domain.tts.TtsTimingQuality.PROVIDER ->
            stringResource(R.string.tts_timing_provider)
        else -> ""
    }
    AnimatedContent(
        targetState = centerMode,
        transitionSpec = {
            val direction = if (targetState == FullscreenTtsCenterMode.LYRICS) 1 else -1
            (fadeIn(tween(240, delayMillis = 30)) +
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { direction * it / 8 } +
                scaleIn(tween(300), initialScale = 0.97f)) togetherWith
                (fadeOut(tween(160)) +
                    slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -direction * it / 10 })
        },
        modifier = Modifier.fillMaxSize().semantics { stateDescription = timingDescription },
        label = "fullscreen_tts_center_mode"
    ) { mode ->
        when (mode) {
            FullscreenTtsCenterMode.COVER -> FullscreenCoverView(
                book = book,
                playing = player.ttsPlaying,
                compactHeight = compactHeight,
                landscape = landscape,
                explicitCoverSide = explicitCoverSide,
                onSwitchToLyrics = onSwitchToLyrics
            )

            FullscreenTtsCenterMode.LYRICS -> FullscreenLyricsView(
                player.sourceText.ifEmpty { text },
                player.ttsPlaying,
                player.ttsSpokenIndex,
                player.ttsCharStart,
                player.ttsCharEnd,
                compactHeight,
                onSeekToReaderIndex
            )
        }
    }
}

@Composable
private fun FullscreenCoverView(
    book: Book,
    playing: Boolean,
    compactHeight: Boolean,
    landscape: Boolean,
    explicitCoverSide: Dp?,
    onSwitchToLyrics: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "fullscreen_cover_scale"
    )
    val elevation by animateDpAsState(
        targetValue = if (playing) 16.dp else 6.dp,
        animationSpec = tween(250),
        label = "fullscreen_cover_elevation"
    )
    val corner by animateDpAsState(
        targetValue = if (playing) 28.dp else 20.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "fullscreen_cover_corner"
    )
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (landscape) Alignment.Center else BiasAlignment(0f, -0.15f)
    ) {
        val side = explicitCoverSide ?: if (landscape) {
            minOf(
                (maxWidth * 0.92f).coerceAtLeast(48.dp),
                (maxHeight * 0.90f).coerceAtLeast(48.dp),
                340.dp
            )
        } else {
            minOf(
                (maxWidth * 0.86f).coerceAtLeast(48.dp),
                (maxHeight * 0.94f).coerceAtLeast(48.dp),
                if (compactHeight) 252.dp else 308.dp
            )
        }
        val coverShape = RoundedCornerShape(corner)
        Surface(
            onClick = onSwitchToLyrics,
            shape = coverShape,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .size(side)
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = elevation,
                    shape = coverShape,
                    ambientColor = MaterialTheme.colorScheme.primary,
                    spotColor = MaterialTheme.colorScheme.primary
                )
        ) {
            if (book.coverImage != null) {
                AsyncCoverImage(uri = book.coverImage, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.tertiaryContainer
                                )
                            )
                        )
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_menu_book_rounded_24px),
                            contentDescription = null,
                            modifier = Modifier.size(if (side < 180.dp) 40.dp else 56.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        val author = book.author.asString()
                        if (author.isNotBlank() && side >= 180.dp) {
                            Text(
                                text = author,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
