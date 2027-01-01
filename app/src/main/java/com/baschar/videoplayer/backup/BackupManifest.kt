package com.baschar.videoplayer.backup

import com.baschar.videoplayer.data.MediaType

/** JSON-serializable manifest stored inside backup ZIP as manifest.json. */
data class BackupManifest(
    val format: String = FORMAT,
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val appVersionName: String = "",
    val appVersionCode: Int = 0,
    val playlists: List<BackupPlaylist> = emptyList(),
) {
    data class BackupPlaylist(
        val name: String,
        val createdAt: Long = 0L,
        val sortOrder: Long = 0L,
        val items: List<BackupItem> = emptyList(),
    )

    data class BackupItem(
        val title: String,
        val durationMs: Long = 0L,
        val sortOrder: Long = 0L,
        val addedAt: Long = 0L,
        val sizeBytes: Long = 0L,
        val positionMs: Long = 0L,
        val missing: Boolean = false,
        val playCount: Int = 1,
        val mediaType: String = MediaType.VIDEO,
        val mimeType: String? = null,
        val fileName: String,
        val sha256: String,
        val originalDisplayName: String = "",
    )

    companion object {
        const val FORMAT = "VideoPlayerAppBackup"
    }
}
