package com.baschar.videoplayer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PlaylistEntity::class, VideoEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun playlistDao(): PlaylistDao

    abstract fun videoDao(): VideoDao

    companion object {
        private const val DATABASE_NAME = "videoplayer.db"

        const val DEFAULT_PLAYLIST_ID = 1L
        const val DEFAULT_PLAYLIST_NAME = "Meine Playlist"

        @Volatile
        private var instance: AppDatabase? = null

        /**
         * Version 1 stored a single implicit playlist. The migration turns it into an explicit
         * playlist with id 1 and keeps every existing row, id, order, title, duration and error
         * flag. No video row is recreated from scratch and no file is touched.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlists_sortOrder` " +
                        "ON `playlists` (`sortOrder`)",
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `playlists` (`id`, `name`, `createdAt`, `sortOrder`) " +
                        "VALUES ($DEFAULT_PLAYLIST_ID, '$DEFAULT_PLAYLIST_NAME', " +
                        "${System.currentTimeMillis()}, 1024)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `videos_new` (" +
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
                        "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "INSERT INTO `videos_new` (" +
                        "`id`, `playlistId`, `uri`, `title`, `durationMs`, `sortOrder`, " +
                        "`addedAt`, `lastError`, `sizeBytes`, `positionMs`, `missing`, " +
                        "`playCount`) " +
                        "SELECT `id`, $DEFAULT_PLAYLIST_ID, `uri`, `title`, `durationMs`, " +
                        "`sortOrder`, `addedAt`, `lastError`, 0, 0, 0, 1 FROM `videos`",
                )
                db.execSQL("DROP TABLE `videos`")
                db.execSQL("ALTER TABLE `videos_new` RENAME TO `videos`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_videos_playlistId_uri` " +
                        "ON `videos` (`playlistId`, `uri`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_videos_playlistId_sortOrder` " +
                        "ON `videos` (`playlistId`, `sortOrder`)",
                )
            }
        }

        /**
         * Version 3 adds mixed-media support. Existing rows are all videos and keep all data.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `videos` ADD COLUMN `mediaType` TEXT NOT NULL DEFAULT '${MediaType.VIDEO}'")
                db.execSQL("ALTER TABLE `videos` ADD COLUMN `mimeType` TEXT")
            }
        }

        private val seedDefaultPlaylist = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(
                    "INSERT OR IGNORE INTO `playlists` (`id`, `name`, `createdAt`, `sortOrder`) " +
                        "VALUES ($DEFAULT_PLAYLIST_ID, '$DEFAULT_PLAYLIST_NAME', " +
                        "${System.currentTimeMillis()}, 1024)",
                )
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                )
                    // Never destroy user playlists silently. Every schema bump needs a migration.
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .addCallback(seedDefaultPlaylist)
                    .build()
                    .also { instance = it }
            }
    }
}
