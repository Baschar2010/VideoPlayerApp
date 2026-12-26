package com.baschar.videoplayer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {

    @Query("SELECT * FROM videos WHERE playlistId = :playlistId ORDER BY sortOrder ASC, id ASC")
    fun observeForPlaylist(playlistId: Long): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE playlistId = :playlistId ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllForPlaylist(playlistId: Long): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VideoEntity?

    @Query("SELECT * FROM videos WHERE playlistId = :playlistId AND uri = :uri LIMIT 1")
    suspend fun findByUri(playlistId: Long, uri: String): VideoEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM videos WHERE playlistId = :playlistId")
    suspend fun maxSortOrder(playlistId: Long): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(video: VideoEntity): Long

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM videos WHERE playlistId = :playlistId AND uri = :uri")
    suspend fun deleteByUri(playlistId: Long, uri: String)

    @Query("UPDATE videos SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Long)

    @Query("UPDATE videos SET lastError = :message, missing = :missing WHERE id = :id")
    suspend fun updateError(id: Long, message: String?, missing: Boolean = false)

    @Query("UPDATE videos SET positionMs = :positionMs WHERE id = :id")
    suspend fun updatePosition(id: Long, positionMs: Long)

    @Query("UPDATE videos SET playCount = :playCount WHERE id = :id")
    suspend fun updatePlayCount(id: Long, playCount: Int)

    @Query("UPDATE videos SET missing = :missing WHERE id = :id")
    suspend fun updateMissing(id: Long, missing: Boolean)

    @Query("UPDATE videos SET playlistId = :playlistId, sortOrder = :sortOrder WHERE id = :id")
    suspend fun moveToPlaylist(id: Long, playlistId: Long, sortOrder: Long)

    @Query("DELETE FROM videos WHERE playlistId = :playlistId")
    suspend fun deleteAllForPlaylist(playlistId: Long)

    @Query("SELECT COUNT(*) FROM videos WHERE playlistId = :playlistId")
    suspend fun countForPlaylist(playlistId: Long): Int

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun countAll(): Int
}
