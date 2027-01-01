package com.baschar.videoplayer.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Single source of truth for playlists and their order. The Media3 player is kept in sync by the
 * ViewModel (switch/add/remove/move) and restored from this database whenever the service starts.
 *
 * Deleting a playlist or an entry only removes database references. Original source media files
 * are never copied, moved or deleted by this class.
 */
class PlaylistRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val playlistDao: PlaylistDao,
    private val videoDao: VideoDao,
) {

    val playlists: Flow<List<PlaylistEntity>> = playlistDao.observeAll()

    fun videosFor(playlistId: Long): Flow<List<VideoEntity>> =
        videoDao.observeForPlaylist(playlistId)

    private val writeMutex = Mutex()

    suspend fun playlistsSnapshot(): List<PlaylistEntity> = withContext(Dispatchers.IO) {
        playlistDao.getAll()
    }

    suspend fun ensureActivePlaylist(preferred: Long?): Long = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            preferred?.let { id -> playlistDao.getById(id)?.let { return@withLock it.id } }
            playlistDao.getFirst()?.id ?: insertPlaylistLocked(AppDatabase.DEFAULT_PLAYLIST_NAME).id
        }
    }

    suspend fun snapshot(playlistId: Long): List<VideoEntity> = withContext(Dispatchers.IO) {
        videoDao.getAllForPlaylist(playlistId)
    }

    suspend fun count(playlistId: Long): Int = withContext(Dispatchers.IO) {
        videoDao.countForPlaylist(playlistId)
    }

    suspend fun createPlaylist(name: String): PlaylistEntity? = withContext(Dispatchers.IO) {
        val clean = cleanName(name) ?: return@withContext null
        writeMutex.withLock { insertPlaylistLocked(clean) }
    }

    /**
     * Ensures that the dedicated favorites playlist exists.
     *
     * It is a normal playlist, so it can be switched, played and reordered like every other
     * playlist. Favoriting a video adds a reference to it; removing the favorite removes only the
     * reference from this playlist, never from the original file or other playlists.
     */
    suspend fun ensureFavoritesPlaylist(): PlaylistEntity = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            playlistDao.getByName(FAVORITES_PLAYLIST_NAME)
                ?: insertPlaylistLocked(FAVORITES_PLAYLIST_NAME)
        }
    }

    suspend fun removeUriFromPlaylist(playlistId: Long, uri: String) =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                videoDao.deleteByUri(playlistId, uri)
            }
        }

    suspend fun renamePlaylist(id: Long, name: String): Boolean = withContext(Dispatchers.IO) {
        val clean = cleanName(name) ?: return@withContext false
        writeMutex.withLock {
            if (playlistDao.getById(id) == null) return@withLock false
            playlistDao.updateName(id, clean)
            true
        }
    }

    suspend fun deletePlaylist(id: Long): DeletePlaylistResult = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val playlists = playlistDao.getAll()
            if (playlists.size <= 1) {
                return@withLock DeletePlaylistResult(
                    deleted = false,
                    nextPlaylistId = null,
                    reason = "Die letzte Playlist kann nicht gelöscht werden.",
                )
            }
            if (playlists.none { it.id == id }) {
                return@withLock DeletePlaylistResult(
                    deleted = false,
                    nextPlaylistId = null,
                    reason = "Diese Playlist existiert nicht mehr.",
                )
            }
            val next = playlists.firstOrNull { it.id != id }
            database.withTransaction {
                videoDao.deleteAllForPlaylist(id)
                playlistDao.deleteById(id)
            }
            DeletePlaylistResult(deleted = true, nextPlaylistId = next?.id, reason = null)
        }
    }

    /**
     * Imports content URIs into one playlist. Duplicate URIs in that playlist are ignored.
     * Original files are never copied. Persistable read permission is requested for every URI.
     */
    suspend fun addUris(
        playlistId: Long,
        uris: List<Uri>,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): AddResult = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            var added = 0
            var duplicates = 0
            var failed = 0
            val failureMessages = mutableListOf<String>()
            val addedItems = mutableListOf<VideoEntity>()
            var nextOrder = videoDao.maxSortOrder(playlistId) + ORDER_GAP
            val uniqueUris = uris.distinctBy { it.toString() }

            uniqueUris.forEachIndexed { index, uri ->
                onProgress(index, uniqueUris.size)
                try {
                    persistReadPermission(uri)
                    if (videoDao.findByUri(playlistId, uri.toString()) != null) {
                        duplicates++
                        return@forEachIndexed
                    }

                    val metadata = VideoMetadataReader.read(context, uri)
                    val entity = VideoEntity(
                        playlistId = playlistId,
                        uri = uri.toString(),
                        title = metadata.title,
                        durationMs = metadata.durationMs,
                        sortOrder = nextOrder,
                        addedAt = System.currentTimeMillis(),
                        lastError = null,
                        sizeBytes = metadata.sizeBytes,
                        mediaType = metadata.mediaType,
                        mimeType = metadata.mimeType,
                    )
                    val id = videoDao.insert(entity)
                    if (id == -1L) {
                        duplicates++
                    } else {
                        added++
                        addedItems += entity.copy(id = id)
                        nextOrder += ORDER_GAP
                    }
                } catch (exception: Exception) {
                    failed++
                    val label = runCatching { uri.lastPathSegment }.getOrNull() ?: "Unbekannte Datei"
                    failureMessages += "$label: ${exception.message ?: exception.javaClass.simpleName}"
                }
            }
            onProgress(uniqueUris.size, uniqueUris.size)
            AddResult(
                added = added,
                duplicates = duplicates,
                failed = failed,
                addedItems = addedItems,
                failureMessages = failureMessages,
            )
        }
    }

    suspend fun remove(id: Long) = withContext(Dispatchers.IO) {
        writeMutex.withLock { videoDao.deleteById(id) }
    }

    suspend fun move(playlistId: Long, fromIndex: Int, toIndex: Int): List<VideoEntity>? =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val items = videoDao.getAllForPlaylist(playlistId).toMutableList()
                if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
                    return@withLock null
                }
                val moved = items.removeAt(fromIndex)
                items.add(toIndex, moved)
                database.withTransaction {
                    items.forEachIndexed { index, item ->
                        videoDao.updateSortOrder(item.id, index * ORDER_GAP)
                    }
                }
                items.mapIndexed { index, item -> item.copy(sortOrder = index * ORDER_GAP) }
            }
        }

    suspend fun moveVideoToPlaylist(videoId: Long, targetPlaylistId: Long): MoveResult =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val video = videoDao.getById(videoId)
                    ?: return@withLock MoveResult(false, "Das Medium existiert nicht mehr.")
                if (video.playlistId == targetPlaylistId) {
                    return@withLock MoveResult(false, "Das Medium ist bereits in dieser Playlist.")
                }
                if (playlistDao.getById(targetPlaylistId) == null) {
                    return@withLock MoveResult(false, "Die Ziel-Playlist existiert nicht mehr.")
                }
                if (videoDao.findByUri(targetPlaylistId, video.uri) != null) {
                    return@withLock MoveResult(
                        false,
                        "Dieses Medium ist in der Ziel-Playlist bereits vorhanden.",
                    )
                }
                val nextOrder = videoDao.maxSortOrder(targetPlaylistId) + ORDER_GAP
                videoDao.moveToPlaylist(videoId, targetPlaylistId, nextOrder)
                MoveResult(true, null)
            }
        }

    suspend fun clear(playlistId: Long) = withContext(Dispatchers.IO) {
        writeMutex.withLock { videoDao.deleteAllForPlaylist(playlistId) }
    }

    suspend fun setError(id: Long, message: String?, missing: Boolean = false) =
        withContext(Dispatchers.IO) {
            videoDao.updateError(id, message?.take(MAX_ERROR_LENGTH), missing)
        }

    suspend fun clearError(id: Long) = withContext(Dispatchers.IO) {
        videoDao.updateError(id, null)
    }

    suspend fun setPosition(id: Long, positionMs: Long) = withContext(Dispatchers.IO) {
        videoDao.updatePosition(id, positionMs.coerceAtLeast(0L))
    }

    suspend fun setPlayCount(id: Long, count: Int) = withContext(Dispatchers.IO) {
        videoDao.updatePlayCount(id, count.coerceIn(MIN_PLAY_COUNT, MAX_PLAY_COUNT))
    }

    suspend fun setMissing(id: Long, missing: Boolean) = withContext(Dispatchers.IO) {
        videoDao.updateMissing(id, missing)
    }

    suspend fun getById(id: Long): VideoEntity? = withContext(Dispatchers.IO) {
        videoDao.getById(id)
    }

    suspend fun checkMissing(playlistId: Long): MissingCheckResult = withContext(Dispatchers.IO) {
        val items = videoDao.getAllForPlaylist(playlistId)
        var missing = 0
        items.forEach { item ->
            val available = isAvailable(item.uri)
            videoDao.updateMissing(item.id, !available)
            if (!available) missing++
        }
        MissingCheckResult(checked = items.size, missing = missing)
    }

    internal fun isAvailable(uriString: String): Boolean = runCatching {
        val uri = Uri.parse(uriString)
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    suspend fun insertPlaylistWithItems(
        name: String,
        items: List<VideoEntity>,
        conflict: RestoreConflict,
    ): RestorePlaylistResult = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val existing = playlistDao.getAll().firstOrNull { it.name == name }
            val targetPlaylistId: Long
            val targetName: String
            when {
                existing == null -> {
                    targetPlaylistId = insertPlaylistLocked(name).id
                    targetName = name
                }
                conflict == RestoreConflict.SKIP -> return@withLock RestorePlaylistResult(false, existing.id, name, 0, "übersprungen")
                conflict == RestoreConflict.REPLACE -> {
                    database.withTransaction { videoDao.deleteAllForPlaylist(existing.id) }
                    targetPlaylistId = existing.id
                    targetName = existing.name
                }
                conflict == RestoreConflict.RENAME -> {
                    val unique = uniqueName(name)
                    targetPlaylistId = insertPlaylistLocked(unique).id
                    targetName = unique
                }
                else -> return@withLock RestorePlaylistResult(false, existing.id, name, 0, "Konflikt")
            }

            var nextOrder = videoDao.maxSortOrder(targetPlaylistId) + ORDER_GAP
            var imported = 0
            database.withTransaction {
                items.forEach { item ->
                    val toInsert = item.copy(id = 0L, playlistId = targetPlaylistId, sortOrder = nextOrder)
                    val id = videoDao.insert(toInsert)
                    if (id != -1L) {
                        imported++
                        nextOrder += ORDER_GAP
                    } else {
                        // duplicate uri in target: skip silently
                    }
                }
            }
            RestorePlaylistResult(true, targetPlaylistId, targetName, imported, null)
        }
    }

    suspend fun allPlaylistIdsWithNames(): List<PlaylistEntity> = playlistsSnapshot()

    private suspend fun uniqueName(base: String): String {
        val existing = playlistDao.getAll().map { it.name }.toSet()
        if (base !in existing) return base
        var i = 2
        while (i < 10_000) {
            val candidate = "$base ($i)".take(MAX_NAME_LENGTH)
            if (candidate !in existing) return candidate
            i++
        }
        return "$base ${System.currentTimeMillis()}".take(MAX_NAME_LENGTH)
    }

    private suspend fun insertPlaylistLocked(name: String): PlaylistEntity {
        val order = playlistDao.maxSortOrder() + ORDER_GAP
        val entity = PlaylistEntity(
            name = name,
            createdAt = System.currentTimeMillis(),
            sortOrder = order,
        )
        val id = playlistDao.insert(entity)
        return entity.copy(id = id)
    }

    private fun cleanName(name: String): String? {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)
        return clean.takeIf { it.isNotEmpty() }
    }

    private fun persistReadPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    data class AddResult(
        val added: Int,
        val duplicates: Int,
        val failed: Int,
        val addedItems: List<VideoEntity>,
        val failureMessages: List<String>,
    )

    data class MoveResult(
        val success: Boolean,
        val message: String?,
    )

    data class DeletePlaylistResult(
        val deleted: Boolean,
        val nextPlaylistId: Long?,
        val reason: String?,
    )

    data class MissingCheckResult(
        val checked: Int,
        val missing: Int,
    )

    data class RestorePlaylistResult(
        val restored: Boolean,
        val playlistId: Long,
        val name: String,
        val importedItems: Int,
        val message: String?,
    )

    enum class RestoreConflict { REPLACE, RENAME, SKIP }

    companion object {
        const val ORDER_GAP = 1024L
        const val MIN_PLAY_COUNT = 0
        const val MAX_PLAY_COUNT = 10
        const val FAVORITES_PLAYLIST_NAME = "Favoriten"
        private const val MAX_ERROR_LENGTH = 500
        private const val MAX_NAME_LENGTH = 60
    }
}
