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
        )
        store.save(snapshot, commit = true)

        val reloaded = PlaybackStateStore(context).load()
        assertEquals(42L, reloaded.lastMediaId)
        assertEquals(3, reloaded.lastIndex)
        assertEquals(123_456L, reloaded.positionMs)
        assertEquals(1, reloaded.repeatMode)
        assertEquals(0.35f, reloaded.volume, 0.0001f)
        assertTrue(reloaded.playWhenReady)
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
    }
}
