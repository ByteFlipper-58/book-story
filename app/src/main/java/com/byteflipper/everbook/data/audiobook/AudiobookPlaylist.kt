package com.byteflipper.everbook.data.audiobook

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.byteflipper.everbook.domain.audiobook.AudiobookTrack
import com.byteflipper.everbook.domain.file.CachedFileCompat
import com.byteflipper.everbook.domain.library.book.Book
import java.io.File

@UnstableApi
internal class AudiobookPlaylist(private val appContext: Context) {
    @Volatile private var sources = emptyMap<String, AudiobookTrack>()

    fun bind(tracks: List<AudiobookTrack>) {
        sources = tracks.associateBy { it.uri }
    }

    // Media3 resolves only the item being opened, on its loader thread.
    fun mediaSourceFactory(): DefaultMediaSourceFactory {
        val factory = ResolvingDataSource.Factory(DefaultDataSource.Factory(appContext)) { spec ->
            val track = sources[spec.uri.toString()]
            if (track == null) spec else spec.withUri(resolvePlayableUri(track))
        }
        return DefaultMediaSourceFactory(factory)
    }

    fun items(book: Book, tracks: List<AudiobookTrack>, authorString: String, coverBytes: ByteArray?) =
        tracks.map { track ->
            val resolvedUri = track.uri.toUri()
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(book.title)
                .setArtist(authorString.ifBlank { track.title })
                .setAlbumTitle(book.title)
                .setDisplayTitle(book.title)
                .setSubtitle(track.title)
                .setIsPlayable(true)
            if (coverBytes != null && coverBytes.isNotEmpty()) {
                metadataBuilder.setArtworkData(coverBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
            MediaItem.Builder()
                .setMediaId("audiobook_${book.id}_${track.trackIndex}")
                .setUri(resolvedUri)
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }

    private fun resolvePlayableUri(track: AudiobookTrack): Uri {
        val parsed = runCatching { track.uri.toUri() }.getOrNull()
        if (parsed != null) {
            if (parsed.scheme == "file") {
                val f = File(parsed.path.orEmpty())
                if (f.exists() && f.canRead()) return parsed
            } else if (parsed.scheme == "content") {
                val accessible = runCatching {
                    appContext.contentResolver.query(parsed, null, null, null, null)?.use { true } ?: false
                }.getOrDefault(false)
                if (accessible) return parsed
            }
        }
        val fallback = CachedFileCompat.fromFullPath(appContext, track.filePath)
        return fallback?.uri ?: parsed ?: track.filePath.toUri()
    }
}
