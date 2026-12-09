package com.baschar.videoplayer.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns

/** Metadata that can be read without copying or modifying the original document. */
data class VideoMetadata(
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long = 0L,
)

object VideoMetadataReader {

    fun read(context: Context, uri: Uri): VideoMetadata {
        val columns = queryOpenableColumns(context, uri)
        val title = columns.first
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Video"
        val sizeBytes = columns.second

        var durationMs = 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (_: Exception) {
            // A damaged or temporarily unavailable file is still added and gets a readable
            // error badge if playback fails. Metadata is not required for the playlist.
        } finally {
            runCatching { retriever.release() }
        }

        return VideoMetadata(title = title, durationMs = durationMs, sizeBytes = sizeBytes)
    }

    private fun queryOpenableColumns(context: Context, uri: Uri): Pair<String?, Long> = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)?.takeIf { it.isNotBlank() }
                val size = if (!cursor.isNull(1)) cursor.getLong(1).coerceAtLeast(0L) else 0L
                name to size
            } else {
                null to 0L
            }
        } ?: (null to 0L)
    }.getOrDefault(null to 0L)
}
