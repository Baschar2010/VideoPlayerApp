package com.baschar.videoplayer.data

import android.net.Uri

/** One media item that MediaStore knows about. The file itself is only read, never modified. */
data class LibraryVideo(
    val id: Long,
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val folder: String? = null,
    val mediaType: String = MediaType.VIDEO,
    val mimeType: String? = null,
) {
    val uriString: String get() = uri.toString()
}

/** Sort options for the in-app media library. */
enum class LibrarySortMode {
    NAME,
    DATE_ADDED,
    SIZE,
    DURATION,
}

/**
 * Pure filtering/sorting so the library behaviour can be unit tested without MediaStore or a
 * device. Sorting is stable and never changes the underlying data.
 */
fun List<LibraryVideo>.filterAndSort(
    query: String,
    sortMode: LibrarySortMode,
    ascending: Boolean,
    favoritesOnly: Boolean = false,
    favoriteUris: Set<String> = emptySet(),
): List<LibraryVideo> {
    val trimmed = query.trim()
    val filtered = filter { video ->
        (trimmed.isEmpty() || video.title.contains(trimmed, ignoreCase = true)) &&
            (!favoritesOnly || video.uriString in favoriteUris)
    }
    val comparator: Comparator<LibraryVideo> = when (sortMode) {
        LibrarySortMode.NAME ->
            compareBy(String.CASE_INSENSITIVE_ORDER) { video: LibraryVideo -> video.title }
        LibrarySortMode.DATE_ADDED -> compareBy { video: LibraryVideo -> video.dateAddedSeconds }
        LibrarySortMode.SIZE -> compareBy { video: LibraryVideo -> video.sizeBytes }
        LibrarySortMode.DURATION -> compareBy { video: LibraryVideo -> video.durationMs }
    }
    return if (ascending) filtered.sortedWith(comparator) else filtered.sortedWith(comparator.reversed())
}
