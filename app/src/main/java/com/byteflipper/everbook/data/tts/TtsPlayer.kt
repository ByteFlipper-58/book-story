/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.tts

import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.byteflipper.everbook.domain.tts.TtsController
import com.byteflipper.everbook.domain.tts.TtsPlaybackStatus
import com.byteflipper.everbook.domain.tts.TtsSessionState
import com.byteflipper.everbook.domain.tts.TtsTimeline
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@UnstableApi
class TtsPlayer(
    looper: Looper,
    private val controller: TtsController
) : SimpleBasePlayer(looper) {

    fun invalidateFromController() {
        invalidateState()
    }

    fun buildMediaItem(session: TtsSessionState = controller.state.value): MediaItem {
        val metadata = buildMediaMetadata(session)
        return MediaItem.Builder()
            .setMediaId("everbook_tts_${session.bookId}")
            .setMediaMetadata(metadata)
            .build()
    }

    private fun buildMediaMetadata(session: TtsSessionState): MediaMetadata {
        val titleText = session.bookTitle.ifBlank { "EverBook" }
        val artistText = listOfNotNull(
            session.chapterTitle.takeIf { it.isNotBlank() },
            session.bookAuthor.takeIf { it.isNotBlank() }
        ).joinToString(" · ").ifBlank { session.currentTextPreview }

        val totalUnits = session.totalUnits
        val totalDurationMs = TtsTimeline.toMediaTime(session.totalDurationMs, session.rate)
        val isSeekable = totalUnits > 0 && totalDurationMs > 0L

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(titleText)
            .setArtist(artistText)
            .setAlbumTitle(titleText)
            .setIsBrowsable(false)
            .setIsPlayable(true)

        if (isSeekable) {
            metadataBuilder.setDurationMs(totalDurationMs)
        }

        val coverBytes = controller.currentCoverArt()
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            metadataBuilder.setArtworkData(coverBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }

        return metadataBuilder.build()
    }

    override fun getState(): State {
        val session = controller.state.value
        val hasUnits = session.totalUnits > 0
        val playbackState = when (session.status) {
            TtsPlaybackStatus.Preparing,
            TtsPlaybackStatus.Buffering -> Player.STATE_BUFFERING

            TtsPlaybackStatus.Playing,
            TtsPlaybackStatus.Paused -> Player.STATE_READY

            TtsPlaybackStatus.Idle,
            TtsPlaybackStatus.Error -> Player.STATE_IDLE
        }

        val isPlayWhenReady = session.status == TtsPlaybackStatus.Playing ||
            session.status == TtsPlaybackStatus.Preparing ||
            session.status == TtsPlaybackStatus.Buffering

        val totalDurationMs = TtsTimeline.toMediaTime(session.totalDurationMs, session.rate)
        val isSeekable = hasUnits && totalDurationMs > 0L

        val mediaItem = buildMediaItem(session)
        val metadata = mediaItem.mediaMetadata

        val mediaItemDataBuilder = MediaItemData.Builder(mediaItem.mediaId)
            .setMediaItem(mediaItem)
            .setMediaMetadata(metadata)

        val currentPositionMs = if (isSeekable) {
            mediaItemDataBuilder
                .setIsSeekable(true)
                .setDurationUs(totalDurationMs * 1_000L)
            TtsTimeline.toMediaTime(session.currentPositionMs, session.rate).coerceIn(0L, totalDurationMs)
        } else {
            mediaItemDataBuilder.setIsSeekable(false)
            0L
        }

        val stateBuilder = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder()
                    .add(Player.COMMAND_PLAY_PAUSE)
                    .add(Player.COMMAND_STOP)
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
                    .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_BACK)
                    .add(Player.COMMAND_SEEK_FORWARD)
                    .add(Player.COMMAND_SET_SPEED_AND_PITCH)
                    .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                    .add(Player.COMMAND_GET_TIMELINE)
                    .add(Player.COMMAND_GET_METADATA)
                    .build()
            )
            .setPlayWhenReady(
                isPlayWhenReady,
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
            )
            .setPlaybackState(playbackState)
            .setPlaybackParameters(PlaybackParameters(session.rate.coerceIn(0.5f, 2.5f)))
            .setPlaylist(listOf(mediaItemDataBuilder.build()))
            .setCurrentMediaItemIndex(0)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build()
            )

        if (isSeekable) {
            val supplier = if (isPlayWhenReady && playbackState == Player.STATE_READY) {
                PositionSupplier.getExtrapolating(
                    currentPositionMs,
                    session.rate.coerceIn(0.5f, 2.5f)
                )
            } else {
                PositionSupplier.getConstant(currentPositionMs)
            }
            stateBuilder.setContentPositionMs(supplier)
        }

        return stateBuilder.build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) {
            when (controller.state.value.status) {
                TtsPlaybackStatus.Paused,
                TtsPlaybackStatus.Idle -> controller.resume()

                TtsPlaybackStatus.Error -> {
                    controller.dismissError()
                    controller.play()
                }

                else -> Unit
            }
        } else {
            controller.pause()
        }
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        if (controller.state.value.status != TtsPlaybackStatus.Idle) {
            controller.stop()
        }
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int
    ): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> controller.skipParagraph(+1)

            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> controller.skipParagraph(-1)

            Player.COMMAND_SEEK_FORWARD -> controller.seekByDeltaMs(
                TtsTimeline.toListeningTime(SEEK_INCREMENT_MS, controller.state.value.rate)
            )

            Player.COMMAND_SEEK_BACK -> controller.seekByDeltaMs(
                -TtsTimeline.toListeningTime(SEEK_INCREMENT_MS, controller.state.value.rate)
            )

            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_DEFAULT_POSITION -> {
                if (positionMs != C.TIME_UNSET) {
                    controller.seekToPositionMs(
                        TtsTimeline.toListeningTime(positionMs, controller.state.value.rate)
                    )
                }
            }
        }
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    override fun handleSetPlaybackParameters(
        playbackParameters: PlaybackParameters
    ): ListenableFuture<*> {
        controller.updateRate(playbackParameters.speed)
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    companion object {
        const val SEEK_INCREMENT_MS = 15_000L
    }
}
