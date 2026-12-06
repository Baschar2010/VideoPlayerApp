package com.baschar.videoplayer.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Real Room/SQLite tests running on the JVM via Robolectric. They verify ordering, duplicate
 * handling, reordering and error flags without touching a real device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaylistRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: PlaylistRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PlaylistRepository(context, database, database.videoDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun addUris_persistsTitleDurationAndStableOrder() = runTest {
        val result = repository.addUris(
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

        val items = repository.snapshot()
        assertEquals(
            listOf("video_one.mp4", "video_two.mp4", "video_three.mp4"),
            items.map { it.title },
        )
        assertEquals(listOf(1024L, 2048L, 3072L), items.map { it.sortOrder })
        assertEquals(3, repository.count())
    }

    @Test
    fun addUris_ignoresDuplicatesAcrossCalls() = runTest {
        val uri = Uri.parse("content://test/same.mp4")
        val first = repository.addUris(listOf(uri))
        val second = repository.addUris(listOf(uri))

        assertEquals(1, first.added)
        assertEquals(0, second.added)
        assertEquals(1, second.duplicates)
        assertEquals(1, repository.count())
    }

    @Test
    fun addUris_deduplicatesWithinOneSelection() = runTest {
        val uri = Uri.parse("content://test/same.mp4")
        val result = repository.addUris(listOf(uri, uri, uri))

        assertEquals(1, result.added)
        assertEquals(1, repository.count())
    }

    @Test
    fun addUris_appendsNewSelectionAndKeepsExistingItemsInOrder() = runTest {
        val first = repository.addUris(
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )
        val existingIds = first.addedItems.map { it.id }

        // Second multi-selection: one duplicate plus two new videos, deliberately out of name order.
        val second = repository.addUris(
            listOf(
                Uri.parse("content://test/b.mp4"),
                Uri.parse("content://test/d.mp4"),
                Uri.parse("content://test/c.mp4"),
            ),
        )

        assertEquals(2, second.added)
        assertEquals(1, second.duplicates)
        assertEquals(0, second.failed)

        val items = repository.snapshot()
        // Existing entries stay first, in their original order, and are not overwritten.
        assertEquals(listOf("a.mp4", "b.mp4", "d.mp4", "c.mp4"), items.map { it.title })
        assertEquals(existingIds, items.take(2).map { it.id })
        // New entries follow the order of the selection.
        assertEquals(listOf(1024L, 2048L, 3072L, 4096L), items.map { it.sortOrder })
    }

    @Test
    fun move_reordersItemsAndNormalizesSortOrder() = runTest {
        repository.addUris(
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
                Uri.parse("content://test/c.mp4"),
            ),
        )

        val moved = repository.move(0, 2)
        assertNotNull(moved)
        assertEquals(listOf("b.mp4", "c.mp4", "a.mp4"), moved!!.map { it.title })
        assertEquals(listOf(0L, 1024L, 2048L), moved.map { it.sortOrder })

        val persisted = repository.snapshot()
        assertEquals(listOf("b.mp4", "c.mp4", "a.mp4"), persisted.map { it.title })
    }

    @Test
    fun move_rejectsInvalidIndicesWithoutChangingOrder() = runTest {
        repository.addUris(
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )

        assertNull(repository.move(0, 9))
        assertNull(repository.move(0, 0))
        assertEquals(listOf("a.mp4", "b.mp4"), repository.snapshot().map { it.title })
    }

    @Test
    fun removeAndClear_affectOnlyThePlaylist() = runTest {
        val result = repository.addUris(
            listOf(
                Uri.parse("content://test/a.mp4"),
                Uri.parse("content://test/b.mp4"),
            ),
        )
        val firstId = result.addedItems.first().id

        repository.remove(firstId)
        assertEquals(listOf("b.mp4"), repository.snapshot().map { it.title })

        repository.clear()
        assertTrue(repository.snapshot().isEmpty())
    }

    @Test
    fun errorFlags_canBeSetAndCleared() = runTest {
        val result = repository.addUris(listOf(Uri.parse("content://test/broken.mp4")))
        val id = result.addedItems.first().id

        repository.setError(id, "Datei nicht lesbar")
        assertEquals("Datei nicht lesbar", repository.snapshot().single().lastError)

        repository.clearError(id)
        assertNull(repository.snapshot().single().lastError)
    }

    @Test
    fun duplicateUri_isRejectedByUniqueIndexAtDatabaseLevel() = runTest {
        val dao = database.videoDao()
        val entity = VideoEntity(
            uri = "content://test/unique.mp4",
            title = "unique.mp4",
            durationMs = 0,
            sortOrder = 1,
            addedAt = 0,
        )
        assertTrue(dao.insert(entity) > 0)
        assertEquals(-1L, dao.insert(entity.copy(sortOrder = 2)))
        assertEquals(1, dao.count())
    }
}
