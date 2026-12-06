package com.baschar.videoplayer.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A single user-selected video. Only a content:// reference is stored; the original file is
 * never copied, moved or modified.
 *
 * [sortOrder] uses gaps so appending is cheap. It is normalised when the user reorders items.
 * [lastError] is only a UI hint and may be cleared on the next successful playback.
 */
@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["uri"], unique = true),
        Index(value = ["sortOrder"]),
    ],
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val uri: String,
    val title: String,
    val durationMs: Long,
    val sortOrder: Long,
    val addedAt: Long,
    val lastError: String? = null,
)
