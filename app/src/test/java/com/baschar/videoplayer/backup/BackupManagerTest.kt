package com.baschar.videoplayer.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.baschar.videoplayer.data.AppDatabase
import com.baschar.videoplayer.data.MediaType
import com.baschar.videoplayer.data.PlaylistRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupManagerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var database: AppDatabase
    private lateinit var repository: PlaylistRepository
    private lateinit var manager: BackupManager
    private val createdFiles = mutableListOf<File>()

    @Before
    fun setUp() = runTest {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PlaylistRepository(context, database, database.playlistDao(), database.videoDao())
        repository.ensureActivePlaylist(null)
        manager = BackupManager(context, database, repository)
    }

    @After
    fun tearDown() {
        database.close()
        createdFiles.forEach { it.delete() }
    }

    @Test
    fun backupAndRestore_singlePlaylist_preservesOrderAndMetadata() = runTest {
        val p1 = repository.createPlaylist("Reise")!!.id
        val v1 = mediaFile("a.mp4", "video-a")
        val a1 = mediaFile("song.mp3", "audio-a")
        repository.addUris(p1, listOf(Uri.fromFile(v1), Uri.fromFile(a1)))
        val original = repository.snapshot(p1)
        repository.setPosition(original[0].id, 1234L)
        repository.setPlayCount(original[0].id, 3)
        val before = repository.snapshot(p1)

        val backup = tempFile("backup-one.zip")
        val estimate = manager.createBackup(listOf(p1), Uri.fromFile(backup)).getOrThrow()
        assertEquals(1, estimate.playlistCount)
        assertEquals(2, estimate.mediaCount)
        assertTrue(backup.length() > 0L)

        // simulate uninstall/reinstall: fresh DB, no old URIs
        database.close()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = PlaylistRepository(context, database, database.playlistDao(), database.videoDao())
        repository.ensureActivePlaylist(null)
        manager = BackupManager(context, database, repository)

        val inspection = manager.inspectBackup(Uri.fromFile(backup))
        assertNull(inspection.invalidReason)
        assertEquals(1, inspection.manifest.playlists.size)
        assertEquals(listOf("Reise"), inspection.manifest.playlists.map { it.name })

        val result = manager.restore(
            Uri.fromFile(backup),
            setOf("Reise"),
            conflictResolver = { PlaylistRepository.RestoreConflict.RENAME },
        ).getOrThrow()
        assertEquals(1, result.restoredPlaylists)
        assertEquals(2, result.restoredItems)

        val restoredPlaylist = repository.playlistsSnapshot().first { it.name == "Reise" }
        val restored = repository.snapshot(restoredPlaylist.id)
        assertEquals(before.map { it.title }, restored.map { it.title })
        assertEquals(before.map { it.mediaType }, restored.map { it.mediaType })
        assertEquals(before.map { it.playCount }, restored.map { it.playCount })
        assertEquals(before.map { it.positionMs }, restored.map { it.positionMs })
        assertTrue(restored.all { it.uri.startsWith("file:") })
        assertTrue(restored.all { File(Uri.parse(it.uri).path!!).exists() })
        // no dependency on old source paths
        assertTrue(restored.none { it.uri == Uri.fromFile(v1).toString() })
    }

    @Test
    fun restore_conflictStrategies_replaceRenameSkip() = runTest {
        val p = repository.createPlaylist("Mix")!!.id
        repository.addUris(p, listOf(Uri.fromFile(mediaFile("x.mp3", "x"))))
        val backup = tempFile("b.zip")
        manager.createBackup(listOf(p), Uri.fromFile(backup)).getOrThrow()

        // existing conflicting playlist
        val existing = repository.createPlaylist("Mix")!!.id
        repository.addUris(existing, listOf(Uri.fromFile(mediaFile("other.mp3", "other"))))

        manager.restore(Uri.fromFile(backup), setOf("Mix"), conflictResolver = { PlaylistRepository.RestoreConflict.SKIP }).getOrThrow()
        assertEquals(1, repository.snapshot(existing).size)

        manager.restore(Uri.fromFile(backup), setOf("Mix"), conflictResolver = { PlaylistRepository.RestoreConflict.RENAME }).getOrThrow()
        val names = repository.playlistsSnapshot().map { it.name }
        assertTrue(names.contains("Mix (2)"))

        manager.restore(Uri.fromFile(backup), setOf("Mix"), conflictResolver = { PlaylistRepository.RestoreConflict.REPLACE }).getOrThrow()
        val replaced = repository.playlistsSnapshot().first { it.name == "Mix" }
        assertEquals(1, repository.snapshot(replaced.id).size)
        assertTrue(repository.snapshot(replaced.id).single().title.endsWith("x.mp3"))
    }

    @Test
    fun inspectBackup_reportsDamagedOrMissingManifest() = runTest {
        val bad = tempFile("bad.zip")
        ZipOutputStream(FileOutputStream(bad)).use { zip ->
            zip.putNextEntry(ZipEntry("media/x.mp3"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
        }
        val inspection = manager.inspectBackup(Uri.fromFile(bad))
        assertNotNull(inspection.invalidReason)
    }

    @Test
    fun restore_abortsOnIncompleteBackup_withoutImporting() = runTest {
        val p = repository.createPlaylist("A")!!.id
        repository.addUris(p, listOf(Uri.fromFile(mediaFile("a.mp3", "a"))))
        val good = tempFile("good.zip")
        manager.createBackup(listOf(p), Uri.fromFile(good)).getOrThrow()

        // create incomplete backup: manifest says file exists but zip missing it
        val broken = tempFile("broken.zip")
        ZipOutputStream(FileOutputStream(broken)).use { zip ->
            val manifest = manager.inspectBackup(Uri.fromFile(good)).manifest
            zip.putNextEntry(ZipEntry(BackupManager.MANIFEST))
            zip.write(manager.manifestToJson(manifest).toByteArray())
            zip.closeEntry()
            // media entry intentionally missing
        }

        database.close()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = PlaylistRepository(context, database, database.playlistDao(), database.videoDao())
        repository.ensureActivePlaylist(null)
        manager = BackupManager(context, database, repository)

        val beforeCount = repository.playlistsSnapshot().size
        val result = manager.restore(Uri.fromFile(broken), setOf("A"), conflictResolver = { PlaylistRepository.RestoreConflict.RENAME })
        assertTrue(result.isFailure)
        assertEquals(beforeCount, repository.playlistsSnapshot().size)
    }

    private fun mediaFile(name: String, content: String): File {
        val f = File(context.cacheDir, "${System.nanoTime()}_$name")
        f.writeText(content)
        createdFiles += f
        return f
    }

    private fun tempFile(name: String): File {
        val f = File(context.cacheDir, "${System.nanoTime()}_$name")
        createdFiles += f
        return f
    }
}
