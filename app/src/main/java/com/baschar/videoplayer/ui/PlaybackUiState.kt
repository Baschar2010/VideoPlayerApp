package com.baschar.videoplayer.ui

import androidx.media3.common.Player

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val connectionError: String? = null,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val mediaId: Long? = null,
    val index: Int = 0,
    val itemCount: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val repeatMode: Int = Player.REPEAT_MODE_ALL,
    val volume: Float = 1f,
    val playbackState: Int = Player.STATE_IDLE,
    val speed: Float = 1f,
    val shuffle: Boolean = false,
) {
    val hasPrevious: Boolean
        get() = itemCount > 0 && (index > 0 || repeatMode != Player.REPEAT_MODE_OFF)

    val hasNext: Boolean
        get() = itemCount > 0 && (index < itemCount - 1 || repeatMode != Player.REPEAT_MODE_OFF)
}

data class ImportUiState(
    val active: Boolean = false,
    val processed: Int = 0,
    val total: Int = 0,
)
