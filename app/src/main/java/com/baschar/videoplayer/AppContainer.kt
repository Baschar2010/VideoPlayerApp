package com.baschar.videoplayer

import android.content.Context
import com.baschar.videoplayer.data.AppDatabase
import com.baschar.videoplayer.data.LibraryPrefs
import com.baschar.videoplayer.data.MediaStoreVideoSource
import com.baschar.videoplayer.data.PlaybackStateStore
import com.baschar.videoplayer.data.PlaylistRepository
import com.baschar.videoplayer.update.GitHubReleaseClient
import com.baschar.videoplayer.update.UpdateInstaller
import com.baschar.videoplayer.update.UpdateRepository
import com.baschar.videoplayer.update.UpdateStore

/** Manual dependency container. Kept small and explicit so features stay modular. */
class AppContainer(context: Context) {

    private val applicationContext = context.applicationContext

    val database: AppDatabase = AppDatabase.getInstance(applicationContext)
    val playlistRepository: PlaylistRepository = PlaylistRepository(
        context = applicationContext,
        database = database,
        playlistDao = database.playlistDao(),
        videoDao = database.videoDao(),
    )
    val playbackStateStore: PlaybackStateStore = PlaybackStateStore(applicationContext)
    val libraryPrefs: LibraryPrefs = LibraryPrefs(applicationContext)
    val mediaStoreVideoSource: MediaStoreVideoSource = MediaStoreVideoSource(applicationContext)
    val updateStore: UpdateStore = UpdateStore(applicationContext)
    val updateRepository: UpdateRepository = UpdateRepository(
        client = GitHubReleaseClient(),
        store = updateStore,
    )
    val updateInstaller: UpdateInstaller = UpdateInstaller(applicationContext)
}
