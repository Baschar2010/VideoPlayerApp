package com.baschar.videoplayer.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.baschar.videoplayer.VideoPlayerApp
import com.baschar.videoplayer.data.PlaybackStateStore
import com.baschar.videoplayer.data.PlaylistRepository
import com.baschar.videoplayer.data.VideoEntity
import com.baschar.videoplayer.playback.PlaybackService
import com.baschar.videoplayer.playback.PlaybackRules
import com.baschar.videoplayer.playback.toMediaItem
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * UI-side controller. It never creates its own ExoPlayer: all playback state belongs to the
 * MediaSessionService, which keeps running when this ViewModel/Activity is destroyed.
 */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VideoPlayerApp
    private val repository: PlaylistRepository = app.container.playlistRepository
    private val stateStore: PlaybackStateStore = app.container.playbackStateStore

    val videos: StateFlow<List<VideoEntity>> = repository.videos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _playback = MutableStateFlow(PlaybackUiState())
    val playback: StateFlow<PlaybackUiState> = _playback.asStateFlow()

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controllerState: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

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

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refreshPlaybackState()
        }

        override fun onPlayerError(error: PlaybackException) {
            val title = controller?.currentMediaItem?.mediaMetadata?.title?.toString() ?: "Video"
            _events.trySend(
                "$title konnte nicht abgespielt werden. " +
                    "Das nächste verfügbare Video wird verwendet.",
            )
            refreshPlaybackState()
        }
    }

    init {
        connect()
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
        _playback.value = PlaybackUiState()
        connect()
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
        )
        if (player.volume > 0f) lastAudibleVolume = player.volume
    }

    fun addVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (_importState.value.active) return
        val player = controller
        if (player == null || !player.isConnected) {
            _events.trySend("Der Player ist noch nicht bereit. Bitte kurz warten und erneut versuchen.")
            return
        }
        viewModelScope.launch {
            _importState.value = ImportUiState(active = true, total = uris.size)
            try {
                val result = repository.addUris(uris) { processed, total ->
                    _importState.value = ImportUiState(
                        active = true,
                        processed = processed,
                        total = total,
                    )
                }
                if (result.addedItems.isNotEmpty()) {
                    val wasEmpty = player.mediaItemCount == 0
                    player.addMediaItems(result.addedItems.map { it.toMediaItem() })
                    if (wasEmpty) player.prepare()
                }
                val parts = buildList {
                    if (result.added > 0) add("${result.added} hinzugefügt")
                    if (result.duplicates > 0) add("${result.duplicates} bereits vorhanden")
                    if (result.failed > 0) add("${result.failed} fehlgeschlagen")
                }
                val message = if (parts.isEmpty()) {
                    "Keine neuen Videos ausgewählt."
                } else {
                    "Playlist: ${parts.joinToString(", ")}."
                }
                _events.send(message)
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
        viewModelScope.launch {
            runCatching {
                val index = player.indexOfMediaId(id)
                repository.remove(id)
                if (index >= 0) {
                    val lastItem = player.mediaItemCount <= 1
                    player.removeMediaItem(index)
                    if (lastItem) {
                        player.stop()
                        stateStore.save(PlaybackStateStore.Snapshot.empty(), commit = true)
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
        viewModelScope.launch {
            runCatching {
                val reordered = repository.move(fromIndex, toIndex)
                if (reordered != null) {
                    player.moveMediaItem(fromIndex, toIndex)
                    _events.send("Reihenfolge aktualisiert.")
                }
            }.onFailure {
                _events.send("Reihenfolge konnte nicht geändert werden: ${it.message ?: "Fehler"}")
            }
        }
    }

    fun clearPlaylist() {
        val player = controller ?: return
        viewModelScope.launch {
            runCatching {
                repository.clear()
                player.clearMediaItems()
                player.stop()
                stateStore.save(PlaybackStateStore.Snapshot.empty(), commit = true)
                _events.send("Playlist geleert. Die Originaldateien wurden nicht verändert.")
            }.onFailure {
                _events.send("Playlist konnte nicht geleert werden: ${it.message ?: "Fehler"}")
            }
        }
    }

    fun playItem(id: Long) {
        val player = controller ?: return
        runCatching {
            val index = player.indexOfMediaId(id)
            if (index >= 0) {
                if (player.currentMediaItemIndex != index) {
                    player.seekTo(index, 0L)
                }
                player.prepare()
                player.play()
            } else {
                // The database and the controller can only disagree after an interrupted write.
                // Rebuild the controller queue from the durable database once.
                resyncPlaylist(player)
                val retryIndex = player.indexOfMediaId(id)
                if (retryIndex >= 0) {
                    player.seekTo(retryIndex, 0L)
                    player.prepare()
                    player.play()
                }
            }
        }.onFailure {
            _events.trySend("Video konnte nicht gestartet werden.")
        }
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
        stateStore.markRepeatModeChosen()
    }

    fun setRepeatMode(mode: Int) {
        controller?.repeatMode = mode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        stateStore.markRepeatModeChosen()
    }

    private fun resyncPlaylist(player: MediaController) {
        val items = videos.value.map { it.toMediaItem() }
        if (items.isEmpty()) return
        val currentId = player.currentMediaItem?.mediaId
        val position = player.currentPosition
        val wasPlaying = player.playWhenReady
        val index = items.indexOfFirst { it.mediaId == currentId }.coerceAtLeast(0)
        player.setMediaItems(items, index, position)
        player.prepare()
        player.playWhenReady = wasPlaying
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

    companion object {
        private const val POSITION_POLL_MS = 500L
        private const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
    }
}
