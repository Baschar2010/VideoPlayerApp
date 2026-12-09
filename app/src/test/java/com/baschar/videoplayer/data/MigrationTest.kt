package com.baschar.videoplayer.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Migration test with a real version-1 SQLite file (as shipped in 1.0.x), not a hand-built Room
 * schema. It proves that existing rows keep their ids, order, titles and error flags and that the
 * new columns receive safe defaults.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databaseName = "migration-1-to-2.db"
    private lateinit var database: AppDatabase

    @Before
    fun createVersionOneDatabase() {
        context.deleteDatabase(databaseName)
        val file: File = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()

        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        legacy.execSQL(
            "CREATE TABLE IF NOT EXISTS `videos` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`uri` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`durationMs` INTEGER NOT NULL, " +
                "`sortOrder` INTEGER NOT NULL, " +
                "`addedAt` INTEGER NOT NULL, " +
                "`lastError` TEXT)",
        )
        legacy.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_videos_uri` ON `videos` (`uri`)",
        )
        legacy.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_videos_sortOrder` ON `videos` (`sortOrder`)",
        )
        legacy.execSQL(
            "CREATE TABLE IF NOT EXISTS room_master_table " +
                "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
        )
        legacy.execSQL(
            "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                "VALUES (42, '48211fbbe04ea5a3ea936ef8e47b0b6f')",
        )

        legacy.execSQL(
            "INSERT INTO `videos` " +
                "(`id`, `uri`, `title`, `durationMs`, `sortOrder`, `addedAt`, `lastError`) " +
                "VALUES (3, 'content://media/external/video/media/3', 'Erstes Video', " +
                "120000, 1024, 1600000000000, NULL)",
        )
        legacy.execSQL(
            "INSERT INTO `videos` " +
                "(`id`, `uri`, `title`, `durationMs`, `sortOrder`, `addedAt`, `lastError`) " +
                "VALUES (8, 'content://media/external/video/media/8', 'Zweites Video', " +
                "0, 2048, 1600000001000, 'Alte Fehlermeldung')",
        )
        legacy.version = 1
        legacy.close()

        database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migration_createsDefaultPlaylistAndPreservesAllVideos() = runTest {
        val playlists = database.playlistDao().getAll()
        assertEquals(1, playlists.size)
        assertEquals(AppDatabase.DEFAULT_PLAYLIST_ID, playlists.single().id)
        assertEquals(AppDatabase.DEFAULT_PLAYLIST_NAME, playlists.single().name)

        val videos = database.videoDao().getAllForPlaylist(AppDatabase.DEFAULT_PLAYLIST_ID)
        assertEquals(listOf(3L, 8L), videos.map { it.id })
        assertEquals(listOf(1024L, 2048L), videos.map { it.sortOrder })
        assertEquals(listOf("Erstes Video", "Zweites Video"), videos.map { it.title })
        assertEquals(listOf(120_000L, 0L), videos.map { it.durationMs })
        assertEquals(listOf(1_600_000_000_000L, 1_600_000_001_000L), videos.map { it.addedAt })
        assertNull(videos[0].lastError)
        assertEquals("Alte Fehlermeldung", videos[1].lastError)

        // New columns must have safe defaults for migrated rows.
        assertEquals(listOf(1, 1), videos.map { it.playCount })
        assertEquals(listOf(0L, 0L), videos.map { it.positionMs })
        assertEquals(listOf(0L, 0L), videos.map { it.sizeBytes })
        assertEquals(listOf(false, false), videos.map { it.missing })
        assertEquals(listOf(1L), videos.map { it.playlistId }.distinct())
    }

    @Test
    fun migration_keepsUniqueUriPerPlaylistAndNewColumnsAreWritable() = runTest {
        val dao = database.videoDao()
        val migrated = dao.getById(3L)
        assertEquals(1, migrated?.playCount)

        // The migrated row can be edited like any other row.
        dao.updatePlayCount(3L, 4)
        assertEquals(4, dao.getById(3L)?.playCount)

        // The old global unique index is gone; uniqueness now applies per playlist.
        val secondPlaylistId = database.playlistDao().insert(
            PlaylistEntity(name = "Zweite", createdAt = 0, sortOrder = 2048),
        )
        dao.insert(
            VideoEntity(
                playlistId = secondPlaylistId,
                uri = "content://media/external/video/media/3",
                title = "Erstes Video",
                durationMs = 120_000,
                sortOrder = 1024,
                addedAt = 0,
            ),
        )
        assertEquals(2, dao.countForPlaylist(AppDatabase.DEFAULT_PLAYLIST_ID))
        assertEquals(1, dao.countForPlaylist(secondPlaylistId))

        // Same URI twice in one playlist is still rejected by the composite index.
        val duplicate = dao.insert(
            VideoEntity(
                playlistId = AppDatabase.DEFAULT_PLAYLIST_ID,
                uri = "content://media/external/video/media/3",
                title = "Doppelt",
                durationMs = 0,
                sortOrder = 4096,
                addedAt = 0,
            ),
        )
        assertEquals(-1L, duplicate)
        assertEquals(2, dao.getAllForPlaylist(AppDatabase.DEFAULT_PLAYLIST_ID).size)
    }
}
