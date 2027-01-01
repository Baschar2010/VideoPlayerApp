package com.baschar.videoplayer.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Metadata that can be read without copying or modifying the original document. */
data class VideoMetadata(
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long = 0L,
    val mediaType: String = MediaType.VIDEO,
    val mimeType: String? = null,
)

object VideoMetadataReader {

    fun read(context: Context, uri: Uri): VideoMetadata {
        val columns = queryOpenableColumns(context, uri)
        val displayName = columns.first
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Video"
        val title = displayName
        val sizeBytes = columns.second.takeIf { it > 0L } ?: fileSize(uri)

        var durationMs = 0L
        var detectedMime: String? = columns.third ?: context.contentResolver.getType(uri)
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file") {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val hasVideoRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val hasVideo = !hasVideoRaw.isNullOrBlank() && hasVideoRaw != "no" && hasVideoRaw != "0"
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            if (!mime.isNullOrBlank()) detectedMime = mime
            val type = when {
                hasVideo -> MediaType.VIDEO
                detectedMime?.startsWith("audio/") == true -> MediaType.AUDIO
                isAudioName(displayName) -> MediaType.AUDIO
                else -> MediaType.fromMime(detectedMime)
            }
            return VideoMetadata(
                title = title,
                durationMs = durationMs,
                sizeBytes = sizeBytes,
                mediaType = type,
                mimeType = detectedMime,
            )
        } catch (_: Exception) {
            val type = when {
                detectedMime?.startsWith("audio/") == true -> MediaType.AUDIO
                isAudioName(displayName) -> MediaType.AUDIO
                else -> MediaType.fromMime(detectedMime)
            }
            return VideoMetadata(title = title, durationMs = 0L, sizeBytes = sizeBytes, mediaType = type, mimeType = detectedMime)
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun isAudioName(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".wav") || n.endsWith(".aac") ||
            n.endsWith(".ogg") || n.endsWith(".flac") || n.endsWith(".opus")
    }

    private fun fileSize(uri: Uri): Long = runCatching {
        if (uri.scheme == "file") File(uri.path ?: return@runCatching 0L).length().coerceAtLeast(0L) else 0L
    }.getOrDefault(0L)

    private fun queryOpenableColumns(context: Context, uri: Uri): Triple<String?, Long, String?> =
        runCatching {
            if (uri.scheme == "file") {
                val f = File(uri.path ?: return@runCatching Triple(null, 0L, null))
                return@runCatching Triple(f.name, f.length().coerceAtLeast(0L), null)
            }
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val mimeIndex = cursor.getColumnIndex("mime_type")
                if (!cursor.moveToFirst()) return@use Triple(null, 0L, null)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex).coerceAtLeast(0L) else 0L
                val mime = if (mimeIndex >= 0 && !cursor.isNull(mimeIndex)) cursor.getString(mimeIndex) else null
                Triple(name, size, mime)
            } ?: Triple(null, 0L, null)
        }.getOrDefault(Triple(null, 0L, null))
}
