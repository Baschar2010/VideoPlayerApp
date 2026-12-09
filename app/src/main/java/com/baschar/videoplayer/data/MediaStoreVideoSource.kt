package com.baschar.videoplayer.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat

/**
 * Read-only access to the device video gallery through MediaStore. No file is copied, moved or
 * modified. If the permission is denied, callers fall back to the system photo/document picker.
 */
class MediaStoreVideoSource(private val context: Context) {

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        requiredPermission(),
    ) == PackageManager.PERMISSION_GRANTED

    fun loadVideos(): List<LibraryVideo> = runCatching {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val columns = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        val videos = mutableListOf<LibraryVideo>()
        context.contentResolver.query(
            collection,
            columns,
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val bucketColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            } else {
                -1
            }
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(collection, id)
                videos += LibraryVideo(
                    id = id,
                    uri = uri,
                    title = cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }
                        ?: "Video $id",
                    durationMs = if (cursor.isNull(durationColumn)) {
                        0L
                    } else {
                        cursor.getLong(durationColumn).coerceAtLeast(0L)
                    },
                    sizeBytes = if (cursor.isNull(sizeColumn)) {
                        0L
                    } else {
                        cursor.getLong(sizeColumn).coerceAtLeast(0L)
                    },
                    dateAddedSeconds = if (cursor.isNull(dateColumn)) {
                        0L
                    } else {
                        cursor.getLong(dateColumn).coerceAtLeast(0L)
                    },
                    folder = if (bucketColumn >= 0 && !cursor.isNull(bucketColumn)) {
                        cursor.getString(bucketColumn)?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    },
                )
            }
        }
        videos
    }.getOrDefault(emptyList())

    /** True if the document behind [uri] can still be opened read-only. */
    fun isAvailable(uri: Uri): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    companion object {
        fun requiredPermission(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
    }
}
