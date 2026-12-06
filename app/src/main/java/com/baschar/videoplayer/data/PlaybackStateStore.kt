package com.baschar.videoplayer.data

import android.content.Context
import androidx.core.content.edit

/**
 * Small, fast, durable store for the last playback session. Room is the source of truth for the
 * playlist itself; this store keeps the ephemeral player state so a cold start can resume.
 */
class PlaybackStateStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun load(): Snapshot = Snapshot(
        lastMediaId = preferences.getLong(KEY_LAST_MEDIA_ID, NO_MEDIA_ID)
            .takeIf { it > 0L },
        lastIndex = preferences.getInt(KEY_LAST_INDEX, 0).coerceAtLeast(0),
        positionMs = preferences.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L),
        repeatMode = preferences.getInt(KEY_REPEAT_MODE, DEFAULT_REPEAT_MODE)
            .takeIf { it in 0..2 } ?: DEFAULT_REPEAT_MODE,
        volume = preferences.getFloat(KEY_VOLUME, DEFAULT_VOLUME).coerceIn(0f, 1f),
        playWhenReady = preferences.getBoolean(KEY_PLAY_WHEN_READY, false),
    )

    fun save(snapshot: Snapshot, commit: Boolean = false) {
        preferences.edit(commit = commit) {
            putLong(KEY_LAST_MEDIA_ID, snapshot.lastMediaId ?: NO_MEDIA_ID)
            putInt(KEY_LAST_INDEX, snapshot.lastIndex.coerceAtLeast(0))
            putLong(KEY_POSITION_MS, snapshot.positionMs.coerceAtLeast(0L))
            putInt(
                KEY_REPEAT_MODE,
                snapshot.repeatMode.takeIf { it in 0..2 } ?: DEFAULT_REPEAT_MODE,
            )
            putFloat(KEY_VOLUME, snapshot.volume.coerceIn(0f, 1f))
            putBoolean(KEY_PLAY_WHEN_READY, snapshot.playWhenReady)
        }
    }

    data class Snapshot(
        val lastMediaId: Long?,
        val lastIndex: Int,
        val positionMs: Long,
        val repeatMode: Int,
        val volume: Float,
        val playWhenReady: Boolean,
    ) {
        companion object {
            fun empty(): Snapshot = Snapshot(
                lastMediaId = null,
                lastIndex = 0,
                positionMs = 0L,
                repeatMode = DEFAULT_REPEAT_MODE,
                volume = DEFAULT_VOLUME,
                playWhenReady = false,
            )
        }
    }

    companion object {
        private const val PREFERENCES_NAME = "playback_state"
        private const val KEY_LAST_MEDIA_ID = "last_media_id"
        private const val KEY_LAST_INDEX = "last_index"
        private const val KEY_POSITION_MS = "position_ms"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_VOLUME = "volume"
        private const val KEY_PLAY_WHEN_READY = "play_when_ready"

        private const val NO_MEDIA_ID = -1L

        /** Matches Player.REPEAT_MODE_ALL. Stored as an Int to keep the data layer framework-free. */
        const val DEFAULT_REPEAT_MODE = 0
        const val DEFAULT_VOLUME = 1f
    }
}
