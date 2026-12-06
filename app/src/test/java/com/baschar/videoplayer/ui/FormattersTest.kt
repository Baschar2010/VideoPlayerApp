package com.baschar.videoplayer.ui

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun formatsDurations() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:00", formatDuration(-5))
        assertEquals("0:05", formatDuration(5_000))
        assertEquals("1:05", formatDuration(65_000))
        assertEquals("59:59", formatDuration(3_599_000))
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("2:03:04", formatDuration(7_384_000))
    }

    @Test
    fun formatsPlaylistDuration() {
        assertEquals("0 Min.", formatPlaylistDuration(0))
        assertEquals("< 1 Min.", formatPlaylistDuration(30_000))
        assertEquals("5 Min.", formatPlaylistDuration(5 * 60_000L))
        assertEquals("1 Std.", formatPlaylistDuration(60 * 60_000L))
        assertEquals("1 Std. 30 Min.", formatPlaylistDuration(90 * 60_000L))
    }

    @Test
    fun labelsRepeatModes() {
        assertEquals("Alle", repeatModeLabel(Player.REPEAT_MODE_ALL))
        assertEquals("Eins", repeatModeLabel(Player.REPEAT_MODE_ONE))
        assertEquals("Aus", repeatModeLabel(Player.REPEAT_MODE_OFF))
    }

    @Test
    fun removesChecksumLineFromDisplayedNotes() {
        val notes = """
            Neue Funktionen
            SHA256: 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
            Fehlerbehebungen
        """.trimIndent()
        val displayed = displayNotes(notes)
        assertEquals("Neue Funktionen\nFehlerbehebungen", displayed)
    }

    @Test
    fun showsFallbackWhenNotesAreEmptyOrOnlyChecksum() {
        assertEquals(
            "Dieses Release enthält keine weiteren Änderungshinweise.",
            displayNotes(""),
        )
        assertEquals(
            "Dieses Release enthält keine weiteren Änderungshinweise.",
            displayNotes("SHA256: 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"),
        )
    }
}
