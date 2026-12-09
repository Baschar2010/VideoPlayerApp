package com.baschar.videoplayer.data

import android.content.Context
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaybackStateStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun emptyStore_returnsSafeDefaults() {
        val snapshot = PlaybackStateStore(context).load()

        assertNull(snapshot.lastMediaId)
        assertEquals(0, snapshot.lastIndex)
        assertEquals(0L, snapshot.positionMs)
        // The product requirement is a default of repeat ALL, not OFF.
        assertEquals(Player.REPEAT_MODE_ALL, snapshot.repeatMode)
        assertEquals(2, PlaybackStateStore.DEFAULT_REPEAT_MODE)
        assertEquals(PlaybackStateStore.DEFAULT_VOLUME, snapshot.volume, 0.0001f)
        assertEquals(PlaybackStateStore.DEFAULT_SPEED, snapshot.speed, 0.0001f)
        assertEquals(false, snapshot.shuffle)
        assertEquals(false, snapshot.playWhenReady)
    }

    @Test
    fun saveAndLoad_roundTripsAndSurvivesNewStoreInstance() {
        val store = PlaybackStateStore(context)
        val snapshot = PlaybackStateStore.Snapshot(
            lastMediaId = 42L,
            lastIndex = 3,
            positionMs = 123_456L,
            repeatMode = 1,
            volume = 0.35f,
            playWhenReady = true,
            speed = 1.5f,
            shuffle = true,
        )
        store.save(snapshot, commit = true)

        val reloaded = PlaybackStateStore(context).load()
        assertEquals(42L, reloaded.lastMediaId)
        assertEquals(3, reloaded.lastIndex)
        assertEquals(123_456L, reloaded.positionMs)
        assertEquals(1, reloaded.repeatMode)
        assertEquals(0.35f, reloaded.volume, 0.0001f)
        assertEquals(1.5f, reloaded.speed, 0.0001f)
        assertTrue(reloaded.shuffle)
        assertTrue(reloaded.playWhenReady)
    }

    @Test
    fun stateOfDifferentPlaylists_isKeptSeparately() {
        val store = PlaybackStateStore(context)
        val first = PlaybackStateStore.Snapshot(
            lastMediaId = 1L,
            lastIndex = 0,
            positionMs = 1_000L,
            repeatMode = 0,
            volume = 0.2f,
            playWhenReady = true,
            speed = 0.75f,
            shuffle = false,
        )
        val second = PlaybackStateStore.Snapshot(
            lastMediaId = 9L,
            lastIndex = 4,
            positionMs = 9_000L,
            repeatMode = 1,
            volume = 0.9f,
            playWhenReady = false,
            speed = 2f,
            shuffle = true,
        )
        store.save(first, commit = true, playlistId = PlaybackStateStore.LEGACY_PLAYLIST_ID)
        store.save(second, commit = true, playlistId = 7L)

        val reloadedFirst = PlaybackStateStore(context).load(PlaybackStateStore.LEGACY_PLAYLIST_ID)
        val reloadedSecond = PlaybackStateStore(context).load(7L)

        assertEquals(1L, reloadedFirst.lastMediaId)
        assertEquals(1_000L, reloadedFirst.positionMs)
        assertEquals(0.2f, reloadedFirst.volume, 0.0001f)
        assertEquals(9L, reloadedSecond.lastMediaId)
        assertEquals(4, reloadedSecond.lastIndex)
        assertEquals(9_000L, reloadedSecond.positionMs)
        assertEquals(2f, reloadedSecond.speed, 0.0001f)
        assertTrue(reloadedSecond.shuffle)
    }

    @Test
    fun activePlaylistId_defaultsToLegacyAndPersists() {
        val store = PlaybackStateStore(context)
        assertEquals(PlaybackStateStore.LEGACY_PLAYLIST_ID, store.activePlaylistId())

        store.saveActivePlaylistId(12L)
        assertEquals(12L, PlaybackStateStore(context).activePlaylistId())

        // Invalid ids must never replace the stored choice.
        store.saveActivePlaylistId(0L)
        store.saveActivePlaylistId(-4L)
        assertEquals(12L, PlaybackStateStore(context).activePlaylistId())
    }

    @Test
    fun loadWithoutExplicitId_usesStoredActivePlaylist() {
        val store = PlaybackStateStore(context)
        store.saveActivePlaylistId(5L)
        store.save(
            PlaybackStateStore.Snapshot(
                lastMediaId = 77L,
                lastIndex = 2,
                positionMs = 5_000L,
                repeatMode = 1,
                volume = 1f,
                playWhenReady = true,
            ),
            commit = true,
            playlistId = 5L,
        )

        val snapshot = PlaybackStateStore(context).load()
        assertEquals(77L, snapshot.lastMediaId)
        assertEquals(2, snapshot.lastIndex)
    }

    @Test
    fun legacyOffDefault_isUpgradedToRepeatAll() {
        // Simulates v1.0.0, which persisted the accidental default OFF without any user choice.
        context.getSharedPreferences("playback_state", Context.MODE_PRIVATE)
            .edit()
            .putInt("repeat_mode", 0)
            .remove("repeat_mode_chosen")
            .commit()

        val snapshot = PlaybackStateStore(context).load()

        assertEquals(Player.REPEAT_MODE_ALL, snapshot.repeatMode)
    }

    @Test
    fun explicitOffChoice_isPreserved() {
        context.getSharedPreferences("playback_state", Context.MODE_PRIVATE)
            .edit()
            .putInt("repeat_mode", 0)
            .putBoolean("repeat_mode_chosen", true)
            .commit()

        val snapshot = PlaybackStateStore(context).load()

        assertEquals(Player.REPEAT_MODE_OFF, snapshot.repeatMode)
    }

    @Test
    fun markRepeatModeChosen_isScopedToPlaylist() {
        val store = PlaybackStateStore(context)
        store.save(
            PlaybackStateStore.Snapshot(
                lastMediaId = null,
                lastIndex = 0,
                positionMs = 0L,
                repeatMode = Player.REPEAT_MODE_OFF,
                volume = 1f,
                playWhenReady = false,
            ),
            commit = true,
            playlistId = 3L,
        )
        store.markRepeatModeChosen(playlistId = 3L)

        // Playlist 3 keeps its explicit OFF, playlist 1 still upgrades the legacy OFF.
        assertEquals(Player.REPEAT_MODE_OFF, store.load(3L).repeatMode)
    }

    @Test
    fun invalidStoredValues_areClamped() {
        val store = PlaybackStateStore(context)
        store.save(
            PlaybackStateStore.Snapshot(
                lastMediaId = -5L,
                lastIndex = -3,
                positionMs = -100L,
                repeatMode = 99,
                volume = 4.2f,
                playWhenReady = false,
                speed = 12f,
                shuffle = false,
            ),
            commit = true,
        )

        val reloaded = store.load()
        assertNull(reloaded.lastMediaId)
        assertEquals(0, reloaded.lastIndex)
        assertEquals(0L, reloaded.positionMs)
        // Out-of-range repeat values fall back to the default (ALL), never to ONE or OFF.
        assertEquals(Player.REPEAT_MODE_ALL, reloaded.repeatMode)
        assertEquals(1f, reloaded.volume, 0.0001f)
        assertEquals(PlaybackStateStore.MAX_SPEED, reloaded.speed, 0.0001f)
    }
}
