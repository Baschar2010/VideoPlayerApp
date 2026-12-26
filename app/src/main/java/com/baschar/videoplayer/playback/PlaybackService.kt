package com.baschar.videoplayer.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.baschar.videoplayer.MainActivity
import com.baschar.videoplayer.R
import com.baschar.videoplayer.VideoPlayerApp
import com.baschar.videoplayer.data.PlaybackStateStore
import com.baschar.videoplayer.data.PlaylistRepository
import com.baschar.videoplayer.update.UpdateRepository
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Real background playback using Media3's MediaSessionService.
 *
 * The service owns the only ExoPlayer instance. The Activity never creates a second player; it
 * connects a MediaController. This is what makes playback survive Activity recreation, app
 * switches, screen-off and (while the process lives) task removal.
 *
 * Playback state (including position, speed, volume, repeat and shuffle) is stored per playlist,
 * and the current video's position is stored per video row so it can be resumed later.
 */
class PlaybackService : MediaSessionService() {

    private lateinit var playlistRepository: PlaylistRepository
    private lateinit var stateStore: PlaybackStateStore
    private lateinit var updateRepository: UpdateRepository

    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private var persistJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val failedMediaIds = mutableSetOf<String>()

    private var trackedMediaId: Long? = null
    private var trackedPositionMs: Long = 0L
    private var lastPositionWriteAt = 0L
    private var lastActiveMediaId: String? = null

    /** Completed plays per media id in this service session, used for per-video repeat counts. */
    private val completedPlaysByMediaId = mutableMapOf<String, Int>()
    private val repeatInProgressByMediaId = mutableSetOf<String>()

    override fun onCreate() {
        super.onCreate()
        val app = application as VideoPlayerApp
        playlistRepository = app.container.playlistRepository
        stateStore = app.container.playbackStateStore
        updateRepository = app.container.updateRepository

        PlaybackNotification.ensureChannel(this)
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(PlaybackNotification.CHANNEL_ID)
                .setChannelName(R.string.notification_channel_name)
                .setNotificationId(PlaybackNotification.NOTIFICATION_ID)
                .build(),
        )

        val resolvedPlaylistId = runBlocking {
            runCatching {
                playlistRepository.ensureActivePlaylist(stateStore.activePlaylistId())
            }.getOrDefault(stateStore.activePlaylistId())
        }
        stateStore.saveActivePlaylistId(resolvedPlaylistId)
        val snapshot = stateStore.load(resolvedPlaylistId)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
            .apply {
                repeatMode = snapshot.repeatMode
                volume = snapshot.volume
                setPlaybackSpeed(snapshot.speed)
                shuffleModeEnabled = snapshot.shuffle
                addListener(playerListener)
            }

        restorePlaylist(resolvedPlaylistId, snapshot)

        val sessionActivity = buildSessionActivity()
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(sessionCallback)
            .build()

