package com.baschar.videoplayer.playback

import com.baschar.videoplayer.data.MediaType
import com.baschar.videoplayer.data.VideoEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class MixedPlaylistPlaybackTest {
    @Test
    fun mediaItems_preserveOrderAndIds_forMixedVideoAndAudio() {
        val items = listOf(
            VideoEntity(id = 1, playlistId = 1, uri = "content://v1", title = "Video 1", durationMs = 1000, sortOrder = 1, mediaType = MediaType.VIDEO, mimeType = "video/mp4"),
            VideoEntity(id = 2, playlistId = 1, uri = "content://a1", title = "Song 1", durationMs = 2000, sortOrder = 2, mediaType = MediaType.AUDIO, mimeType = "audio/mpeg"),
            VideoEntity(id = 3, playlistId = 1, uri = "content://v2", title = "Video 2", durationMs = 3000, sortOrder = 3, mediaType = MediaType.VIDEO, mimeType = "video/mp4"),
        )
        val mediaItems = items.map { it.toMediaItem() }
        assertEquals(listOf("1", "2", "3"), mediaItems.map { it.mediaId })
        assertEquals(listOf("Video 1", "Song 1", "Video 2"), mediaItems.map { it.mediaMetadata.title?.toString() })
        // Mixed queue preserves source order (video/audio interleaved); playback service plays in queue order.
        assertEquals(listOf(MediaType.VIDEO, MediaType.AUDIO, MediaType.VIDEO), items.map { it.mediaType })
    }
}
