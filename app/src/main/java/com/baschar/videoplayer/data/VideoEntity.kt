package com.baschar.videoplayer.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A single user-selected media item (video or audio) inside one playlist. Only a content:// or
 * app-owned file:// reference is stored; original source files are never copied, moved or modified.
 *
 * [sortOrder] uses gaps so appending is cheap. It is normalised when the user reorders items.
 * [positionMs] is the last known playback position so each item can be resumed individually.
 * [playCount] is how often this single item is played before the playlist continues. 1 means
 * "once / no extra repeat"; 0 means "repeat forever"; values 2..10 repeat that many times.
 * [lastError] and [missing] are UI hints; [missing] is updated by an explicit check only.
 */
@Entity(
    tableName = "videos",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId", "uri"], unique = true),
        Index(value = ["playlistId", "sortOrder"]),
    ],
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long = 1L,
    val uri: String,
    val title: String,
    val durationMs: Long,
    val sortOrder: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val lastError: String? = null,
    val sizeBytes: Long = 0L,
    val positionMs: Long = 0L,
    val missing: Boolean = false,
    val playCount: Int = 1,
    val mediaType: String = MediaType.VIDEO,
    val mimeType: String? = null,
)