        startPersistenceTicker()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    /**
     * Restores the last active playlist before a controller can connect. This closes the window in
     * which the UI could mutate a playlist that the service has not loaded yet.
     */
    private fun restorePlaylist(
        playlistId: Long,
        snapshot: PlaybackStateStore.Snapshot,
    ) {
        val videos = runBlocking {
            runCatching { playlistRepository.snapshot(playlistId) }.getOrDefault(emptyList())
        }
        if (videos.isEmpty()) return

        val mediaItems = videos.map { it.toMediaItem() }
        val restoredIndex = mediaItems
            .indexOfFirst { it.mediaId == snapshot.lastMediaId?.toString() }
            .takeIf { it >= 0 }
            ?: snapshot.lastIndex.coerceIn(0, mediaItems.lastIndex)

        player.setMediaItems(mediaItems, restoredIndex, snapshot.positionMs)
        player.prepare()
        player.playWhenReady = snapshot.playWhenReady
        trackedMediaId = videos.getOrNull(restoredIndex)?.id
        trackedPositionMs = snapshot.positionMs
        lastActiveMediaId = mediaItems.getOrNull(restoredIndex)?.mediaId
        completedPlaysByMediaId.clear()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            persistState(forceVideoPosition = true)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val previousId = lastActiveMediaId
            val currentId = mediaItem?.mediaId
            lastActiveMediaId = currentId
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                completedPlaysByMediaId.clear()
            }
            persistState(forceVideoPosition = true)
            // Only automatic completion counts. A manual seek/jump (SEEK) must not consume a
            // configured repeat; the user is intentionally choosing another position or video.
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                previousId != null &&
                previousId != currentId
            ) {
                repeatPreviousIfConfigured(previousId)
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
            ) {
                val oldMediaId = oldPosition.mediaItem?.mediaId
                val newMediaId = newPosition.mediaItem?.mediaId
                if (oldMediaId != null && oldMediaId != newMediaId) {
                    completedPlaysByMediaId.remove(oldMediaId)
                }
            }
            persistState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistState()
        }

        override fun onVolumeChanged(volume: Float) {
            persistState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            persistState()
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            persistState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                val mediaId = player.currentMediaItem?.mediaId?.toLongOrNull()
                if (mediaId != null) {
                    failedMediaIds.remove(mediaId.toString())
                    serviceScope.launch { playlistRepository.clearError(mediaId) }
                }
            }
            if (playbackState == Player.STATE_ENDED) {
                persistState(forceVideoPosition = true)
                // A finite/infinite per-video repeat also has to work for the last item, where
                // the playlist does not auto-advance and therefore emits no transition.
                player.currentMediaItem?.mediaId?.let { repeatPreviousIfConfigured(it) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val failedItem = player.currentMediaItem
            val failedId = failedItem?.mediaId?.toLongOrNull()
            val title = failedItem?.mediaMetadata?.title?.toString() ?: "Video"
            val message = readableError(title, error)
            if (failedId != null) {
                failedMediaIds += failedId.toString()
                serviceScope.launch { playlistRepository.setError(failedId, message) }
            }
            persistState(forceVideoPosition = true)

            // A single damaged file must not stop an otherwise valid endless playlist. Skip only
            // items that have not already failed in this service session, preventing loops.
            val itemCount = player.mediaItemCount
            val resumeAfterSkip = player.playWhenReady
            val candidate = PlaybackRules.nextPlayableIndex(
                current = player.currentMediaItemIndex,
                count = itemCount,
                failedMediaIds = failedMediaIds,
                mediaIdAt = { index -> player.getMediaItemAt(index).mediaId },
            )
            if (candidate != null) {
                player.seekTo(candidate, 0L)
                player.prepare()
                player.playWhenReady = resumeAfterSkip
                return
            }
            player.pause()
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        /**
         * Supports system-initiated playback resumption (for example a Bluetooth media button
         * after the app process was killed). No hidden playback is started: Android decides when
         * to call this, and the MediaSession notification remains the visible control surface.
         */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                try {
                    val playlistId = playlistRepository.ensureActivePlaylist(
                        stateStore.activePlaylistId(),
                    )
                    val snapshot = stateStore.load(playlistId)
                    val videos = withContext(Dispatchers.IO) {
                        playlistRepository.snapshot(playlistId)
                    }
                    val items = videos.map { it.toMediaItem() }
                    val index = items
                        .indexOfFirst { it.mediaId == snapshot.lastMediaId?.toString() }
                        .takeIf { it >= 0 }
                        ?: snapshot.lastIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(
                            items,
                            index,
                            snapshot.positionMs,
                        ),
                    )
                } catch (exception: Exception) {
                    future.setException(exception)
                }
            }
            return future
        }
    }

    private fun startPersistenceTicker() {
        if (persistJob?.isActive == true) return
        persistJob = serviceScope.launch {
            while (isActive) {
                persistState()
                delay(PERSIST_INTERVAL_MS)
            }
        }
    }

    private fun persistState(
        commit: Boolean = false,
        forceVideoPosition: Boolean = false,
    ) {
        if (!::player.isInitialized) return
        // The ViewModel updates this value before it replaces the queue when switching playlists.
        val playlistId = stateStore.activePlaylistId()
        val currentItem = player.currentMediaItem
        val snapshot = PlaybackStateStore.Snapshot(
            lastMediaId = currentItem?.mediaId?.toLongOrNull()?.takeIf { it > 0L },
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
        stateStore.save(snapshot, commit = commit, playlistId = playlistId)
        persistCurrentVideoPosition(force = forceVideoPosition)
    }

    /**
     * Writes the position of the current video at most every [POSITION_WRITE_INTERVAL_MS] and on
     * transitions/pauses. This is what enables per-video resume without a database write every
     * two seconds.
     */
    private fun persistCurrentVideoPosition(force: Boolean) {
        val mediaId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val positionMs = player.currentPosition.coerceAtLeast(0L)

        val previousId = trackedMediaId
        if (previousId != null && previousId != mediaId) {
            val previousPosition = trackedPositionMs
            serviceScope.launch { playlistRepository.setPosition(previousId, previousPosition) }
        }

        trackedMediaId = mediaId
        trackedPositionMs = positionMs

        val now = SystemClock.elapsedRealtime()
        if (force || now - lastPositionWriteAt >= POSITION_WRITE_INTERVAL_MS) {
            lastPositionWriteAt = now
            serviceScope.launch { playlistRepository.setPosition(mediaId, positionMs) }
        }
    }

    /**
     * Per-video repeat. When a video finishes, look up its configured play count:
     *   - 1 -> normal playlist advance (nothing to do)
     *   - 2..10 -> seek back until it has played that many times
     *   - 0 -> repeat forever
     * Only the position/timeline changes; the media file and the playlist are untouched.
     */
    private fun repeatPreviousIfConfigured(mediaIdString: String) {
        val mediaId = mediaIdString.toLongOrNull() ?: return
        if (repeatInProgressByMediaId.contains(mediaIdString)) return
        repeatInProgressByMediaId += mediaIdString
        serviceScope.launch {
            val configured = runCatching {
                playlistRepository.getById(mediaId)?.playCount ?: 1
            }.getOrDefault(1)
            if (configured <= 1) {
                completedPlaysByMediaId.remove(mediaIdString)
                repeatInProgressByMediaId.remove(mediaIdString)
                return@launch
            }
            val completed = (completedPlaysByMediaId[mediaIdString] ?: 0) + 1
            completedPlaysByMediaId[mediaIdString] = completed
            val shouldRepeat = PlaybackRules.shouldRepeatVideo(configured, completed)
            if (!shouldRepeat) {
                completedPlaysByMediaId.remove(mediaIdString)
                repeatInProgressByMediaId.remove(mediaIdString)
                return@launch
            }
            val index = (0 until player.mediaItemCount).firstOrNull { index ->
                player.getMediaItemAt(index).mediaId == mediaIdString
            }
            if (index == null) {
                repeatInProgressByMediaId.remove(mediaIdString)
                return@launch
            }
            val resume = player.playWhenReady || player.playbackState == Player.STATE_ENDED
            player.seekTo(index, 0L)
            player.prepare()
            player.playWhenReady = resume
            repeatInProgressByMediaId.remove(mediaIdString)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistState(commit = true, forceVideoPosition = true)
        // Keep the foreground service alive while audio/video is playing. If the user removed a
        // paused task, release resources; the state was persisted for the next launch.
        if (!player.isPlaying) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        persistState(commit = true, forceVideoPosition = true)
        persistJob?.cancel()
        serviceScope.cancel()
        mediaSession?.release()
        mediaSession = null
        if (::player.isInitialized) {
            player.removeListener(playerListener)
            player.release()
        }
        super.onDestroy()
    }

    private fun buildSessionActivity(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags = flags or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getActivity(this, 0, intent, flags)
    }

    private fun readableError(title: String, error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        -> "$title: Datei ist nicht mehr verfügbar oder nicht lesbar."

        PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
            "$title: Keine Leseberechtigung mehr. Bitte das Video erneut hinzufügen."

        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        -> "$title: Dieses Format wird auf diesem Gerät nicht unterstützt."

        else -> "$title: Wiedergabefehler (${error.errorCodeName})."
    }

    companion object {
        private const val PERSIST_INTERVAL_MS = 2_000L
        private const val POSITION_WRITE_INTERVAL_MS = 8_000L
    }
}
