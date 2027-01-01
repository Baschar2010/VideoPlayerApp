package com.baschar.videoplayer.data

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat

/**
 * Read-only access to device media through MediaStore. No file is copied, moved or modified.
 */
class MediaStoreVideoSource(private val context: Context) {

    fun hasPermission(): Boolean {
        val perms = requiredPermissions()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        } else {
            perms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        }
    }

    fun loadVideos(): List<LibraryVideo> = load(MediaType.VIDEO)
    fun loadAudio(): List<LibraryVideo> = load(MediaType.AUDIO)
    fun loadAll(): List<LibraryVideo> = (load(MediaType.VIDEO) + load(MediaType.AUDIO))
        .sortedByDescending { it.dateAddedSeconds }

    private fun load(type: String): List<LibraryVideo> = runCatching {
        val collection = if (type == MediaType.AUDIO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val idCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media._ID else MediaStore.Video.Media._ID
        val nameCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media.DISPLAY_NAME else MediaStore.Video.Media.DISPLAY_NAME
        val durCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media.DURATION else MediaStore.Video.Media.DURATION
        val sizeCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media.SIZE else MediaStore.Video.Media.SIZE
        val dateCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media.DATE_ADDED else MediaStore.Video.Media.DATE_ADDED
        val bucketCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media.BUCKET_DISPLAY_NAME else MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        val mimeCol = if (type == MediaType.AUDIO) MediaStore.Audio.Media.MIME_TYPE else MediaStore.Video.Media.MIME_TYPE

        val columns = buildList {
            add(idCol); add(nameCol); add(durCol); add(sizeCol); add(dateCol); add(mimeCol)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(bucketCol)
        }.toTypedArray()

        val items = mutableListOf<LibraryVideo>()
        context.contentResolver.query(collection, columns, null, null, "$dateCol DESC")?.use { cursor ->
            val idI = cursor.getColumnIndexOrThrow(idCol)
            val nameI = cursor.getColumnIndexOrThrow(nameCol)
            val durI = cursor.getColumnIndexOrThrow(durCol)
            val sizeI = cursor.getColumnIndexOrThrow(sizeCol)
            val dateI = cursor.getColumnIndexOrThrow(dateCol)
            val mimeI = cursor.getColumnIndex(mimeCol)
            val bucketI = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(bucketCol) else -1
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idI)
                val uri = ContentUris.withAppendedId(collection, id)
                val name = cursor.getString(nameI)?.takeIf { it.isNotBlank() } ?: if (type == MediaType.AUDIO) "Audio $id" else "Video $id"
                val mime = if (mimeI >= 0 && !cursor.isNull(mimeI)) cursor.getString(mimeI) else null
                items += LibraryVideo(
                    id = id,
                    uri = uri,
                    title = name.substringBeforeLast('.').ifBlank { name },
                    durationMs = if (cursor.isNull(durI)) 0L else cursor.getLong(durI).coerceAtLeast(0L),
                    sizeBytes = if (cursor.isNull(sizeI)) 0L else cursor.getLong(sizeI).coerceAtLeast(0L),
                    dateAddedSeconds = if (cursor.isNull(dateI)) 0L else cursor.getLong(dateI).coerceAtLeast(0L),
                    folder = if (bucketI >= 0 && !cursor.isNull(bucketI)) cursor.getString(bucketI)?.takeIf { it.isNotBlank() } else null,
                    mediaType = type,
                    mimeType = mime,
                )
            }
        }
        items
    }.getOrDefault(emptyList())

    /** True if the document behind [uri] can still be opened read-only. */
    fun isAvailable(uri: Uri): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    companion object {
        fun requiredPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(android.Manifest.permission.READ_MEDIA_VIDEO, android.Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
            }

        fun requiredPermission(): String = requiredPermissions().first()
    }
}

