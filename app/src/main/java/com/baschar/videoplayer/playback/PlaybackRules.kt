package com.baschar.videoplayer.playback

import androidx.media3.common.Player

/**
 * Pure navigation/repeat rules, free of Android player instances, so the endless-playlist
 * behaviour can be unit tested deterministically.
 */
object PlaybackRules {

    /** Cycles ALL -> ONE -> OFF -> ALL, matching the button in the UI and notification. */
    fun nextRepeatMode(current: Int): Int = when (current) {
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
        else -> Player.REPEAT_MODE_ALL
    }

    /**
     * Target index for a manual skip.
     *
     * @return null if the player should not move (end of playlist with repeat OFF).
     */
    fun adjacentIndex(
        current: Int,
        count: Int,
        forward: Boolean,
        repeatMode: Int,
    ): Int? {
        if (count <= 0) return null
        val safeCurrent = current.coerceIn(0, count - 1)
        return if (forward) {
            when {
                safeCurrent < count - 1 -> safeCurrent + 1
                repeatMode != Player.REPEAT_MODE_OFF -> 0
                else -> null
            }
        } else {
            when {
                safeCurrent > 0 -> safeCurrent - 1
                // "Previous" at the first item restarts that item instead of doing nothing.
                repeatMode != Player.REPEAT_MODE_OFF -> count - 1
                else -> 0
            }
        }
    }

    /**
     * Per-video repeat decision after one play has just completed.
     *
     * @param configuredPlayCount 0 = repeat forever, 1 = play once, n = play n times.
     * @param completedPlays how often this video has already completed in this session.
     * @return true when the player should restart the same video instead of moving on.
     */
    fun shouldRepeatVideo(configuredPlayCount: Int, completedPlays: Int): Boolean {
        if (configuredPlayCount == 0) return true
        if (configuredPlayCount <= 1) return false
        return completedPlays < configuredPlayCount
    }

    /**
     * The next item after a playback error. Already-failed items are skipped so a playlist with
     * one damaged file keeps playing; if everything failed, null is returned and playback pauses.
     */
    fun nextPlayableIndex(
        current: Int,
        count: Int,
        failedMediaIds: Set<String>,
        mediaIdAt: (Int) -> String?,
    ): Int? {
        if (count <= 1 || failedMediaIds.size >= count) return null
        var candidate = (current + 1) % count
        var checked = 0
        while (checked < count && mediaIdAt(candidate) in failedMediaIds) {
            candidate = (candidate + 1) % count
            checked++
        }
        return if (checked >= count) null else candidate
    }
}
