package com.baschar.videoplayer.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns

/** Metadata that can be read without copying or modifying the original document. */
data class VideoMetadata(
    val title: String,
    val durationMs: Long,
)

object VideoMetadataReader {

    fun read(context: Context, uri: Uri): VideoMetadata {
        val title = queryDisplayName(context, uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Video"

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

        return VideoMetadata(title = title, durationMs = durationMs)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
    }.getOrNull()
}
