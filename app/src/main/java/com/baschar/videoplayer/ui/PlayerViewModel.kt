package com.baschar.videoplayer.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.baschar.videoplayer.VideoPlayerApp
import com.baschar.videoplayer.data.LibraryPrefs
import com.baschar.videoplayer.data.PlaybackStateStore
import com.baschar.videoplayer.data.PlaylistEntity
import com.baschar.videoplayer.data.PlaylistRepository
import com.baschar.videoplayer.data.VideoEntity
import com.baschar.videoplayer.playback.PlaybackRules
import com.baschar.videoplayer.playback.PlaybackService
import com.baschar.videoplayer.playback.toMediaItem
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * UI-side controller. It never creates its own ExoPlayer: all playback state belongs to the
 * MediaSessionService, which keeps running when this ViewModel/Activity is destroyed.
 */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VideoPlayerApp
    private val repository: PlaylistRepository = app.container.playlistRepository
    private val stateStore: PlaybackStateStore = app.container.playbackStateStore
    private val libraryPrefs: LibraryPrefs = app.container.libraryPrefs
    private val backupManager = com.baschar.videoplayer.backup.BackupManager(application, app.container.database, repository)
    private val converter = com.baschar.videoplayer.convert.VideoToMp3Converter(application)

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _activePlaylistId = MutableStateFlow(stateStore.activePlaylistId())
    val activePlaylistId: StateFlow<Long> = _activePlaylistId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val videos: StateFlow<List<VideoEntity>> = _activePlaylistId
        .flatMapLatest { repository.videosFor(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _favorites = MutableStateFlow(libraryPrefs.favorites())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _recent = MutableStateFlow(libraryPrefs.recent())
    val recent: StateFlow<List<LibraryPrefs.RecentItem>> = _recent.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackUiState())
    val playback: StateFlow<PlaybackUiState> = _playback.asStateFlow()

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controllerState: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _convertState = MutableStateFlow(ConvertUiState())
    val convertState: StateFlow<ConvertUiState> = _convertState.asStateFlow()

    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val mainExecutor = ContextCompat.getMainExecutor(application)
    private val sessionToken = SessionToken(
        application,
        ComponentName(application, PlaybackService::class.java),
    )

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var pollJob: Job? = null
    private var lastAudibleVolume = 1f
    private var resumeAfterPreview = false
    private var controllerPlaylistId: Long? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refreshPlaybackState()
        }

        override fun onPlayerError(error: PlaybackException) {
            val title = controller?.currentMediaItem?.mediaMetadata?.title?.toString() ?: "Video"
            _events.trySend(
                "$title konnte nicht abgespielt werden. " +
                    "Das nÃ¤chste verfÃ¼gbare Video wird verwendet.",
            )
            refreshPlaybackState()
        }
    }

    init {
        connect()
        viewModelScope.launch {
            val resolved = repository.ensureActivePlaylist(stateStore.activePlaylistId())
            stateStore.saveActivePlaylistId(resolved)
            _activePlaylistId.value = resolved
        }
        viewModelScope.launch {
            val favoriteUris = libraryPrefs.favorites()
            if (favoriteUris.isNotEmpty()) {
                val favoritesPlaylist = repository.ensureFavoritesPlaylist()
                repository.addUris(favoritesPlaylist.id, favoriteUris.map { Uri.parse(it) })
            }
        }
        viewModelScope.launch {
            videos.collect { refreshPlaybackState() }
        }
    }

    private fun connect() {
        val future = MediaController.Builder(app, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (controllerFuture !== future) {
                    MediaController.releaseFuture(future)
                    return@addListener
                }
                val connected = runCatching { future.get() }.getOrNull()
                if (connected == null) {
                    _playback.value = _playback.value.copy(
                        isConnected = false,
                        connectionError = "Der Player-Dienst konnte nicht verbunden werden.",
                    )
                    controllerFuture = null
                    MediaController.releaseFuture(future)
                    return@addListener
                }
                controller = connected
                _controller.value = connected
                connected.addListener(playerListener)
                refreshPlaybackState()
                startPolling()
                viewModelScope.launch { ensureControllerQueue(connected) }
            },
            mainExecutor,
        )
    }

    fun retryConnection() {
        controller?.removeListener(playerListener)
        controller = null
        _controller.value = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        pollJob?.cancel()
        controllerPlaylistId = null
        _playback.value = PlaybackUiState()
        connect()
    }

    /**
     * The service restores the last playlist synchronously, but a crash can leave the persisted
     * queue and the database out of sync. Comparing media ids is cheap and self-healing.
     */
    private suspend fun ensureControllerQueue(player: MediaController) {
        val playlistId = _activePlaylistId.value
        val expected = repository.snapshot(playlistId)
        val expectedIds = expected.map { it.id.toString() }
        val actualIds = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        if (expectedIds == actualIds) {
            controllerPlaylistId = playlistId
            return
        }
        val snapshot = stateStore.load(playlistId)
        setQueue(player, playlistId, expected, snapshot)
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                refreshPlaybackState()
                delay(POSITION_POLL_MS)
            }
        }
    }

    private fun refreshPlaybackState() {
        val player = controller ?: return
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val item = videos.value.firstOrNull { it.id == currentId }
        val rawDuration = player.duration
        val duration = if (rawDuration > 0L && rawDuration != C.TIME_UNSET) {
            rawDuration
        } else {
            item?.durationMs ?: 0L
        }
        val connected = player.isConnected
        _playback.value = PlaybackUiState(
            isConnected = connected,
            connectionError = if (connected) null else _playback.value.connectionError,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady,
            mediaId = currentId,
            index = player.currentMediaItemIndex.coerceAtLeast(0),
            itemCount = player.mediaItemCount,
            positionMs = if (player.playbackState == Player.STATE_IDLE) {
                0L
            } else {
                player.currentPosition.coerceAtLeast(0L)
            },
            durationMs = duration.coerceAtLeast(0L),
            bufferedPositionMs = if (player.playbackState == Player.STATE_IDLE) {
                0L
            } else {
                player.bufferedPosition.coerceAtLeast(0L)
            },
            repeatMode = player.repeatMode,
            volume = player.volume.coerceIn(0f, 1f),
            playbackState = player.playbackState,
            speed = player.playbackParameters.speed,
            shuffle = player.shuffleModeEnabled,
        )
        if (player.volume > 0f) lastAudibleVolume = player.volume
    }

    // ---------------------------------------------------------------- Videos

    fun addVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (_importState.value.active) return
        val player = controller
        if (player == null || !player.isConnected) {
            _events.trySend("Der Player ist noch nicht bereit. Bitte kurz warten und erneut versuchen.")
            return
        }

        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            _importState.value = ImportUiState(active = true, total = uris.size)
            try {
                val result = repository.addUris(playlistId, uris) { processed, total ->
                    _importState.value = ImportUiState(
                        active = true,
                        processed = processed,
                        total = total,
                    )
                }
                if (result.addedItems.isNotEmpty()) {
                    if (controllerPlaylistId == playlistId) {
                        val wasEmpty = player.mediaItemCount == 0
                        player.addMediaItems(result.addedItems.map { it.toMediaItem() })
                        if (wasEmpty) player.prepare()
                    } else {
                        setQueue(player, playlistId, repository.snapshot(playlistId))
                    }
                }
                val parts = buildList {
                    if (result.added > 0) add("${result.added} hinzugefÃ¼gt")
                    if (result.duplicates > 0) add("${result.duplicates} bereits vorhanden")
                    if (result.failed > 0) add("${result.failed} fehlgeschlagen")
                }
                val message = if (parts.isEmpty()) {
                    "Keine neuen Videos ausgewÃ¤hlt."
                } else {
                    "Playlist: ${parts.joinToString(", ")}."
                }
                _events.send(message)
                if (result.failureMessages.isNotEmpty()) {
                    _events.send(result.failureMessages.first())
                }
            } catch (exception: Exception) {
                _events.send(
                    "Videos konnten nicht hinzugefÃ¼gt werden: " +
                        (exception.message ?: exception.javaClass.simpleName),
                )
            } finally {
                _importState.value = ImportUiState()
                refreshPlaybackState()
            }
        }
    }

    /** Adds one selection to a chosen playlist instead of always using the active one. */
    fun addVideosToPlaylist(playlistId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (_importState.value.active) return
        val player = controller
        viewModelScope.launch {
            _importState.value = ImportUiState(active = true, total = uris.size)
            try {
                val result = repository.addUris(playlistId, uris) { processed, total ->
                    _importState.value = ImportUiState(
                        active = true,
                        processed = processed,
                        total = total,
                    )
                }
                if (result.addedItems.isNotEmpty() && playlistId == _activePlaylistId.value) {
                    if (player != null && player.isConnected &&
                        controllerPlaylistId == playlistId
                    ) {
                        val wasEmpty = player.mediaItemCount == 0
                        player.addMediaItems(result.addedItems.map { it.toMediaItem() })
                        if (wasEmpty) player.prepare()
                    } else if (player != null && player.isConnected) {
                        setQueue(player, playlistId, repository.snapshot(playlistId))
                    }
                }
                val name = playlists.value.firstOrNull { it.id == playlistId }?.name
                    ?: "ausgewählte Playlist"
                val parts = buildList {
                    if (result.added > 0) add("${result.added} hinzugefügt")
                    if (result.duplicates > 0) add("${result.duplicates} bereits vorhanden")
                    if (result.failed > 0) add("${result.failed} fehlgeschlagen")
                }
                _events.send(
                    if (parts.isEmpty()) "Keine neuen Videos ausgewählt."
                    else "Playlist \"$name\": ${parts.joinToString(", ")}.",
                )
                if (result.failureMessages.isNotEmpty()) {
                    _events.send(result.failureMessages.first())
                }
            } catch (exception: Exception) {
                _events.send(
                    "Videos konnten nicht hinzugefügt werden: " +
                        (exception.message ?: exception.javaClass.simpleName),
                )
            } finally {
                _importState.value = ImportUiState()
                refreshPlaybackState()
            }
        }
    }

    fun removeVideo(id: Long) {
        val player = controller ?: return
        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            runCatching {
                val index = player.indexOfMediaId(id)
                repository.remove(id)
                if (index >= 0 && controllerPlaylistId == playlistId) {
                    val lastItem = player.mediaItemCount <= 1
                    player.removeMediaItem(index)
                    if (lastItem) {
                        player.stop()
                        stateStore.save(
                            PlaybackStateStore.Snapshot.empty(),
                            commit = true,
                            playlistId = playlistId,
                        )
                    }
                }
                _events.send("Video aus der Playlist entfernt.")
            }.onFailure {
                _events.send("Video konnte nicht entfernt werden: ${it.message ?: "Unbekannter Fehler"}")
            }
        }
    }

    fun moveVideo(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val player = controller ?: return
        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            runCatching {
                val reordered = repository.move(playlistId, fromIndex, toIndex)
                if (reordered != null) {
                    if (controllerPlaylistId == playlistId) {
                        player.moveMediaItem(fromIndex, toIndex)
                    }
                    _events.send("Reihenfolge aktualisiert.")
                }
            }.onFailure {
                _events.send("Reihenfolge konnte nicht geÃ¤ndert werden: ${it.message ?: "Fehler"}")
            }
        }
    }

    /** Sets the individual repeat count for one video (0 = forever, 1 = once, 2..10 = times). */
    fun setPlayCount(id: Long, count: Int) {
        val clamped = count.coerceIn(
            PlaylistRepository.MIN_PLAY_COUNT,
            PlaylistRepository.MAX_PLAY_COUNT,
        )
        viewModelScope.launch {
            runCatching { repository.setPlayCount(id, clamped) }
                .onSuccess {
                    _events.send(
                        when (clamped) {
                            0 -> "Dieses Video wird unendlich wiederholt."
                            1 -> "Dieses Video wird einmal abgespielt."
                            else -> "Dieses Video wird $clamped-mal abgespielt."
                        },
                    )
                }
                .onFailure {
                    _events.send("Wiederholung konnte nicht gespeichert werden: ${it.message}")
                }
        }
    }

    fun clearPlaylist() {
        val player = controller ?: return
        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            runCatching {
                repository.clear(playlistId)
                if (controllerPlaylistId == playlistId) {
                    player.clearMediaItems()
                    player.stop()
                }
                stateStore.save(
                    PlaybackStateStore.Snapshot.empty(),
                    commit = true,
                    playlistId = playlistId,
                )
                _events.send("Playlist geleert. Die Originaldateien wurden nicht verÃ¤ndert.")
            }.onFailure {
                _events.send("Playlist konnte nicht geleert werden: ${it.message ?: "Fehler"}")
            }
        }
    }

    fun moveVideoToPlaylist(videoId: Long, targetPlaylistId: Long) {
        val player = controller
        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            val result = repository.moveVideoToPlaylist(videoId, targetPlaylistId)
            if (result.success) {
                if (player != null && controllerPlaylistId == playlistId) {
                    val index = player.indexOfMediaId(videoId)
                    if (index >= 0) player.removeMediaItem(index)
                }
                _events.send("Video in die ausgewÃ¤hlte Playlist verschoben.")
            } else {
                _events.send(result.message ?: "Video konnte nicht verschoben werden.")
            }
        }
    }

    fun checkMissingFiles() {
        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            runCatching {
                val result = repository.checkMissing(playlistId)
                _events.send(
                    if (result.missing == 0) {
                        "Alle ${result.checked} Dateien sind weiterhin verfÃ¼gbar."
                    } else {
                        "${result.missing} von ${result.checked} Dateien sind nicht mehr " +
                            "auffindbar. Es wurde nichts gelÃ¶scht."
                    },
                )
            }.onFailure {
                _events.send("PrÃ¼fung fehlgeschlagen: ${it.message ?: "Unbekannter Fehler"}")
            }
        }
    }

    // ------------------------------------------------------------- Playlists

    fun switchPlaylist(playlistId: Long) {
        if (playlistId == _activePlaylistId.value) return
        viewModelScope.launch { activatePlaylist(playlistId) }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            val created = repository.createPlaylist(name)
            if (created == null) {
                _events.send("Bitte einen Namen fÃ¼r die Playlist eingeben.")
                return@launch
            }
            activatePlaylist(created.id)
            _events.send("Playlist \"${created.name}\" erstellt.")
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            val renamed = repository.renamePlaylist(playlistId, name)
            _events.send(
                if (renamed) {
                    "Playlist umbenannt."
                } else {
                    "Bitte einen gÃ¼ltigen Namen eingeben."
                },
            )
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            val active = playlistId == _activePlaylistId.value
            val result = repository.deletePlaylist(playlistId)
            if (!result.deleted) {
                _events.send(result.reason ?: "Playlist konnte nicht gelÃ¶scht werden.")
                return@launch
            }
            if (active) {
                val next = result.nextPlaylistId
                if (next != null) {
                    activatePlaylist(next)
                }
            }
            _events.send("Playlist gelÃ¶scht. Deine Videodateien wurden nicht verÃ¤ndert.")
        }
    }

    private suspend fun activatePlaylist(playlistId: Long) {
        val oldPlaylistId = _activePlaylistId.value
        val player = controller
        if (player != null && controllerPlaylistId == oldPlaylistId) {
            stateStore.save(captureSnapshot(player), commit = true, playlistId = oldPlaylistId)
        }

        stateStore.saveActivePlaylistId(playlistId)
        _activePlaylistId.value = playlistId

        val items = repository.snapshot(playlistId)
        val snapshot = stateStore.load(playlistId)
        if (player != null) {
            setQueue(player, playlistId, items, snapshot)
        }
        refreshPlaybackState()
        val name = playlists.value.firstOrNull { it.id == playlistId }?.name
        _events.send(
            if (name != null) "Playlist \"$name\" ist jetzt aktiv." else "Playlist gewechselt.",
        )
    }

    private fun setQueue(
        player: MediaController,
        playlistId: Long,
        videos: List<VideoEntity>,
        snapshot: PlaybackStateStore.Snapshot = stateStore.load(playlistId),
    ) {
        val mediaItems = videos.map { it.toMediaItem() }
        controllerPlaylistId = playlistId
        if (mediaItems.isEmpty()) {
            player.clearMediaItems()
            player.stop()
            return
        }
        val index = mediaItems
            .indexOfFirst { it.mediaId == snapshot.lastMediaId?.toString() }
            .takeIf { it >= 0 }
            ?: snapshot.lastIndex.coerceIn(0, mediaItems.lastIndex)
        player.setMediaItems(mediaItems, index, snapshot.positionMs)
        player.repeatMode = snapshot.repeatMode
        player.volume = snapshot.volume
        player.setPlaybackSpeed(snapshot.speed)
        player.shuffleModeEnabled = snapshot.shuffle
        player.prepare()
        player.playWhenReady = snapshot.playWhenReady
    }

    private fun captureSnapshot(player: MediaController): PlaybackStateStore.Snapshot =
        PlaybackStateStore.Snapshot(
            lastMediaId = player.currentMediaItem?.mediaId?.toLongOrNull()?.takeIf { it > 0L },
            lastIndex = player.currentMediaItemIndex.coerceAtLeast(0),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            repeatMode = player.repeatMode,
            volume = player.volume,
            playWhenReady = player.playWhenReady &&
                player.playbackState != Player.STATE_ENDED &&
                player.playbackState != Player.STATE_IDLE,
            speed = player.playbackParameters.speed,
            shuffle = player.shuffleModeEnabled,
        )

    // -------------------------------------------------------------- Playback

    fun playItem(id: Long) {
        val player = controller ?: return
        runCatching {
            val video = videos.value.firstOrNull { it.id == id }
            val index = player.indexOfMediaId(id)
            if (index >= 0) {
                if (player.currentMediaItemIndex != index) {
                    player.seekTo(index, resumePositionFor(video))
                } else if (player.currentPosition < RESUME_MIN_POSITION_MS) {
                    player.seekTo(index, resumePositionFor(video))
                }
                player.prepare()
                player.play()
                video?.let {
                    libraryPrefs.recordPlayed(it.uri, it.title)
                    _recent.value = libraryPrefs.recent()
                }
            } else {
                // The database and the controller can only disagree after an interrupted write.
                // Rebuild the controller queue from the durable database once.
                viewModelScope.launch { resyncPlaylist(player) }
            }
        }.onFailure {
            _events.trySend("Video konnte nicht gestartet werden.")
        }
    }

    /**
     * Resume only when the saved position is meaningful and clearly before the end. A finished
     * video starts from the beginning, which is what users expect for re-watching.
     */
    private fun resumePositionFor(video: VideoEntity?): Long {
        if (video == null) return 0L
        val saved = video.positionMs
        if (saved < RESUME_MIN_POSITION_MS) return 0L
        if (video.durationMs > 0L && saved > video.durationMs - RESUME_END_MARGIN_MS) return 0L
        return saved
    }

    fun togglePlayPause() {
        val player = controller ?: return
        runCatching {
            if (player.mediaItemCount == 0) return
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0, 0L)
            }
            if (player.playWhenReady) {
                player.pause()
            } else {
                player.prepare()
                player.play()
            }
        }
    }

    fun next() {
        val player = controller ?: return
        runCatching {
            val count = player.mediaItemCount
            if (count == 0) return
            val target = PlaybackRules.adjacentIndex(
                current = player.currentMediaItemIndex,
                count = count,
                forward = true,
                repeatMode = player.repeatMode,
            ) ?: return
            player.seekTo(target, 0L)
            player.prepare()
        }
    }

    fun previous() {
        val player = controller ?: return
        runCatching {
            val count = player.mediaItemCount
            if (count == 0) return
            if (player.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
                player.seekTo(0L)
                return
            }
            val target = PlaybackRules.adjacentIndex(
                current = player.currentMediaItemIndex,
                count = count,
                forward = false,
                repeatMode = player.repeatMode,
            ) ?: return
            player.seekTo(target, 0L)
            player.prepare()
        }
    }

    fun seekBy(deltaMs: Long) {
        val player = controller ?: return
        val duration = player.duration
        val max = if (duration > 0L && duration != C.TIME_UNSET) duration else Long.MAX_VALUE
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0L, max))
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        runCatching {
            val duration = player.duration
            val max = if (duration > 0L && duration != C.TIME_UNSET) duration else Long.MAX_VALUE
            player.seekTo(positionMs.coerceIn(0L, max))
        }
    }

    fun setVolume(volume: Float) {
        val player = controller ?: return
        val clamped = volume.coerceIn(0f, 1f)
        player.volume = clamped
        if (clamped > 0f) lastAudibleVolume = clamped
    }

    fun toggleMute() {
        val player = controller ?: return
        if (player.volume > 0f) {
            setVolume(0f)
        } else {
            setVolume(lastAudibleVolume.coerceIn(0.05f, 1f))
        }
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        player.repeatMode = PlaybackRules.nextRepeatMode(player.repeatMode)
        stateStore.markRepeatModeChosen(_activePlaylistId.value)
    }

    fun setRepeatMode(mode: Int) {
        controller?.repeatMode = mode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        stateStore.markRepeatModeChosen(_activePlaylistId.value)
    }

    fun toggleShuffle() {
        val player = controller ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun cyclePlaybackSpeed() {
        val current = controller?.playbackParameters?.speed ?: 1f
        val currentIndex = SPEEDS.indexOfFirst { kotlin.math.abs(it - current) < 0.01f }
        val next = SPEEDS[(currentIndex + 1).mod(SPEEDS.size)]
        setPlaybackSpeed(next)
    }

    fun setPlaybackSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed.coerceIn(MIN_SPEED, MAX_SPEED))
    }

    // -------------------------------------------------------------- Subtitles

    fun subtitleChoices(): List<SubtitleChoice> {
        val player = controller ?: return emptyList()
        val tracks = player.currentTracks
        val choices = mutableListOf<SubtitleChoice>()
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
            for (trackIndex in 0 until group.length) {
                if (!group.isTrackSupported(trackIndex)) continue
                val format = group.getTrackFormat(trackIndex)
                choices += SubtitleChoice(
                    groupIndex = groupIndex,
                    trackIndex = trackIndex,
                    label = format.label?.toString()
                        ?: format.language?.toString()
                        ?: "Untertitel ${choices.size + 1}",
                )
            }
        }
        return choices
    }

    fun selectEmbeddedSubtitle(choice: SubtitleChoice?) {
        val player = controller ?: return
        val builder = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, choice == null)
        if (choice == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            builder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex),
            )
        }
        player.trackSelectionParameters = builder.build()
    }

    /**
     * Adds an external subtitle file to the current media item. The file is only referenced, not
     * copied. Embedded subtitle tracks remain selectable through [selectEmbeddedSubtitle].
     */
    fun setExternalSubtitle(uri: Uri?) {
        val player = controller ?: return
        val index = player.currentMediaItemIndex
        val current = player.currentMediaItem ?: return
        val position = player.currentPosition
        val wasPlaying = player.playWhenReady
        val builder = current.buildUpon()
        if (uri == null) {
            builder.setSubtitleConfigurations(emptyList())
        } else {
            val mime = subtitleMimeType(uri)
            builder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(uri)
                        .setMimeType(mime)
                        .setLanguage("und")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build(),
                ),
            )
        }
        player.replaceMediaItem(index, builder.build())
        player.seekTo(position)
        player.prepare()
        player.playWhenReady = wasPlaying
    }

    // -------------------------------------------------------- Favourites/Recent

    fun toggleFavorite(uri: String) {
        val favorite = libraryPrefs.toggleFavorite(uri)
        _favorites.value = libraryPrefs.favorites()
        viewModelScope.launch {
            val favoritesPlaylist = repository.ensureFavoritesPlaylist()
            if (favorite) {
                repository.addUris(favoritesPlaylist.id, listOf(Uri.parse(uri)))
            } else {
                repository.removeUriFromPlaylist(favoritesPlaylist.id, uri)
            }
        }
        _events.trySend(if (favorite) "Zu Favoriten hinzugefügt." else "Aus Favoriten entfernt.")
    }

    // --------------------------------------------------------------- Backup/Restore

    suspend fun estimateBackup(playlistIds: List<Long>) = backupManager.estimate(playlistIds)

    fun backupPlaylists(playlistIds: List<Long>, destination: Uri) {
        if (_backupState.value.running) return
        viewModelScope.launch {
            _backupState.value = BackupUiState(running = true, message = "Sicherung wird vorbereitet...")
            val result = backupManager.createBackup(playlistIds, destination) { progress ->
                _backupState.value = BackupUiState(true, progress.done, progress.total, progress.message)
            }
            _backupState.value = BackupUiState()
            result.onSuccess {
                _events.send("Sicherung erstellt:  Playlist(en),  Medien.")
            }.onFailure {
                _events.send("Sicherung fehlgeschlagen: ")
            }
        }
    }

    suspend fun inspectBackup(uri: Uri) = backupManager.inspectBackup(uri)

    fun restoreBackup(
        uri: Uri,
        selectedNames: Set<String>,
        conflict: com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict,
    ) {
        if (_backupState.value.running) return
        viewModelScope.launch {
            _backupState.value = BackupUiState(running = true, message = "Sicherung wird geprüft...")
            val result = backupManager.restore(uri, selectedNames, conflictResolver = { conflict }) { progress ->
                _backupState.value = BackupUiState(true, progress.done, progress.total, progress.message)
            }
            _backupState.value = BackupUiState()
            result.onSuccess { r ->
                val msg = buildString {
                    append("Wiederhergestellt:  Playlist(en),  Medien.")
                    if (r.skipped > 0) append("  übersprungen.")
                }
                _events.send(msg)
                // refresh active playlist in case it was replaced
                val resolved = repository.ensureActivePlaylist(_activePlaylistId.value)
                if (resolved != _activePlaylistId.value) {
                    activatePlaylist(resolved)
                } else {
                    controller?.let { resyncPlaylist(it) }
                }
            }.onFailure {
                _events.send("Wiederherstellung fehlgeschlagen: ")
            }
        }
    }

    // --------------------------------------------------------------- Convert

    fun convertVideoToMp3(source: Uri, destination: Uri, displayName: String, addToPlaylist: Boolean) {
        if (_convertState.value.running) return
        val playlistId = _activePlaylistId.value
        viewModelScope.launch {
            _convertState.value = ConvertUiState(running = true, percent = 0, message = "MP3 wird erstellt...")
            val temp = File(app.cacheDir, "convert_.mp3")
            val result = converter.convert(source, temp) { percent ->
                _convertState.value = ConvertUiState(true, percent, "MP3 wird erstellt... %")
            }
            if (result.isFailure) {
                temp.delete()
                _convertState.value = ConvertUiState()
                _events.send("Umwandlung fehlgeschlagen: ")
                return@launch
            }
            val copyResult = runCatching {
                app.contentResolver.openOutputStream(destination, "wt")?.use { out ->
                    temp.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Zieldatei konnte nicht geschrieben werden.")
            }
            temp.delete()
            if (copyResult.isFailure) {
                _convertState.value = ConvertUiState()
                _events.send("MP3 konnte nicht gespeichert werden: ")
                return@launch
            }
            if (addToPlaylist) {
                val added = runCatching { repository.addUris(playlistId, listOf(destination)) }
                added.onSuccess { r ->
                    if (r.added > 0) {
                        controller?.let { player ->
                            if (controllerPlaylistId == playlistId) {
                                val wasEmpty = player.mediaItemCount == 0
                                r.addedItems.forEach { player.addMediaItem(it.toMediaItem()) }
                                if (wasEmpty) player.prepare()
                            } else {
                                setQueue(player, playlistId, repository.snapshot(playlistId))
                            }
                        }
                    }
                }
            }
            _convertState.value = ConvertUiState()
            _events.send("MP3 erstellt: ")
        }    }

    // --------------------------------------------------------------- Gallery

    /** Pauses background playback while the gallery preview uses its own temporary player. */
    fun pauseForPreview() {
        val player = controller ?: return
        resumeAfterPreview = player.playWhenReady || player.isPlaying
        if (resumeAfterPreview) player.pause()
    }

    /** Resumes background playback when the gallery closes, if it was playing before. */
    fun resumeAfterPreview() {
        if (!resumeAfterPreview) return
        resumeAfterPreview = false
        controller?.play()
    }

    private suspend fun resyncPlaylist(player: MediaController) {
        val playlistId = _activePlaylistId.value
        val items = repository.snapshot(playlistId)
        setQueue(player, playlistId, items)
    }

    private fun MediaController.indexOfMediaId(id: Long): Int {
        val mediaId = id.toString()
        for (index in 0 until mediaItemCount) {
            if (getMediaItemAt(index).mediaId == mediaId) return index
        }
        return -1
    }

    override fun onCleared() {
        pollJob?.cancel()
        controller?.removeListener(playerListener)
        controller = null
        _controller.value = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    data class SubtitleChoice(
        val groupIndex: Int,
        val trackIndex: Int,
        val label: String,
    )

    companion object {
        private const val POSITION_POLL_MS = 500L
        private const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
        private const val RESUME_MIN_POSITION_MS = 5_000L
        private const val RESUME_END_MARGIN_MS = 10_000L
        private const val MIN_SPEED = 0.5f
        private const val MAX_SPEED = 2f
        val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

        private fun subtitleMimeType(uri: Uri): String = when {
            uri.lastPathSegment?.endsWith(".vtt", ignoreCase = true) == true -> "text/vtt"
            uri.lastPathSegment?.endsWith(".ass", ignoreCase = true) == true -> "text/x-ssa"
            else -> "application/x-subrip"
        }
    }
}





