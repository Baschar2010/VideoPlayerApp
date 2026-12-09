package com.baschar.videoplayer.data

import android.content.Context
import androidx.core.content.edit

/**
 * Small, fast, durable store for the last playback session. Room is the source of truth for the
 * playlist itself; this store keeps the ephemeral player state so a cold start can resume.
 *
 * State is stored per playlist. Playlist 1 keeps the original unsuffixed keys so playlists and
 * settings from versions 1.0.x continue to resume without migration loss.
 */
class PlaybackStateStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    /** The playlist that was active when the app was last closed. */
    fun activePlaylistId(): Long =
        preferences.getLong(KEY_ACTIVE_PLAYLIST_ID, LEGACY_PLAYLIST_ID)
            .takeIf { it > 0L }
            ?: LEGACY_PLAYLIST_ID

    fun saveActivePlaylistId(playlistId: Long) {
        if (playlistId <= 0L) return
        preferences.edit { putLong(KEY_ACTIVE_PLAYLIST_ID, playlistId) }
    }

    fun load(playlistId: Long = activePlaylistId()): Snapshot {
        val prefix = keyPrefix(playlistId)
        return Snapshot(
            lastMediaId = preferences.getLong("${prefix}last_media_id", NO_MEDIA_ID)
                .takeIf { it > 0L },
            lastIndex = preferences.getInt("${prefix}last_index", 0).coerceAtLeast(0),
            positionMs = preferences.getLong("${prefix}position_ms", 0L).coerceAtLeast(0L),
            repeatMode = resolveRepeatMode(prefix),
            volume = preferences.getFloat("${prefix}volume", DEFAULT_VOLUME).coerceIn(0f, 1f),
            playWhenReady = preferences.getBoolean("${prefix}play_when_ready", false),
            speed = preferences.getFloat("${prefix}speed", DEFAULT_SPEED)
                .coerceIn(MIN_SPEED, MAX_SPEED),
            shuffle = preferences.getBoolean("${prefix}shuffle", false),
        )
    }

    /**
     * Version 1.0.0 shipped with an accidental default of OFF and persisted that value. Because a
     * stored OFF could either be that bug or a deliberate user choice, we only treat OFF as the
     * old default until the user actively changes the repeat mode (see [markRepeatModeChosen]).
     * Any other valid stored value is always honoured. The same rule applies to playlist 1 only;
     * other playlists did not exist before this version.
     */
    private fun resolveRepeatMode(prefix: String): Int {
        val stored = preferences.getInt("${prefix}repeat_mode", DEFAULT_REPEAT_MODE)
        val chosenByUser = preferences.getBoolean("${prefix}repeat_mode_chosen", false)
        return when {
            stored !in 0..2 -> DEFAULT_REPEAT_MODE
            !chosenByUser && stored == REPEAT_MODE_OFF -> DEFAULT_REPEAT_MODE
            else -> stored
        }
    }

    /** Records that the current repeat mode is an explicit user choice, not a legacy default. */
    fun markRepeatModeChosen(playlistId: Long = activePlaylistId()) {
        preferences.edit { putBoolean("${keyPrefix(playlistId)}repeat_mode_chosen", true) }
    }

    fun save(
        snapshot: Snapshot,
        commit: Boolean = false,
        playlistId: Long = activePlaylistId(),
    ) {
        val prefix = keyPrefix(playlistId)
        preferences.edit(commit = commit) {
            putLong("${prefix}last_media_id", snapshot.lastMediaId ?: NO_MEDIA_ID)
            putInt("${prefix}last_index", snapshot.lastIndex.coerceAtLeast(0))
            putLong("${prefix}position_ms", snapshot.positionMs.coerceAtLeast(0L))
            putInt(
                "${prefix}repeat_mode",
                snapshot.repeatMode.takeIf { it in 0..2 } ?: DEFAULT_REPEAT_MODE,
            )
            putFloat("${prefix}volume", snapshot.volume.coerceIn(0f, 1f))
            putBoolean("${prefix}play_when_ready", snapshot.playWhenReady)
            putFloat("${prefix}speed", snapshot.speed.coerceIn(MIN_SPEED, MAX_SPEED))
            putBoolean("${prefix}shuffle", snapshot.shuffle)
        }
    }

    /**
     * Playlist 1 uses the historical key names; every other playlist gets its own suffix. This
     * keeps settings written by 1.0.x readable and avoids a second migration store.
     */
    private fun keyPrefix(playlistId: Long): String =
        if (playlistId == LEGACY_PLAYLIST_ID) "" else "playlist_$playlistId."

    data class Snapshot(
        val lastMediaId: Long?,
        val lastIndex: Int,
        val positionMs: Long,
        val repeatMode: Int,
        val volume: Float,
        val playWhenReady: Boolean,
        val speed: Float = DEFAULT_SPEED,
        val shuffle: Boolean = false,
    ) {
        companion object {
            fun empty(): Snapshot = Snapshot(
                lastMediaId = null,
                lastIndex = 0,
                positionMs = 0L,
                repeatMode = DEFAULT_REPEAT_MODE,
                volume = DEFAULT_VOLUME,
                playWhenReady = false,
                speed = DEFAULT_SPEED,
                shuffle = false,
            )
        }
    }

    companion object {
        private const val PREFERENCES_NAME = "playback_state"
        private const val KEY_ACTIVE_PLAYLIST_ID = "active_playlist_id"
        private const val NO_MEDIA_ID = -1L

        /** Matches Player.REPEAT_MODE_OFF. */
        private const val REPEAT_MODE_OFF = 0

        /** Matches Player.REPEAT_MODE_ALL. Stored as an Int to keep the data layer framework-free. */
        const val DEFAULT_REPEAT_MODE = 2
        const val DEFAULT_VOLUME = 1f
        const val DEFAULT_SPEED = 1f
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2f

        /** Playlist id that existed implicitly before version 1.1.0. */
        const val LEGACY_PLAYLIST_ID = 1L
    }
}
