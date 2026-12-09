package com.baschar.videoplayer.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A named, user-created playlist. Videos belong to exactly one playlist through
 * [VideoEntity.playlistId]. The playlist itself never references or owns the original file; it
 * only groups content:// references.
 */
@Entity(
    tableName = "playlists",
    indices = [Index(value = ["sortOrder"])],
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val createdAt: Long,
    val sortOrder: Long,
)
