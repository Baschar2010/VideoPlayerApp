package com.baschar.videoplayer.backup

import android.content.Context
import android.net.Uri
import com.baschar.videoplayer.BuildConfig
import com.baschar.videoplayer.data.AppDatabase
import com.baschar.videoplayer.data.MediaType
import com.baschar.videoplayer.data.PlaylistEntity
import com.baschar.videoplayer.data.PlaylistRepository
import com.baschar.videoplayer.data.VideoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val repository: PlaylistRepository,
) {

    data class BackupEstimate(
        val playlistCount: Int,
        val mediaCount: Int,
        val totalBytes: Long,
        val missingFiles: Int,
    )

    data class BackupProgress(val done: Int, val total: Int, val message: String = "")

    data class RestoreInspection(
        val manifest: BackupManifest,
        val totalBytes: Long,
        val invalidReason: String? = null,
    )

    data class RestoreResult(
        val restoredPlaylists: Int,
        val restoredItems: Int,
        val skipped: Int,
        val messages: List<String> = emptyList(),
    )

    suspend fun estimate(playlistIds: List<Long>): BackupEstimate = withContext(Dispatchers.IO) {
        val playlists = playlistsForIds(playlistIds)
        var bytes = 0L
        var media = 0
        var missing = 0
        for (p in playlists) {
            for (item in repository.snapshot(p.id)) {
                media++
                val size = resolveSize(item)
                if (size <= 0L) missing++ else bytes += size
            }
        }
        BackupEstimate(playlists.size, media, bytes, missing)
    }

    suspend fun hasEnoughSpace(requiredBytes: Long, targetUri: Uri?): Boolean = withContext(Dispatchers.IO) {
        val needed = requiredBytes + 1024L * 1024L * 32L // manifest/zip overhead margin
        val free = runCatching { context.cacheDir.usableSpace }.getOrDefault(-1L)
        // If platform reports unknown/non-positive (e.g. test/StatFs quirks), don't block; actual write will still fail safely.
        if (free <= 0L) return@withContext true
        free >= needed
    }

    suspend fun createBackup(
        playlistIds: List<Long>,
        destination: Uri,
        onProgress: (BackupProgress) -> Unit = {},
    ): Result<BackupEstimate> = withContext(Dispatchers.IO) {
        val playlists = playlistsForIds(playlistIds)
        if (playlists.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Keine Playlist ausgewählt."))

        val allItems = playlists.flatMap { p -> repository.snapshot(p.id).map { p to it } }
        val estimate = estimate(playlistIds)
        if (!hasEnoughSpace(estimate.totalBytes, destination)) {
            return@withContext Result.failure(IllegalStateException("Nicht genug freier Speicherplatz für die Sicherung."))
        }

        val temp = File(context.cacheDir, "backup_${System.currentTimeMillis()}.zip")
        val stagedMedia = mutableListOf<File>()
        try {
            val manifestPlaylists = mutableListOf<BackupManifest.BackupPlaylist>()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { zip ->
                var done = 0
                val total = allItems.size
                for ((playlist, _) in playlists.map { it to 0 }) { /* no-op */ }
                for (playlist in playlists) {
                    val items = repository.snapshot(playlist.id)
                    val manifestItems = mutableListOf<BackupManifest.BackupItem>()
                    for (item in items) {
                        onProgress(BackupProgress(done, total, "Sichere: ${item.title}"))
                        val source = openSourceFile(item) ?: return@withContext Result.failure(
                            IllegalStateException("Datei fehlt oder ist nicht lesbar: ${item.title}")
                        )
                        stagedMedia += source.tempFile
                        val ext = extensionFor(item)
                        val entryName = "media/${playlist.id}_${item.id}_${sanitize(item.title)}$ext"
                        val sha = sha256(source.tempFile)
                        zip.putNextEntry(ZipEntry(entryName))
                        FileInputStream(source.tempFile).use { input -> input.copyTo(zip) }
                        zip.closeEntry()
                        manifestItems += BackupManifest.BackupItem(
                            title = item.title,
                            durationMs = item.durationMs,
                            sortOrder = item.sortOrder,
                            addedAt = item.addedAt,
                            sizeBytes = source.tempFile.length(),
                            positionMs = item.positionMs,
                            missing = false,
                            playCount = item.playCount,
                            mediaType = item.mediaType,
                            mimeType = item.mimeType,
                            fileName = entryName,
                            sha256 = sha,
                            originalDisplayName = source.displayName,
                        )
                        done++
                        onProgress(BackupProgress(done, total, "Gesichert: ${item.title}"))
                    }
                    manifestPlaylists += BackupManifest.BackupPlaylist(
                        name = playlist.name,
                        createdAt = playlist.createdAt,
                        sortOrder = playlist.sortOrder,
                        items = manifestItems,
                    )
                }
                val manifest = BackupManifest(
                    createdAt = System.currentTimeMillis(),
                    appVersionName = BuildConfig.VERSION_NAME,
                    appVersionCode = BuildConfig.VERSION_CODE,
                    playlists = manifestPlaylists,
                )
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(manifestToJson(manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            context.contentResolver.openOutputStream(destination, "wt")?.use { out ->
                FileInputStream(temp).use { input -> input.copyTo(out) }
            } ?: return@withContext Result.failure(IllegalStateException("Ziel konnte nicht geöffnet werden."))

            Result.success(estimate)
        } catch (e: Exception) {
            // Do not delete the user-selected destination file; report the error instead.
            Result.failure(e)
        } finally {
            temp.delete()
            stagedMedia.forEach { it.delete() }
        }
    }

    suspend fun inspectBackup(uri: Uri): RestoreInspection = withContext(Dispatchers.IO) {
        try {
            var manifest: BackupManifest? = null
            var total = 0L
            val entries = mutableMapOf<String, Long>()
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            total += entry.size.coerceAtLeast(0L)
                            entries[entry.name] = entry.size
                            if (entry.name == MANIFEST) {
                                val bytes = zip.readBytes()
                                manifest = parseManifest(String(bytes, Charsets.UTF_8))
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: return@withContext RestoreInspection(BackupManifest(), 0L, "Sicherung kann nicht geöffnet werden.")

            val m = manifest ?: return@withContext RestoreInspection(BackupManifest(), total, "Manifest fehlt oder ist beschädigt.")
            val reason = validateManifest(m, entries.keys)
            RestoreInspection(m, total, reason)
        } catch (e: Exception) {
            RestoreInspection(BackupManifest(), 0L, "Sicherung ist beschädigt oder unvollständig: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    suspend fun restore(
        uri: Uri,
        selectedPlaylistNames: Set<String>,
        conflictResolver: (String) -> PlaylistRepository.RestoreConflict,
        onProgress: (BackupProgress) -> Unit = {},
    ): Result<RestoreResult> = withContext(Dispatchers.IO) {
        val inspection = inspectBackup(uri)
        val manifest = inspection.manifest
        if (inspection.invalidReason != null) {
            return@withContext Result.failure(IllegalStateException(inspection.invalidReason))
        }
        val selected = manifest.playlists.filter { it.name in selectedPlaylistNames }
        if (selected.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Keine Playlist zur Wiederherstellung ausgewählt."))

        val targetDir = File(context.filesDir, "restored_media").apply { mkdirs() }
        val stagingDir = File(context.cacheDir, "restore_${System.currentTimeMillis()}").apply { mkdirs() }
        val copiedFiles = mutableListOf<File>()
        var restoredPlaylists = 0
        var restoredItems = 0
        var skipped = 0
        val messages = mutableListOf<String>()

        try {
            val neededNames = selected.flatMap { it.items.map { item -> item.fileName } }.toSet()
            val extracted = mutableMapOf<String, File>()
            // extract selected media first
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name in neededNames) {
                            val out = File(stagingDir, entry.name.substringAfterLast('/'))
                            FileOutputStream(out).use { fos -> zip.copyTo(fos) }
                            extracted[entry.name] = out
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Sicherung kann nicht geöffnet werden."))

            // verify completeness + checksums before touching DB
            for (playlist in selected) {
                for (item in playlist.items) {
                    val file = extracted[item.fileName] ?: return@withContext Result.failure(
                        IllegalStateException("Sicherung unvollständig: ${item.originalDisplayName.ifBlank { item.title }} fehlt.")
                    )
                    val actual = sha256(file)
                    if (!actual.equals(item.sha256, ignoreCase = true)) {
                        return@withContext Result.failure(IllegalStateException("Sicherung beschädigt: Prüfsumme stimmt nicht für ${item.title}."))
                    }
                }
            }

            val total = selected.sumOf { it.items.size }
            var done = 0
            for (playlist in selected) {
                val conflict = conflictResolver(playlist.name)
                if (conflict == PlaylistRepository.RestoreConflict.SKIP && repository.playlistsSnapshot().any { it.name == playlist.name }) {
                    skipped++
                    messages += "${playlist.name}: übersprungen"
                    done += playlist.items.size
                    onProgress(BackupProgress(done, total, "${playlist.name} übersprungen"))
                    continue
                }

                val restoredEntities = mutableListOf<VideoEntity>()
                for (item in playlist.items) {
                    onProgress(BackupProgress(done, total, "Stelle wieder her: ${item.title}"))
                    val staged = extracted[item.fileName]!!
                    val finalFile = uniqueTargetFile(targetDir, item.originalDisplayName.ifBlank { staged.name })
                    staged.copyTo(finalFile, overwrite = false)
                    copiedFiles += finalFile
                    val localUri = Uri.fromFile(finalFile).toString()
                    restoredEntities += VideoEntity(
                        playlistId = 0L,
                        uri = localUri,
                        title = item.title,
                        durationMs = item.durationMs,
                        sortOrder = item.sortOrder,
                        addedAt = item.addedAt,
                        lastError = null,
                        sizeBytes = finalFile.length(),
                        positionMs = item.positionMs,
                        missing = false,
                        playCount = item.playCount,
                        mediaType = item.mediaType,
                        mimeType = item.mimeType,
                    )
                    done++
                }

                val result = repository.insertPlaylistWithItems(playlist.name, restoredEntities, conflict)
                if (result.restored) {
                    restoredPlaylists++
                    restoredItems += result.importedItems
                    messages += "${result.name}: ${result.importedItems} Medien wiederhergestellt"
                } else {
                    // rollback copied files for this playlist
                    restoredEntities.forEach { entity ->
                        val f = runCatching { File(Uri.parse(entity.uri).path ?: "") }.getOrNull()
                        if (f != null && copiedFiles.contains(f)) { f.delete(); copiedFiles.remove(f) }
                    }
                    skipped++
                    messages += "${playlist.name}: ${result.message ?: "nicht wiederhergestellt"}"
                }
            }

            Result.success(RestoreResult(restoredPlaylists, restoredItems, skipped, messages))
        } catch (e: Exception) {
            // best-effort cleanup of files copied in this failed restore; existing files untouched
            copiedFiles.forEach { runCatching { if (it.exists()) it.delete() } }
            Result.failure(e)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private suspend fun playlistsForIds(ids: List<Long>): List<PlaylistEntity> {
        val all = repository.playlistsSnapshot().associateBy { it.id }
        return ids.mapNotNull { all[it] }
    }

    private data class SourceFile(val tempFile: File, val displayName: String)

    private fun openSourceFile(item: VideoEntity): SourceFile? = runCatching {
        val uri = Uri.parse(item.uri)
        val name = item.uri.substringAfterLast('/').ifBlank { "media" }
        val temp = File.createTempFile("bk_", "_tmp", context.cacheDir)
        when (uri.scheme) {
            "file" -> {
                val src = File(uri.path ?: return null)
                if (!src.exists()) { temp.delete(); return null }
                src.inputStream().use { input -> FileOutputStream(temp).use { output -> input.copyTo(output) } }
            }
            else -> {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(temp).use { output -> input.copyTo(output) }
                } ?: run { temp.delete(); return null }
            }
        }
        if (temp.length() <= 0L) { temp.delete(); return null }
        SourceFile(temp, name)
    }.getOrNull()

    private fun resolveSize(item: VideoEntity): Long {
        if (item.sizeBytes > 0L) return item.sizeBytes
        return runCatching {
            val uri = Uri.parse(item.uri)
            when (uri.scheme) {
                "file" -> File(uri.path ?: return@runCatching 0L).length()
                else -> context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }
        }.getOrDefault(0L)
    }

    private fun extensionFor(item: VideoEntity): String {
        val fromName = item.title.substringAfterLast('.', "").let { if (it.isNotBlank() && it.length <= 5) ".${it.lowercase()}" else "" }
        if (fromName.isNotBlank()) return fromName
        val mime = item.mimeType?.lowercase().orEmpty()
        return when {
            mime.contains("mp3") || mime.contains("mpeg") && item.mediaType == MediaType.AUDIO -> ".mp3"
            mime.contains("m4a") || mime.contains("mp4") && item.mediaType == MediaType.AUDIO -> ".m4a"
            mime.contains("aac") -> ".aac"
            mime.contains("wav") -> ".wav"
            mime.contains("ogg") -> ".ogg"
            mime.contains("flac") -> ".flac"
            mime.contains("mp4") -> ".mp4"
            mime.contains("webm") -> ".webm"
            mime.contains("mkv") -> ".mkv"
            item.mediaType == MediaType.AUDIO -> ".audio"
            else -> ".video"
        }
    }

    private fun sanitize(name: String): String = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(40).ifBlank { "media" }

    private fun uniqueTargetFile(dir: File, displayName: String): File {
        val safe = sanitize(displayName.substringBeforeLast('.')).ifBlank { "media" }
        val ext = displayName.substringAfterLast('.', "").let { if (it.isNotBlank()) ".$it" else ".bin" }
        var candidate = File(dir, "$safe$ext")
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "${safe}_$i$ext")
            i++
        }
        return candidate
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun manifestToJson(manifest: BackupManifest): String {
        val root = JSONObject()
        root.put("format", manifest.format)
        root.put("version", manifest.version)
        root.put("createdAt", manifest.createdAt)
        root.put("appVersionName", manifest.appVersionName)
        root.put("appVersionCode", manifest.appVersionCode)
        val playlists = JSONArray()
        manifest.playlists.forEach { p ->
            val pj = JSONObject()
            pj.put("name", p.name)
            pj.put("createdAt", p.createdAt)
            pj.put("sortOrder", p.sortOrder)
            val items = JSONArray()
            p.items.forEach { i ->
                val ij = JSONObject()
                ij.put("title", i.title)
                ij.put("durationMs", i.durationMs)
                ij.put("sortOrder", i.sortOrder)
                ij.put("addedAt", i.addedAt)
                ij.put("sizeBytes", i.sizeBytes)
                ij.put("positionMs", i.positionMs)
                ij.put("missing", i.missing)
                ij.put("playCount", i.playCount)
                ij.put("mediaType", i.mediaType)
                ij.put("mimeType", i.mimeType)
                ij.put("fileName", i.fileName)
                ij.put("sha256", i.sha256)
                ij.put("originalDisplayName", i.originalDisplayName)
                items.put(ij)
            }
            pj.put("items", items)
            playlists.put(pj)
        }
        root.put("playlists", playlists)
        return root.toString(2)
    }

    fun parseManifest(json: String): BackupManifest {
        val root = JSONObject(json)
        val format = root.optString("format")
        if (format != BackupManifest.FORMAT) throw IllegalArgumentException("Unbekanntes Sicherungsformat.")
        val version = root.optInt("version", 0)
        if (version !in 1..1) throw IllegalArgumentException("Nicht unterstützte Sicherungsversion.")
        val playlists = mutableListOf<BackupManifest.BackupPlaylist>()
        val arr = root.optJSONArray("playlists") ?: JSONArray()
        for (p in 0 until arr.length()) {
            val pj = arr.getJSONObject(p)
            val itemsArr = pj.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<BackupManifest.BackupItem>()
            for (i in 0 until itemsArr.length()) {
                val ij = itemsArr.getJSONObject(i)
                items += BackupManifest.BackupItem(
                    title = ij.optString("title", "Medien"),
                    durationMs = ij.optLong("durationMs", 0L),
                    sortOrder = ij.optLong("sortOrder", (i + 1L) * 1024L),
                    addedAt = ij.optLong("addedAt", 0L),
                    sizeBytes = ij.optLong("sizeBytes", 0L),
                    positionMs = ij.optLong("positionMs", 0L),
                    missing = ij.optBoolean("missing", false),
                    playCount = ij.optInt("playCount", 1),
                    mediaType = ij.optString("mediaType", MediaType.VIDEO),
                    mimeType = ij.optString("mimeType").takeIf { it.isNotBlank() && it != "null" },
                    fileName = ij.optString("fileName"),
                    sha256 = ij.optString("sha256"),
                    originalDisplayName = ij.optString("originalDisplayName", ij.optString("title", "media")),
                )
            }
            playlists += BackupManifest.BackupPlaylist(
                name = pj.optString("name", "Playlist"),
                createdAt = pj.optLong("createdAt", 0L),
                sortOrder = pj.optLong("sortOrder", ((p + 1L) * 1024L)),
                items = items,
            )
        }
        return BackupManifest(
            format = format,
            version = version,
            createdAt = root.optLong("createdAt", 0L),
            appVersionName = root.optString("appVersionName", ""),
            appVersionCode = root.optInt("appVersionCode", 0),
            playlists = playlists,
        )
    }

    private fun validateManifest(manifest: BackupManifest, entryNames: Set<String>): String? {
        if (manifest.playlists.isEmpty()) return "Sicherung enthält keine Playlists."
        for (p in manifest.playlists) {
            if (p.name.isBlank()) return "Sicherung enthält eine Playlist ohne Namen."
            for (i in p.items) {
                if (i.fileName.isBlank()) return "Sicherung ist unvollständig: Dateiname fehlt."
                if (i.sha256.isBlank()) return "Sicherung ist unvollständig: Prüfsumme fehlt."
                if (i.fileName !in entryNames) return "Sicherung ist unvollständig: ${i.title} fehlt."
            }
        }
        return null
    }

    companion object {
        const val MANIFEST = "manifest.json"
    }
}

