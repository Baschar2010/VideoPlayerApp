package com.baschar.videoplayer.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.baschar.videoplayer.data.VideoEntity

/**
 * Stable media IDs are the Room row IDs. This is what lets the UI and the service refer to the
 * same item without relying on playlist indices, which change when items are reordered.
 */
fun VideoEntity.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist("VideoPlayer")
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build(),
    )
    .build()
