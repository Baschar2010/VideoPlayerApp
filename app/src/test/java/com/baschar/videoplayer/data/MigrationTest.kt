package com.baschar.videoplayer.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Migration tests with real SQLite files (as shipped). Proves existing rows keep ids, order,
 * titles, metadata and error flags and that new columns receive safe defaults.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databaseName = "migration-test.db"
    private var database: AppDatabase? = null

    @Before
    fun clean() {
        database?.close()
        context.deleteDatabase(databaseName)
    }

    @After
    fun tearDown() {
        database?.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrate1To2_preservesLegacyPlaylistAndVideoRows() = runTest {
        createVersionOneDatabase()

        database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val playlists = database!!.playlistDao().getAll()
        assertEquals(1, playlists.size)
        assertEquals(AppDatabase.DEFAULT_PLAYLIST_ID, playlists.first().id)
        assertEquals(AppDatabase.DEFAULT_PLAYLIST_NAME, playlists.first().name)

        val videos = database!!.videoDao().getAllForPlaylist(AppDatabase.DEFAULT_PLAYLIST_ID)
        assertEquals(2, videos.size)

        val first = videos.first { it.id == 7L }
        assertEquals(AppDatabase.DEFAULT_PLAYLIST_ID, first.playlistId)
        assertEquals("content://media/external/video/media/1", first.uri)
        assertEquals("Holiday.mp4", first.title)
        assertEquals(12_000L, first.durationMs)
        assertEquals(1024L, first.sortOrder)
        assertEquals(1_710_000_000_000L, first.addedAt)
        assertNull(first.lastError)
        assertEquals(0L, first.sizeBytes)
        assertEquals(0L, first.positionMs)
        assertEquals(false, first.missing)
        assertEquals(1, first.playCount)
        assertEquals(MediaType.VIDEO, first.mediaType)
        assertNull(first.mimeType)

        val broken = videos.first { it.id == 8L }
        assertEquals("content://media/external/video/media/2", broken.uri)
        assertEquals("Broken.mp4", broken.title)
        assertEquals(2048L, broken.sortOrder)
        assertEquals("Datei nicht lesbar", broken.lastError)
        assertEquals(MediaType.VIDEO, broken.mediaType)
    }

    @Test
    fun migrate2To3_preservesAllExistingPlaylistsVideosOrderAndMetadata() = runTest {
        createVersionTwoDatabase()

        database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val playlists = database!!.playlistDao().getAll()
        assertEquals(2, playlists.size)
        assertEquals(listOf(1L, 2L), playlists.map { it.id })
        assertEquals(listOf("Meine Playlist", "Roadtrip"), playlists.map { it.name })
        assertEquals(listOf(1024L, 2048L), playlists.map { it.sortOrder })

        val p1 = database!!.videoDao().getAllForPlaylist(1L)
        assertEquals(2, p1.size)
        assertEquals(listOf(10L, 11L), p1.map { it.id })
        assertEquals(listOf(100L, 200L), p1.map { it.sortOrder })
        assertEquals(listOf("A.mp4", "B.mp4"), p1.map { it.title })
        assertEquals(listOf("content://v/a", "content://v/b"), p1.map { it.uri })
        assertEquals(listOf(1111L, 2222L), p1.map { it.durationMs })
        assertEquals(listOf(5000L, 0L), p1.map { it.sizeBytes })
        assertEquals(listOf(123L, 0L), p1.map { it.positionMs })
        assertEquals(listOf(false, true), p1.map { it.missing })
        assertEquals(listOf(3, 0), p1.map { it.playCount })
        assertEquals(listOf("err", null), p1.map { it.lastError })
        assertTrue(p1.all { it.mediaType == MediaType.VIDEO })
        assertTrue(p1.all { it.mimeType == null })

        val p2 = database!!.videoDao().getAllForPlaylist(2L)
        assertEquals(1, p2.size)
        val only = p2.single()
        assertEquals(20L, only.id)
        assertEquals("C.mp4", only.title)
        assertEquals(4096L, only.sortOrder)
        assertEquals(999L, only.positionMs)
        assertEquals(2, only.playCount)
        assertEquals(MediaType.VIDEO, only.mediaType)
    }

    private fun createVersionOneDatabase() {
        val file: File = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `videos` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`uri` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`durationMs` INTEGER NOT NULL, " +
                    "`sortOrder` INTEGER NOT NULL, " +
                    "`addedAt` INTEGER NOT NULL, " +
                    "`lastError` TEXT)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_videos_uri` ON `videos` (`uri`)",
            )
            db.execSQL(
                "INSERT INTO `videos` (`id`, `uri`, `title`, `durationMs`, `sortOrder`, `addedAt`, `lastError`) " +
                    "VALUES (7, 'content://media/external/video/media/1', 'Holiday.mp4', 12000, 1024, 1710000000000, NULL)",
            )
            db.execSQL(
                "INSERT INTO `videos` (`id`, `uri`, `title`, `durationMs`, `sortOrder`, `addedAt`, `lastError`) " +
                    "VALUES (8, 'content://media/external/video/media/2', 'Broken.mp4', 0, 2048, 1710000001000, 'Datei nicht lesbar')",
            )
            db.version = 1
        }
    }

    private fun createVersionTwoDatabase() {
        val file: File = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `playlists` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`sortOrder` INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlists_sortOrder` ON `playlists` (`sortOrder`)")
            db.execSQL("INSERT INTO `playlists` (`id`,`name`,`createdAt`,`sortOrder`) VALUES (1,'Meine Playlist',100,1024)")
            db.execSQL("INSERT INTO `playlists` (`id`,`name`,`createdAt`,`sortOrder`) VALUES (2,'Roadtrip',200,2048)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `videos` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`playlistId` INTEGER NOT NULL, " +
                    "`uri` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`durationMs` INTEGER NOT NULL, " +
                    "`sortOrder` INTEGER NOT NULL, " +
                    "`addedAt` INTEGER NOT NULL, " +
                    "`lastError` TEXT, " +
                    "`sizeBytes` INTEGER NOT NULL, " +
                    "`positionMs` INTEGER NOT NULL, " +
                    "`missing` INTEGER NOT NULL, " +
                    "`playCount` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_videos_playlistId_uri` ON `videos` (`playlistId`, `uri`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_playlistId_sortOrder` ON `videos` (`playlistId`, `sortOrder`)")
            db.execSQL("INSERT INTO `videos` (`id`,`playlistId`,`uri`,`title`,`durationMs`,`sortOrder`,`addedAt`,`lastError`,`sizeBytes`,`positionMs`,`missing`,`playCount`) VALUES (10,1,'content://v/a','A.mp4',1111,100,1000,'err',5000,123,0,3)")
            db.execSQL("INSERT INTO `videos` (`id`,`playlistId`,`uri`,`title`,`durationMs`,`sortOrder`,`addedAt`,`lastError`,`sizeBytes`,`positionMs`,`missing`,`playCount`) VALUES (11,1,'content://v/b','B.mp4',2222,200,2000,NULL,0,0,1,0)")
            db.execSQL("INSERT INTO `videos` (`id`,`playlistId`,`uri`,`title`,`durationMs`,`sortOrder`,`addedAt`,`lastError`,`sizeBytes`,`positionMs`,`missing`,`playCount`) VALUES (20,2,'content://v/c','C.mp4',3333,4096,3000,NULL,7000,999,0,2)")
            db.version = 2
        }
    }
}
