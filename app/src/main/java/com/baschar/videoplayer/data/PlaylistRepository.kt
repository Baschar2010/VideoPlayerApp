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
 * Single source of truth for the playlist order. The Media3 player is kept in sync by the
 * ViewModel (add/remove/move) and restored from this database whenever the service starts.
 */
class PlaylistRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val dao: VideoDao,
) {

    val videos: Flow<List<VideoEntity>> = dao.observeAll()

    private val writeMutex = Mutex()

    suspend fun snapshot(): List<VideoEntity> = withContext(Dispatchers.IO) { dao.getAll() }

    suspend fun count(): Int = withContext(Dispatchers.IO) { dao.count() }

    /**
     * Imports content URIs selected by the user. Duplicate URIs are ignored. Original files are
     * never copied. Persistable read permission is requested for every URI before insertion.
     */
    suspend fun addUris(
        uris: List<Uri>,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): AddResult = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            var added = 0
            var duplicates = 0
            var failed = 0
            val failureMessages = mutableListOf<String>()
            val addedItems = mutableListOf<VideoEntity>()
            var nextOrder = dao.maxSortOrder() + ORDER_GAP
            val uniqueUris = uris.distinctBy { it.toString() }

            uniqueUris.forEachIndexed { index, uri ->
                onProgress(index, uniqueUris.size)
                try {
                    persistReadPermission(uri)
                    if (dao.findByUri(uri.toString()) != null) {
                        duplicates++
                        return@forEachIndexed
                    }

                    val metadata = VideoMetadataReader.read(context, uri)
                    val entity = VideoEntity(
                        uri = uri.toString(),
                        title = metadata.title,
                        durationMs = metadata.durationMs,
                        sortOrder = nextOrder,
                        addedAt = System.currentTimeMillis(),
                        lastError = null,
                    )
                    val id = dao.insert(entity)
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
        writeMutex.withLock { dao.deleteById(id) }
    }

    /**
     * Moves one playlist entry and rewrites normalized positions in a single transaction.
     * Works for playlists of any practical size; no artificial limit is applied.
     */
    suspend fun move(fromIndex: Int, toIndex: Int): List<VideoEntity>? =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val items = dao.getAll().toMutableList()
                if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
                    return@withLock null
                }
                val moved = items.removeAt(fromIndex)
                items.add(toIndex, moved)
                database.withTransaction {
                    items.forEachIndexed { index, item ->
                        dao.updateSortOrder(item.id, index * ORDER_GAP)
                    }
                }
                items.mapIndexed { index, item -> item.copy(sortOrder = index * ORDER_GAP) }
            }
        }

    suspend fun clear() = withContext(Dispatchers.IO) {
        writeMutex.withLock { dao.deleteAll() }
    }

    suspend fun setError(id: Long, message: String?) = withContext(Dispatchers.IO) {
        dao.updateError(id, message?.take(MAX_ERROR_LENGTH))
    }

    suspend fun clearError(id: Long) = withContext(Dispatchers.IO) {
        dao.updateError(id, null)
    }

    suspend fun getById(id: Long): VideoEntity? = withContext(Dispatchers.IO) {
        dao.getById(id)
    }

    private fun persistReadPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        // Some document providers do not offer persistable grants. In that case playback can
        // still work for the current process lifetime; a later failure is shown as a readable
        // error instead of crashing.
    }

    data class AddResult(
        val added: Int,
        val duplicates: Int,
        val failed: Int,
        val addedItems: List<VideoEntity>,
        val failureMessages: List<String>,
    )

    companion object {
        const val ORDER_GAP = 1024L
        private const val MAX_ERROR_LENGTH = 500
    }
}
