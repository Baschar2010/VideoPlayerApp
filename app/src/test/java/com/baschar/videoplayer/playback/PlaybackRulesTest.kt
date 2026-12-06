package com.baschar.videoplayer.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackRulesTest {

    @Test
    fun repeatModeCyclesAllOneOff() {
        assertEquals(Player.REPEAT_MODE_ONE, PlaybackRules.nextRepeatMode(Player.REPEAT_MODE_ALL))
        assertEquals(Player.REPEAT_MODE_OFF, PlaybackRules.nextRepeatMode(Player.REPEAT_MODE_ONE))
        assertEquals(Player.REPEAT_MODE_ALL, PlaybackRules.nextRepeatMode(Player.REPEAT_MODE_OFF))
    }

    @Test
    fun nextMovesForwardAndWrapsWithRepeatAll() {
        assertEquals(1, PlaybackRules.adjacentIndex(0, 3, true, Player.REPEAT_MODE_ALL))
        assertEquals(2, PlaybackRules.adjacentIndex(1, 3, true, Player.REPEAT_MODE_ALL))
        assertEquals(0, PlaybackRules.adjacentIndex(2, 3, true, Player.REPEAT_MODE_ALL))
    }

    @Test
    fun nextStopsAtEndWithRepeatOff() {
        assertEquals(1, PlaybackRules.adjacentIndex(0, 3, true, Player.REPEAT_MODE_OFF))
        assertNull(PlaybackRules.adjacentIndex(2, 3, true, Player.REPEAT_MODE_OFF))
    }

    @Test
    fun nextWrapsInRepeatOneModeForManualSkip() {
        assertEquals(0, PlaybackRules.adjacentIndex(2, 3, true, Player.REPEAT_MODE_ONE))
    }

    @Test
    fun previousMovesBackAndWrapsAtStartOnlyWithRepeat() {
        assertEquals(1, PlaybackRules.adjacentIndex(2, 3, false, Player.REPEAT_MODE_ALL))
        assertEquals(2, PlaybackRules.adjacentIndex(0, 3, false, Player.REPEAT_MODE_ALL))
        assertEquals(0, PlaybackRules.adjacentIndex(0, 3, false, Player.REPEAT_MODE_OFF))
        assertEquals(2, PlaybackRules.adjacentIndex(0, 3, false, Player.REPEAT_MODE_ONE))
    }

    @Test
    fun adjacentIndexHandlesEmptyAndOutOfRangeInput() {
        assertNull(PlaybackRules.adjacentIndex(0, 0, true, Player.REPEAT_MODE_ALL))
        assertNull(PlaybackRules.adjacentIndex(5, 0, false, Player.REPEAT_MODE_ALL))
        assertEquals(0, PlaybackRules.adjacentIndex(99, 3, true, Player.REPEAT_MODE_ALL))
        assertEquals(1, PlaybackRules.adjacentIndex(-5, 3, true, Player.REPEAT_MODE_ALL))
    }

    @Test
    fun errorSkipFindsNextItemThatHasNotFailed() {
        val failed = setOf("1", "2")
        val ids = listOf("0", "1", "2", "3")
        assertEquals(
            3,
            PlaybackRules.nextPlayableIndex(0, 4, failed) { ids[it] },
        )
        assertEquals(
            0,
            PlaybackRules.nextPlayableIndex(3, 4, failed) { ids[it] },
        )
    }

    @Test
    fun errorSkipStopsWhenEverythingFailed() {
        val ids = listOf("0", "1")
        assertNull(
            PlaybackRules.nextPlayableIndex(0, 2, setOf("0", "1")) { ids[it] },
        )
        assertNull(
            PlaybackRules.nextPlayableIndex(0, 1, setOf("0")) { ids[it] },
        )
        assertNull(
            PlaybackRules.nextPlayableIndex(0, 0, emptySet()) { null },
        )
    }
}
