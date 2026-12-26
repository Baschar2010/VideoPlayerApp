package com.baschar.videoplayer.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Real Room/SQLite tests running on the JVM via Robolectric. They verify playlist CRUD, ordering,
 * duplicates across playlists, per-video repeat counts and error flags without touching a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaylistRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: PlaylistRepository
    private var defaultPlaylistId: Long = 0L

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PlaylistRepository(
            context,
            database,
            database.playlistDao(),
            database.videoDao(),
        )
        defaultPlaylistId = repository.ensureActivePlaylist(null)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ensureActivePlaylist_createsDefaultPlaylistAndKeepsExistingChoice() = runTest {
        val playlists = repository.playlistsSnapshot()
        assertEquals(1, playlists.size)
        assertEquals(AppDatabase.DEFAULT_PLAYLIST_NAME, playlists.single().name)
        assertEquals(defaultPlaylistId, playlists.single().id)

        val chosen = repository.ensureActivePlaylist(defaultPlaylistId)
        assertEquals(defaultPlaylistId, chosen)
        assertEquals(1, repository.playlistsSnapshot().size)
    }

    @Test
    fun addUris_persistsTitleDurationAndStableOrder() = runTest {
        val result = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/video_one.mp4"),
                Uri.parse("content://test/video_two.mp4"),
                Uri.parse("content://test/video_three.mp4"),
            ),
        )

        assertEquals(3, result.added)
        assertEquals(0, result.duplicates)
        assertEquals(0, result.failed)
        assertEquals(3, result.addedItems.size)

        val items = repository.snapshot(defaultPlaylistId)
        assertEquals(
            listOf("video_one.mp4", "video_two.mp4", "video_three.mp4"),
            items.map { it.title },
        )
        assertEquals(listOf(1024L, 2048L, 3072L), items.map { it.sortOrder })
        assertEquals(3, repository.count(defaultPlaylistId))
        assertTrue(items.all { it.playlistId == defaultPlaylistId })
    }

    @Test
    fun addUris_ignoresDuplicatesInTheSamePlaylist() = runTest {
        val uri = Uri.parse("content://test/same.mp4")
        val first = repository.addUris(defaultPlaylistId, listOf(uri))
        val second = repository.addUris(defaultPlaylistId, listOf(uri))

        assertEquals(1, first.added)
        assertEquals(0, second.added)
        assertEquals(1, second.duplicates)
        assertEquals(1, repository.count(defaultPlaylistId))
    }

    @Test
    fun addUris_deduplicatesWithinOneSelection() = runTest {
        val uri = Uri.parse("content://test/same.mp4")
        val result = repository.addUris(defaultPlaylistId, listOf(uri, uri, uri))

        assertEquals(1, result.added)
        assertEquals(1, repository.count(defaultPlaylistId))
    }

    @Test
    fun addUris_appendsNewSelectionAndKeepsExistingItemsInOrder() = runTest {
        val first = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )
        val existingIds = first.addedItems.map { it.id }

        // Second multi-selection: one duplicate plus two new videos, deliberately out of name order.
        val second = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/b.mp4"),
                Uri.parse("content://test/d.mp4"),
                Uri.parse("content://test/c.mp4"),
            ),
        )

        assertEquals(2, second.added)
        assertEquals(1, second.duplicates)
        assertEquals(0, second.failed)

        val items = repository.snapshot(defaultPlaylistId)
        // Existing entries stay first, in their original order, and are not overwritten.
        assertEquals(listOf("a.mp4", "b.mp4", "d.mp4", "c.mp4"), items.map { it.title })
        assertEquals(existingIds, items.take(2).map { it.id })
        // New entries follow the order of the selection.
        assertEquals(listOf(1024L, 2048L, 3072L, 4096L), items.map { it.sortOrder })
    }

    @Test
    fun sameUri_canExistInDifferentPlaylistsButNotTwiceInOne() = runTest {
        val other = repository.createPlaylist("Zweite Playlist")
        assertNotNull(other)
        val uri = Uri.parse("content://test/shared.mp4")

        assertEquals(1, repository.addUris(defaultPlaylistId, listOf(uri)).added)
        assertEquals(1, repository.addUris(other!!.id, listOf(uri)).added)
        assertEquals(0, repository.addUris(other.id, listOf(uri)).added)

        assertEquals(1, repository.count(defaultPlaylistId))
        assertEquals(1, repository.count(other.id))
    }

    @Test
    fun favorites_playlist_isDedicatedAndRemovesOnlyItsReference() = runTest {
        val uri = Uri.parse("content://test/favorite.mp4")
        assertEquals(1, repository.addUris(defaultPlaylistId, listOf(uri)).added)

        val favorites = repository.ensureFavoritesPlaylist()
        assertEquals(PlaylistRepository.FAVORITES_PLAYLIST_NAME, favorites.name)
        assertEquals(1, repository.addUris(favorites.id, listOf(uri)).added)
        assertEquals(1, repository.count(favorites.id))

        repository.removeUriFromPlaylist(favorites.id, uri.toString())

        assertEquals(0, repository.count(favorites.id))
        assertEquals(1, repository.count(defaultPlaylistId))
        assertEquals(listOf("favorite.mp4"), repository.snapshot(defaultPlaylistId).map { it.title })
    }

    @Test
    fun move_reordersItemsAndNormalizesSortOrder() = runTest {
        repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
                Uri.parse("content://test/c.mp4"),
            ),
        )

        val moved = repository.move(defaultPlaylistId, 0, 2)
        assertNotNull(moved)
        assertEquals(listOf("b.mp4", "c.mp4", "a.mp4"), moved!!.map { it.title })
        assertEquals(listOf(0L, 1024L, 2048L), moved.map { it.sortOrder })

        val persisted = repository.snapshot(defaultPlaylistId)
        assertEquals(listOf("b.mp4", "c.mp4", "a.mp4"), persisted.map { it.title })
    }

    @Test
    fun move_rejectsInvalidIndicesWithoutChangingOrder() = runTest {
        repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )

        assertNull(repository.move(defaultPlaylistId, 0, 9))
        assertNull(repository.move(defaultPlaylistId, 0, 0))
        assertEquals(
            listOf("a.mp4", "b.mp4"),
            repository.snapshot(defaultPlaylistId).map { it.title },
        )
    }

    @Test
    fun move_isScopedToTheGivenPlaylist() = runTest {
        val other = repository.createPlaylist("Andere")
        assertNotNull(other)
        repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )
        repository.addUris(
            other!!.id,
            listOf(
                Uri.parse("content://test/x.mp4"),
                Uri.parse("content://test/y.mp4"),
            ),
        )

        val moved = repository.move(other.id, 1, 0)
        assertEquals(listOf("y.mp4", "x.mp4"), moved!!.map { it.title })
        assertEquals(
            listOf("a.mp4", "b.mp4"),
            repository.snapshot(defaultPlaylistId).map { it.title },
        )
    }

    @Test
    fun moveVideoToPlaylist_appendsAndRejectsDuplicates() = runTest {
        val other = repository.createPlaylist("Ziel")
        assertNotNull(other)
        val targetId = other!!.id
        repository.addUris(
            targetId,
            listOf(Uri.parse("content://test/existing.mp4")),
        )
        val source = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/move-me.mp4"),
                Uri.parse("content://test/stay.mp4"),
            ),
        )
        val moveId = source.addedItems.first().id

        val result = repository.moveVideoToPlaylist(moveId, targetId)
        assertTrue(result.success)
        assertEquals(
            listOf("existing.mp4", "move-me.mp4"),
            repository.snapshot(targetId).map { it.title },
        )
        assertEquals(listOf("stay.mp4"), repository.snapshot(defaultPlaylistId).map { it.title })

        // Moving a video into the playlist it already belongs to is refused.
        val duplicate = repository.moveVideoToPlaylist(
            repository.snapshot(defaultPlaylistId).single().id,
            defaultPlaylistId,
        )
        assertFalse(duplicate.success)
    }

    @Test
    fun removeAndClear_affectOnlyTheGivenPlaylist() = runTest {
        val other = repository.createPlaylist("Bleibt")
        assertNotNull(other)
        repository.addUris(other!!.id, listOf(Uri.parse("content://test/keep.mp4")))
        val result = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )
        val firstId = result.addedItems.first().id

        repository.remove(firstId)
        assertEquals(listOf("b.mp4"), repository.snapshot(defaultPlaylistId).map { it.title })

        repository.clear(defaultPlaylistId)
        assertTrue(repository.snapshot(defaultPlaylistId).isEmpty())
        assertEquals(1, repository.count(other.id))
    }

    @Test
    fun createRenameDelete_playlistKeepsDataIsolated() = runTest {
        val created = repository.createPlaylist("  Neue   Liste  ")
        assertNotNull(created)
        assertEquals("Neue Liste", created!!.name)
        assertEquals(2, repository.playlistsSnapshot().size)

        assertTrue(repository.renamePlaylist(created.id, "Umbenannt"))
        assertEquals(
            "Umbenannt",
            repository.playlistsSnapshot().single { it.id == created.id }.name,
        )

        repository.addUris(created.id, listOf(Uri.parse("content://test/x.mp4")))
        val deleted = repository.deletePlaylist(created.id)
        assertTrue(deleted.deleted)
        assertEquals(defaultPlaylistId, deleted.nextPlaylistId)
        assertEquals(1, repository.playlistsSnapshot().size)
        assertEquals(0, repository.count(created.id))
        // Deleting a playlist never touches the remaining playlist's entries.
        assertEquals(0, repository.count(defaultPlaylistId))
    }

    @Test
    fun deletePlaylist_refusesToRemoveTheLastOne() = runTest {
        val result = repository.deletePlaylist(defaultPlaylistId)
        assertFalse(result.deleted)
        assertNotNull(result.reason)
        assertEquals(1, repository.playlistsSnapshot().size)
    }

    @Test
    fun createPlaylist_rejectsBlankNames() = runTest {
        assertNull(repository.createPlaylist("   "))
        assertNull(repository.createPlaylist(""))
        assertEquals(1, repository.playlistsSnapshot().size)
    }

    @Test
    fun playCount_defaultsToOnceAndCanBeChangedWithinBounds() = runTest {
        val added = repository.addUris(
            defaultPlaylistId,
            listOf(Uri.parse("content://test/repeat.mp4")),
        )
        val id = added.addedItems.single().id
        assertEquals(1, repository.getById(id)?.playCount)

        repository.setPlayCount(id, 5)
        assertEquals(5, repository.getById(id)?.playCount)

        repository.setPlayCount(id, 0)
        assertEquals(0, repository.getById(id)?.playCount)

        // Negative values and values above 10 are clamped instead of corrupting the row.
        repository.setPlayCount(id, -3)
        assertEquals(PlaylistRepository.MIN_PLAY_COUNT, repository.getById(id)?.playCount)

        repository.setPlayCount(id, 42)
        assertEquals(PlaylistRepository.MAX_PLAY_COUNT, repository.getById(id)?.playCount)
    }

    @Test
    fun playCount_isStoredPerVideoAndSurvivesReordering() = runTest {
        val added = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/one.mp4"),
                Uri.parse("content://test/two.mp4"),
            ),
        )
        val firstId = added.addedItems.first().id
        val secondId = added.addedItems.last().id

        repository.setPlayCount(firstId, 3)
        repository.setPlayCount(secondId, 0)
        repository.move(defaultPlaylistId, 0, 1)

        val byId = repository.snapshot(defaultPlaylistId).associateBy { it.id }
        assertEquals(3, byId[firstId]?.playCount)
        assertEquals(0, byId[secondId]?.playCount)
    }

    @Test
    fun playbackPosition_isStoredIndividually() = runTest {
        val added = repository.addUris(
            defaultPlaylistId,
            listOf(
                Uri.parse("content://test/one.mp4"),
                Uri.parse("content://test/two.mp4"),
            ),
        )
        val firstId = added.addedItems.first().id
        repository.setPosition(firstId, 42_000L)

        val items = repository.snapshot(defaultPlaylistId).associateBy { it.id }
        assertEquals(42_000L, items[firstId]?.positionMs)
        assertEquals(0L, items[added.addedItems.last().id]?.positionMs)

        // Negative values are clamped so resume logic can never seek below zero.
        repository.setPosition(firstId, -5L)
        assertEquals(0L, repository.getById(firstId)?.positionMs)
    }

    @Test
    fun errorFlags_canBeSetAndCleared() = runTest {
        val result = repository.addUris(
            defaultPlaylistId,
            listOf(Uri.parse("content://test/broken.mp4")),
        )
        val id = result.addedItems.first().id

        repository.setError(id, "Datei nicht lesbar")
        assertEquals("Datei nicht lesbar", repository.snapshot(defaultPlaylistId).single().lastError)

        repository.clearError(id)
        assertNull(repository.snapshot(defaultPlaylistId).single().lastError)

        repository.setError(id, "fehlt", missing = true)
        assertTrue(repository.snapshot(defaultPlaylistId).single().missing)
    }

    @Test
    fun duplicateUri_isRejectedByUniqueIndexAtDatabaseLevel() = runTest {
        val dao = database.videoDao()
        val entity = VideoEntity(
            playlistId = defaultPlaylistId,
            uri = "content://test/unique.mp4",
            title = "unique.mp4",
            durationMs = 0,
            sortOrder = 1,
            addedAt = 0,
        )
        assertTrue(dao.insert(entity) > 0)
        // Same playlist is unique, but the same URI in another playlist is allowed.
        assertEquals(-1L, dao.insert(entity.copy(sortOrder = 2)))
        val other = repository.createPlaylist("Other")
        assertNotNull(other)
        assertTrue(dao.insert(entity.copy(playlistId = other!!.id, sortOrder = 1)) > 0)
        assertEquals(1, repository.count(defaultPlaylistId))
    }
}
