package com.baschar.videoplayer.ui

import com.baschar.videoplayer.ui.theme.AppTheme
import com.baschar.videoplayer.ui.theme.ThemeMode

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.baschar.videoplayer.data.PlaylistEntity
import com.baschar.videoplayer.data.VideoEntity
import com.baschar.videoplayer.update.ReleaseInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Root screen. All state comes from the ViewModels; this file contains only presentation and
 * user intent, which keeps the playback/update logic testable and the UI replaceable.
 */
@Composable
fun PlayerRoute(
    playerViewModel: PlayerViewModel,
    updateViewModel: UpdateViewModel,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val videos by playerViewModel.videos.collectAsStateWithLifecycle()
    val playlists by playerViewModel.playlists.collectAsStateWithLifecycle()
    val activePlaylistId by playerViewModel.activePlaylistId.collectAsStateWithLifecycle()
    val favorites by playerViewModel.favorites.collectAsStateWithLifecycle()
    val recent by playerViewModel.recent.collectAsStateWithLifecycle()
    val playback by playerViewModel.playback.collectAsStateWithLifecycle()
    val controller by playerViewModel.controllerState.collectAsStateWithLifecycle()
    val importState by playerViewModel.importState.collectAsStateWithLifecycle()
    val backupState by playerViewModel.backupState.collectAsStateWithLifecycle()
    val convertState by playerViewModel.convertState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activePlaylist = playlists.firstOrNull { it.id == activePlaylistId }

    LaunchedEffect(playerViewModel) {
        launch {
            playerViewModel.events.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }
        launch {
            updateViewModel.events.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    // System fallbacks: photo picker (no permission needed) and document picker.
    val galleryVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) playerViewModel.addVideos(uris)
    }
    val filesVideoLauncher = rememberLauncherForActivityResult(OpenVideosContract()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) playerViewModel.addVideos(uris)
    }
    val audioLauncher = rememberLauncherForActivityResult(OpenAudioContract()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) playerViewModel.addVideos(uris)
    }
    val mixedLauncher = rememberLauncherForActivityResult(OpenMixedMediaContract()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) playerViewModel.addVideos(uris)
    }
    val launchGalleryPicker: () -> Unit = {
        galleryVideoLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
        )
    }
    val launchFilesPicker: () -> Unit = { filesVideoLauncher.launch(Unit) }
    val launchAudioPicker: () -> Unit = { audioLauncher.launch(Unit) }
    val launchMixedPicker: () -> Unit = { mixedLauncher.launch(Unit) }

    var showBackupDialog by remember { mutableStateOf(false) }
    var pendingBackupIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restoreInspection by remember { mutableStateOf<com.baschar.videoplayer.backup.BackupManager.RestoreInspection?>(null) }
    var showConvertDialog by remember { mutableStateOf(false) }
    var convertSource by remember { mutableStateOf<Uri?>(null) }
    var convertSourceName by remember { mutableStateOf("audio") }
    val backupCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val ids = pendingBackupIds
        if (uri != null && ids.isNotEmpty()) playerViewModel.backupPlaylists(ids, uri)
        pendingBackupIds = emptyList()
    }
    val restoreOpenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                pendingRestoreUri = uri
                restoreInspection = playerViewModel.inspectBackup(uri)
                showRestoreDialog = true
            }
        }
    }
    val convertPickVideoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            convertSource = uri
            convertSourceName = (uri.lastPathSegment ?: "audio").substringAfterLast('/').substringBeforeLast('.').ifBlank { "audio" }
            showConvertDialog = true
        }
    }
    val convertCreateMp3Launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mpeg")) { dest ->
        val src = convertSource
        if (dest != null && src != null) {
            val name = convertSourceName.ifBlank { "audio" } + ".mp3"
            playerViewModel.convertVideoToMp3(src, dest, name, addToPlaylist = true)
        }
    }

    val uiPrefs = remember {
        context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
    }
    var notificationHintDismissed by rememberSaveable {
        mutableStateOf(uiPrefs.getBoolean(KEY_NOTIFICATION_HINT_DISMISSED, false))
    }
    var notificationsGranted by remember {
        mutableStateOf(hasNotificationPermission(context))
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsGranted = granted
        if (granted) {
            notificationHintDismissed = true
            uiPrefs.edit()
                .putBoolean(KEY_NOTIFICATION_HINT_DISMISSED, true)
                .apply()
        }
    }

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
    var showClearPlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showLibrary by rememberSaveable { mutableStateOf(false) }
    var showCreatePlaylist by rememberSaveable { mutableStateOf(false) }
    var showRenamePlaylist by rememberSaveable { mutableStateOf(false) }
    var showDeletePlaylist by rememberSaveable { mutableStateOf(false) }
    var showSubtitleDialog by rememberSaveable { mutableStateOf(false) }
    var showFullscreen by rememberSaveable { mutableStateOf(false) }
    var moveVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var playCountVideo by remember { mutableStateOf<VideoEntity?>(null) }

    val subtitleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            playerViewModel.setExternalSubtitle(uri)
            scope.launch { snackbarHostState.showSnackbar("Untertiteldatei geladen.") }
        }
    }

    val closeLibrary: () -> Unit = {
        showLibrary = false
        playerViewModel.resumeAfterPreview()
    }
    val openLibrary: () -> Unit = {
        playerViewModel.pauseForPreview()
        showLibrary = true
    }
    val openSystemGalleryFromLibrary: () -> Unit = {
        closeLibrary()
        launchGalleryPicker()
    }
    val openFilesFromLibrary: () -> Unit = {
        closeLibrary()
        launchFilesPicker()
    }

    val release = updateState.release
    LaunchedEffect(updateState.shouldAutoPrompt) {
        if (updateState.shouldAutoPrompt) showUpdateDialog = true
    }
    LaunchedEffect(showUpdateDialog, release) {
        if (showUpdateDialog && release != null) updateViewModel.onPromptShown()
    }

    val showNotificationHint = !notificationsGranted &&
        !notificationHintDismissed &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val currentVideo = videos.firstOrNull { it.id == playback.mediaId }
        ?: videos.getOrNull(playback.index)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = AppTheme.colors.textPrimary,
                    actionIconContentColor = AppTheme.colors.textSecondary,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppTheme.colors.teal),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = AppTheme.colors.onTeal,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "VideoPlayer",
                                style = MaterialTheme.typography.titleLarge,
                                color = AppTheme.colors.textPrimary,
                            )
                            Text(
                                text = "Deine Videos. Offline. Ohne Werbung.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.colors.textMuted,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = openLibrary) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "Videogalerie öffnen",
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Einstellungen",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (release != null) {
                item(key = "update_banner") {
                    UpdateBanner(
                        release = release,
                        onOpen = { showUpdateDialog = true },
                    )
                }
            }

            if (showNotificationHint) {
                item(key = "notification_hint") {
                    NotificationHintCard(
                        onEnable = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(
                                    android.Manifest.permission.POST_NOTIFICATIONS,
                                )
                            }
                        },
                        onDismiss = {
                            notificationHintDismissed = true
                            uiPrefs.edit()
                                .putBoolean(KEY_NOTIFICATION_HINT_DISMISSED, true)
                                .apply()
                        },
                    )
                }
            }

            if (importState.active) {
                item(key = "import_progress") {
                    ImportProgressCard(importState)
                }
            }
            if (backupState.running) {
                item(key = "backup_progress") {
                    ImportProgressCard(ImportUiState(active = true, processed = backupState.done, total = backupState.total))
                }
            }
            if (convertState.running) {
                item(key = "convert_progress") {
                    ImportProgressCard(ImportUiState(active = true, processed = convertState.percent, total = 100))
                }
            }

            item(key = "playlist_switcher") {
                PlaylistSwitcher(
                    playlists = playlists,
                    activePlaylist = activePlaylist,
                    videoCount = videos.size,
                    onSwitch = playerViewModel::switchPlaylist,
                    onCreate = { showCreatePlaylist = true },
                    onRename = { showRenamePlaylist = true },
                    onDelete = { showDeletePlaylist = true },
                    onCheckMissing = playerViewModel::checkMissingFiles,
                )
            }

            if (videos.isEmpty()) {
                item(key = "empty_state") {
                    EmptyState(
                        playlistName = activePlaylist?.name ?: "Meine Playlist",
                        onOpenGallery = openLibrary,
                        onAddFromSystem = launchGalleryPicker,
                        onAddFromFiles = launchFilesPicker,
                        onAddAudio = launchAudioPicker,
                        onAddMixed = launchMixedPicker,
                    )
                }
            } else {
                item(key = "player_card") {
                    PlayerCard(
                        controller = controller,
                        playback = playback,
                        currentVideo = currentVideo,
                        isFavorite = currentVideo?.uri?.let { it in favorites } == true,
                        onTogglePlay = playerViewModel::togglePlayPause,
                        onNext = playerViewModel::next,
                        onPrevious = playerViewModel::previous,
                        onSeek = playerViewModel::seekTo,
                        onVolume = playerViewModel::setVolume,
                        onToggleMute = playerViewModel::toggleMute,
                        onCycleRepeat = playerViewModel::cycleRepeatMode,
                        onToggleShuffle = playerViewModel::toggleShuffle,
                        onCycleSpeed = playerViewModel::cyclePlaybackSpeed,
                        onOpenSubtitles = { showSubtitleDialog = true },
                        onFullscreen = {
                            if (controller != null) showFullscreen = true
                        },
                        onEnterPip = {
                            if (!context.enterPipMode()) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Bild-in-Bild wird von diesem Gerät nicht unterstützt.",
                                    )
                                }
                            }
                        },
                        onToggleFavorite = {
                            currentVideo?.let { playerViewModel.toggleFavorite(it.uri) }
                        },
                    )
                }

                item(key = "playlist_header") {
                    PlaylistHeader(
                        playlistName = activePlaylist?.name ?: "Meine Playlist",
                        count = videos.size,
                        totalDurationMs = videos.sumOf { it.durationMs },
                        onAdd = openLibrary,
                        onAddFromFiles = launchFilesPicker,
                        onAddAudio = launchAudioPicker,
                        onAddMixed = launchMixedPicker,
                        onCheckMissing = playerViewModel::checkMissingFiles,
                        onClear = { showClearPlaylistDialog = true },
                    )
                }

                itemsIndexed(
                    items = videos,
                    key = { _, video -> video.id },
                ) { index, video ->
                    PlaylistItemRow(
                        video = video,
                        index = index,
                        isCurrent = video.id == currentVideo?.id,
                        isFirst = index == 0,
                        isLast = index == videos.lastIndex,
                        isFavorite = video.uri in favorites,
                        onPlay = { playerViewModel.playItem(video.id) },
                        onMoveUp = {
                            if (index > 0) playerViewModel.moveVideo(index, index - 1)
                        },
                        onMoveDown = {
                            if (index < videos.lastIndex) playerViewModel.moveVideo(index, index + 1)
                        },
                        onToggleFavorite = { playerViewModel.toggleFavorite(video.uri) },
                        onMoveToPlaylist = { moveVideo = video },
                        onSetPlayCount = { playCountVideo = video },
                        onRemove = { playerViewModel.removeVideo(video.id) },
                    )
                }

                item(key = "playlist_footer") {
                    Text(
                        text = "Deine Originaldateien bleiben unverändert. Die App speichert nur " +
                            "Verweise auf die ausgewählten Videos. Wischgesten im Player ändern " +
                            "Helligkeit (links) und Lautstärke (rechts), Doppeltippen spult " +
                            "10 Sekunden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.textMuted,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
        }
    }

    if (showLibrary) {
        LibraryScreen(
            existingUris = videos.map { it.uri }.toSet(),
            favorites = favorites,
            recent = recent,
            playlists = playlists,
            activePlaylistId = activePlaylistId,
            onToggleFavorite = playerViewModel::toggleFavorite,
            onAdd = { uris ->
                playerViewModel.addVideos(uris)
                closeLibrary()
            },
            onAddToPlaylist = { targetId, uris ->
                playerViewModel.addVideosToPlaylist(targetId, uris)
                closeLibrary()
            },
            onOpenSystemGallery = openSystemGalleryFromLibrary,
            onOpenFiles = openFilesFromLibrary,
            onClose = closeLibrary,
        )
    }

    val activeController = controller
    if (showFullscreen && activeController != null) {
        FullscreenPlayer(
            controller = activeController,
            playback = playback,
            title = currentVideo?.title ?: "Video",
            isFavorite = currentVideo?.uri?.let { it in favorites } == true,
            onTogglePlay = playerViewModel::togglePlayPause,
            onNext = playerViewModel::next,
            onPrevious = playerViewModel::previous,
            onSeek = playerViewModel::seekTo,
            onVolume = playerViewModel::setVolume,
            onSeekBy = playerViewModel::seekBy,
            onToggleFavorite = {
                currentVideo?.let { playerViewModel.toggleFavorite(it.uri) }
            },
            onClose = { showFullscreen = false },
        )
    }

    if (showSubtitleDialog) {
        SubtitleDialog(
            choices = playerViewModel.subtitleChoices(),
            onSelectEmbedded = { choice ->
                playerViewModel.selectEmbeddedSubtitle(choice)
                showSubtitleDialog = false
            },
            onPickFile = {
                showSubtitleDialog = false
                subtitleLauncher.launch(
                    arrayOf(
                        "application/x-subrip",
                        "text/vtt",
                        "text/plain",
                        "application/octet-stream",
                        "text/*",
                    ),
                )
            },
            onRemoveExternal = {
                playerViewModel.setExternalSubtitle(null)
                showSubtitleDialog = false
            },
            onDismiss = { showSubtitleDialog = false },
        )
    }

    if (showCreatePlaylist) {
        PlaylistNameDialog(
            title = "Neue Playlist",
            initialName = "",
            confirmLabel = "Erstellen",
            onConfirm = { name ->
                showCreatePlaylist = false
                playerViewModel.createPlaylist(name)
            },
            onDismiss = { showCreatePlaylist = false },
        )
    }

    if (showRenamePlaylist) {
        PlaylistNameDialog(
            title = "Playlist umbenennen",
            initialName = activePlaylist?.name.orEmpty(),
            confirmLabel = "Speichern",
            onConfirm = { name ->
                showRenamePlaylist = false
                activePlaylist?.let { playerViewModel.renamePlaylist(it.id, name) }
            },
            onDismiss = { showRenamePlaylist = false },
        )
    }

    if (showDeletePlaylist) {
        DeletePlaylistDialog(
            playlistName = activePlaylist?.name ?: "Meine Playlist",
            onConfirm = {
                showDeletePlaylist = false
                activePlaylist?.let { playerViewModel.deletePlaylist(it.id) }
            },
            onDismiss = { showDeletePlaylist = false },
        )
    }

    moveVideo?.let { video ->
        MoveToPlaylistDialog(
            videoTitle = video.title,
            targets = playlists.filter { it.id != activePlaylistId },
            onMove = { targetId ->
                playerViewModel.moveVideoToPlaylist(video.id, targetId)
                moveVideo = null
            },
            onDismiss = { moveVideo = null },
        )
    }

    playCountVideo?.let { video ->
        PlayCountDialog(
            videoTitle = video.title,
            currentCount = video.playCount,
            onConfirm = { count ->
                playerViewModel.setPlayCount(video.id, count)
                playCountVideo = null
            },
            onDismiss = { playCountVideo = null },
        )
    }

    if (showBackupDialog) {
        val selected = remember { mutableStateMapOf<Long, Boolean>() }
        LaunchedEffect(playlists) { playlists.forEach { selected.putIfAbsent(it.id, it.id == activePlaylistId) } }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Playlist sichern") },
            text = {
                Column {
                    Text("W?hle Playlists aus. Die ZIP-Sicherung enth?lt die Mediendateien und Playlist-Daten.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    playlists.forEach { p ->
                        val checked = selected[p.id] == true
                        Row(modifier = Modifier.fillMaxWidth().clickable { selected[p.id] = !checked }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { selected[p.id] = it })
                            Text(p.name)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Vor dem Export wird der Speicherplatz gepr?ft.", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.textMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = playlists.filter { selected[it.id] == true }.map { it.id }
                    if (ids.isEmpty()) return@TextButton
                    pendingBackupIds = ids
                    showBackupDialog = false
                    backupCreateLauncher.launch("VideoPlayer-Backup.zip")
                }) { Text("Sichern") }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (showRestoreDialog) {
        val inspection = restoreInspection
        val selectedNames = remember { mutableStateMapOf<String, Boolean>() }
        LaunchedEffect(inspection) { inspection?.manifest?.playlists?.forEach { selectedNames.putIfAbsent(it.name, true) } }
        var conflict by remember(inspection) { mutableStateOf(com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.RENAME) }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false; pendingRestoreUri = null },
            title = { Text("Sicherung wiederherstellen") },
            text = {
                Column {
                    if (inspection?.invalidReason != null) {
                        Text(inspection.invalidReason, color = AppTheme.colors.red)
                    } else {
                        Text("Enthaltene Playlists:", style = MaterialTheme.typography.bodySmall)
                        inspection?.manifest?.playlists?.forEach { p ->
                            val checked = selectedNames[p.name] == true
                            Row(modifier = Modifier.fillMaxWidth().clickable { selectedNames[p.name] = !checked }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = checked, onCheckedChange = { selectedNames[p.name] = it })
                                Text("${p.name} (${p.items.size} Medien)")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Bei Namenskonflikt:", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.textMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = conflict == com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.RENAME, onClick = { conflict = com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.RENAME }, label = { Text("Umbenennen") })
                            FilterChip(selected = conflict == com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.REPLACE, onClick = { conflict = com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.REPLACE }, label = { Text("Ersetzen") })
                            FilterChip(selected = conflict == com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.SKIP, onClick = { conflict = com.baschar.videoplayer.data.PlaylistRepository.RestoreConflict.SKIP }, label = { Text("?berspringen") })
                        }
                        Text("Ersetzen ?berschreibt nur die gew?hlte Playlist (nach Best?tigung), nicht andere Playlists/Medien.", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.textMuted)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = inspection?.invalidReason == null, onClick = {
                    val uri = pendingRestoreUri ?: return@TextButton
                    val names = inspection?.manifest?.playlists?.filter { selectedNames[it.name] == true }?.map { it.name }?.toSet().orEmpty()
                    showRestoreDialog = false
                    pendingRestoreUri = null
                    if (names.isNotEmpty()) {
                        playerViewModel.restoreBackup(uri, names, conflict)
                    }
                }) { Text("Wiederherstellen") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false; pendingRestoreUri = null }) { Text("Abbrechen") } }
        )
    }

    if (showConvertDialog) {
        AlertDialog(
            onDismissRequest = { showConvertDialog = false; convertSource = null },
            title = { Text("Video in MP3 umwandeln") },
            text = { Text("Die Audiospur wird lokal als echte MP3-Datei exportiert. Das Originalvideo bleibt unver?ndert. Du w?hlst danach den Speicherort.") },
            confirmButton = {
                TextButton(onClick = {
                    val name = convertSourceName.ifBlank { "audio" } + ".mp3"
                    showConvertDialog = false
                    convertCreateMp3Launcher.launch(name)
                }) { Text("MP3 speichern") }
            },
            dismissButton = { TextButton(onClick = { showConvertDialog = false; convertSource = null }) { Text("Abbrechen") } }
        )
    }

    if (showSettings) {
        SettingsSheet(
            updateState = updateState,
            lastCheckLabel = updateViewModel.formattedLastCheck(),
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            onDismiss = { showSettings = false },
            onToggleAutoCheck = updateViewModel::setAutoCheckEnabled,
            onCheckNow = updateViewModel::checkNow,
            onShowUpdate = {
                showSettings = false
                showUpdateDialog = true
            },
            onShowPrivacy = {
                showSettings = false
                showPrivacy = true
            },
            onShowLicenses = {
                showSettings = false
                showLicenses = true
            },
            onShowAbout = {
                showSettings = false
                showAbout = true
            },
            onOpenRepository = {
                openUrl(context, "https://github.com/Baschar2010/VideoPlayerApp")
            },
            onBackup = { showBackupDialog = true },
            onRestore = { restoreOpenLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            onConvertToMp3 = { convertPickVideoLauncher.launch(arrayOf("video/*")) },
            backupBusy = backupState.running,
            convertBusy = convertState.running,
        )
    }

    if (showPrivacy) {
        LegalDialog(
            title = "Datenschutz",
            intro = "Kurz und ehrlich: Deine Videos bleiben auf deinem Gerät.",
            sections = LegalTexts.privacy,
            onDismiss = { showPrivacy = false },
        )
    }

    if (showLicenses) {
        LegalDialog(
            title = "Open-Source-Lizenzen",
            intro = "Diese App verwendet ausschließlich frei verfügbare Open-Source-Bibliotheken.",
            sections = LegalTexts.licenses,
            onDismiss = { showLicenses = false },
        )
    }

    if (showAbout) {
        LegalDialog(
            title = "Über VideoPlayer",
            intro = "Version ${updateState.installedVersion} · MIT-Lizenz · Open Source",
            sections = LegalTexts.about,
            onDismiss = { showAbout = false },
        )
    }

    if (showUpdateDialog && release != null) {
        UpdateDialog(
            state = updateState,
            onDismiss = {
                showUpdateDialog = false
                updateViewModel.dismissDialog()
            },
            onOpenRelease = { selected ->
                updateViewModel.openReleasePage(context, selected)
            },
            onSnooze = { selected ->
                showUpdateDialog = false
                updateViewModel.snooze(selected)
            },
            onDownload = updateViewModel::downloadAndVerify,
            onInstall = { updateViewModel.install(context) },
        )
    }

    if (showClearPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showClearPlaylistDialog = false },
            title = { Text("Playlist leeren?") },
            text = {
                Text(
                    "Alle Einträge werden aus der Playlist entfernt. Deine Videodateien werden " +
                        "nicht gelöscht oder verändert.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearPlaylistDialog = false
                        playerViewModel.clearPlaylist()
                    },
                ) {
                    Text("Playlist leeren", color = AppTheme.colors.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearPlaylistDialog = false }) {
                    Text("Abbrechen")
                }
            },
        )
    }
}

@Composable
private fun UpdateBanner(release: ReleaseInfo, onOpen: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (release.critical) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (release.critical) Icons.Filled.WarningAmber else Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = if (release.critical) AppTheme.colors.red else AppTheme.colors.teal,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Update ${release.version} verfügbar",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.colors.textPrimary,
                )
                Text(
                    text = if (release.critical) {
                        "Wichtiges Sicherheitsupdate – bitte aktualisieren."
                    } else {
                        "Neu: Version ${release.version}. Jetzt ansehen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
            }
            TextButton(onClick = onOpen) {
                Text("Ansehen", color = AppTheme.colors.teal, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NotificationHintCard(onEnable: () -> Unit, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHigh),
        border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = AppTheme.colors.amber,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Wiedergabe im Hintergrund steuern",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.colors.textPrimary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Erlaube Benachrichtigungen, damit du Play/Pause, Zurück und Weiter auch " +
                    "bei gesperrtem Bildschirm bedienen kannst.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.textSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Später", color = AppTheme.colors.textMuted)
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onEnable) {
                    Text("Erlauben")
                }
            }
        }
    }
}

@Composable
private fun ImportProgressCard(importState: ImportUiState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHigh),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Videos werden hinzugefügt …",
                style = MaterialTheme.typography.titleSmall,
                color = AppTheme.colors.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            if (importState.total > 0) {
                LinearProgressIndicator(
                    progress = {
                        (importState.processed.toFloat() / importState.total.toFloat())
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = AppTheme.colors.teal,
                    trackColor = AppTheme.colors.surfaceHighest,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${importState.processed.coerceAtMost(importState.total)} von " +
                        "${importState.total} geprüft",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = AppTheme.colors.teal,
                    trackColor = AppTheme.colors.surfaceHighest,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    playlistName: String,
    onOpenGallery: () -> Unit,
    onAddFromSystem: () -> Unit,
    onAddFromFiles: () -> Unit,
    onAddAudio: () -> Unit,
    onAddMixed: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceLow),
        border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(AppTheme.colors.tealDeep, AppTheme.colors.surfaceHighest)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.VideoLibrary,
                    contentDescription = null,
                    tint = AppTheme.colors.textPrimary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "\"$playlistName\" ist noch leer",
                style = MaterialTheme.typography.headlineSmall,
                color = AppTheme.colors.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Öffne die Videogalerie, sieh dir Videos in großer Vorschau an und wähle " +
                    "mehrere gleichzeitig aus. Die Dateien werden nur gelesen, nie kopiert oder " +
                    "verändert.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.textSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onOpenGallery) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Videogalerie öffnen")
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onAddFromSystem) {
                Text("Systemauswahl verwenden")
            }
            TextButton(onClick = onAddFromFiles) {
                Text("Aus Dateien ausw?hlen")
            }
            TextButton(onClick = onAddAudio) {
                Text("MP3/Audio hinzuf?gen")
            }
            TextButton(onClick = onAddMixed) {
                Text("Video + Musik ausw?hlen")
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Videos und MP3 k?nnen in derselben Playlist gemischt werden. Mehrfachauswahl m?glich.",
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.colors.textMuted,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Keine Werbung · kein Konto · keine Cloud",
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.colors.textMuted,
            )
        }
    }
}

@Composable
private fun PlayerCard(
    controller: MediaController?,
    playback: PlaybackUiState,
    currentVideo: VideoEntity?,
    isFavorite: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceLow),
        border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column {
            VideoSurface(
                controller = controller,
                playback = playback,
                onTogglePlay = onTogglePlay,
                onSeekBy = { /* wired from fullscreen/gesture helper */ },
                onVolume = onVolume,
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "JETZT",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.teal,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = currentVideo?.title ?: "Keine Wiedergabe",
                            style = MaterialTheme.typography.titleLarge,
                            color = AppTheme.colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (playback.itemCount > 0) {
                                "Video ${(playback.index + 1).coerceAtMost(playback.itemCount)} von " +
                                    "${playback.itemCount}" +
                                    if (currentVideo != null && currentVideo.durationMs > 0) {
                                        " · ${formatDuration(currentVideo.durationMs)}"
                                    } else {
                                        ""
                                    }
                            } else {
                                "Playlist wird vorbereitet …"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.textSecondary,
                        )
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Filled.FavoriteBorder
                            },
                            contentDescription = if (isFavorite) {
                                "Aus Favoriten entfernen"
                            } else {
                                "Zu Favoriten hinzufügen"
                            },
                            tint = if (isFavorite) AppTheme.colors.red else AppTheme.colors.textMuted,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                SeekBar(
                    playback = playback,
                    onSeek = onSeek,
                )

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrevious, enabled = playback.hasPrevious) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Vorheriges Video",
                            modifier = Modifier.size(30.dp),
                            tint = if (playback.hasPrevious) AppTheme.colors.textPrimary else AppTheme.colors.textMuted,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    FilledIconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(58.dp),
                    ) {
                        if (playback.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = AppTheme.colors.onTeal,
                            )
                        } else {
                            Icon(
                                imageVector = if (playback.isPlaying) {
                                    Icons.Filled.Pause
                                } else {
                                    Icons.Filled.PlayArrow
                                },
                                contentDescription = if (playback.isPlaying) "Pause" else "Abspielen",
                                modifier = Modifier.size(32.dp),
                                tint = AppTheme.colors.onTeal,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onNext, enabled = playback.hasNext) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Nächstes Video",
                            modifier = Modifier.size(30.dp),
                            tint = if (playback.hasNext) AppTheme.colors.textPrimary else AppTheme.colors.textMuted,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = onCycleRepeat,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (playback.repeatMode != Player.REPEAT_MODE_OFF) AppTheme.colors.teal else AppTheme.colors.outlineSoft,
                        ),
                    ) {
                        Icon(
                            imageVector = if (playback.repeatMode == Player.REPEAT_MODE_ONE) {
                                Icons.Filled.RepeatOne
                            } else {
                                Icons.Filled.Repeat
                            },
                            contentDescription = "Wiederholung",
                            tint = if (playback.repeatMode != Player.REPEAT_MODE_OFF) AppTheme.colors.teal else AppTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = repeatModeLabel(playback.repeatMode),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (playback.repeatMode != Player.REPEAT_MODE_OFF) {
                                AppTheme.colors.textPrimary
                            } else {
                                AppTheme.colors.textSecondary
                            },
                        )
                    }
                    ControlChip(
                        icon = Icons.Filled.Shuffle,
                        label = "Zufall",
                        active = playback.shuffle,
                        onClick = onToggleShuffle,
                    )
                    ControlChip(
                        icon = Icons.Filled.FastForward,
                        label = formatSpeed(playback.speed),
                        active = playback.speed != 1f,
                        onClick = onCycleSpeed,
                    )
                    ControlChip(
                        icon = Icons.Filled.Subtitles,
                        label = "Untertitel",
                        active = false,
                        onClick = onOpenSubtitles,
                    )
                    ControlChip(
                        icon = Icons.Filled.Fullscreen,
                        label = "Vollbild",
                        active = false,
                        onClick = onFullscreen,
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        ControlChip(
                            icon = Icons.Filled.PictureInPictureAlt,
                            label = "PiP",
                            active = false,
                            onClick = onEnterPip,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (playback.volume <= 0f) {
                                Icons.Filled.VolumeOff
                            } else {
                                Icons.Filled.VolumeUp
                            },
                            contentDescription = if (playback.volume <= 0f) {
                                "Ton einschalten"
                            } else {
                                "Stummschalten"
                            },
                            tint = AppTheme.colors.textSecondary,
                        )
                    }
                    Slider(
                        value = playback.volume.coerceIn(0f, 1f),
                        onValueChange = onVolume,
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${(playback.volume.coerceIn(0f, 1f) * 100).toInt()} %",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.textMuted,
                        modifier = Modifier.width(42.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        border = BorderStroke(1.dp, if (active) AppTheme.colors.teal else AppTheme.colors.outlineSoft),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) AppTheme.colors.teal else AppTheme.colors.textMuted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) AppTheme.colors.textPrimary else AppTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun VideoSurface(
    controller: MediaController?,
    playback: PlaybackUiState,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f,
        )
    }
    var volumeLevel by remember { mutableFloatStateOf(playback.volume) }
    var gestureLabel by remember { mutableStateOf<String?>(null) }
    var gestureIcon by remember { mutableStateOf<ImageVector?>(null) }

    LaunchedEffect(playback.volume) {
        volumeLevel = playback.volume.coerceIn(0f, 1f)
    }
    LaunchedEffect(gestureLabel) {
        if (gestureLabel != null) {
            delay(900)
            gestureLabel = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black),
    ) {
        if (controller != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setBackgroundColor(android.graphics.Color.BLACK)
                        player = controller
                    }
                },
                update = { view ->
                    if (view.player !== controller) view.player = controller
                },
                onRelease = { view -> view.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(listOf(AppTheme.colors.background, AppTheme.colors.surfaceHighest)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = AppTheme.colors.teal, strokeWidth = 2.dp)
            }
        }

        // Gesture + tap overlay. The native PlayerView has no controls, so app and notification
        // stay consistent. Double-tap left/right seeks; vertical swipes adjust brightness/volume.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTogglePlay() },
                        onDoubleTap = { offset ->
                            when {
                                offset.x < size.width / 3f -> {
                                    onSeekBy(-10_000L)
                                    gestureLabel = "−10 s"
                                    gestureIcon = Icons.Filled.FastRewind
                                }
                                offset.x > size.width * 2f / 3f -> {
                                    onSeekBy(10_000L)
                                    gestureLabel = "+10 s"
                                    gestureIcon = Icons.Filled.FastForward
                                }
                                else -> onTogglePlay()
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    var leftSide = true
                    detectVerticalDragGestures(
                        onDragStart = { offset: Offset ->
                            leftSide = offset.x < size.width / 2f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val delta = -dragAmount / size.height.toFloat()
                            if (leftSide) {
                                brightness = (brightness + delta).coerceIn(0.01f, 1f)
                                activity?.let { act ->
                                    val params = act.window.attributes
                                    params.screenBrightness = brightness
                                    act.window.attributes = params
                                }
                                gestureIcon = Icons.Filled.Brightness6
                                gestureLabel = "Helligkeit ${(brightness * 100).roundToInt()} %"
                            } else {
                                volumeLevel = (volumeLevel + delta).coerceIn(0f, 1f)
                                onVolume(volumeLevel)
                                gestureIcon = if (volumeLevel <= 0f) {
                                    Icons.Filled.VolumeOff
                                } else {
                                    Icons.Filled.VolumeUp
                                }
                                gestureLabel = "Lautstärke ${(volumeLevel * 100).roundToInt()} %"
                            }
                        },
                    )
                },
        )

        gestureLabel?.let { label ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = gestureIcon ?: Icons.Filled.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }
        }

        if (!playback.isPlaying && !playback.isBuffering && controller != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Abspielen",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        if (playback.itemCount > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.55f),
            ) {
                Text(
                    text = "${playback.index + 1} / ${playback.itemCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun FullscreenPlayer(
    controller: MediaController,
    playback: PlaybackUiState,
    title: String,
    isFavorite: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolume: (Float) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context.findActivity()

    DisposableEffect(Unit) {
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val window = activity?.window
        val insetsController = window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    VideoSurface(
                        controller = controller,
                        playback = playback,
                        onTogglePlay = onTogglePlay,
                        onSeekBy = onSeekBy,
                        onVolume = onVolume,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.86f))
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Filled.FavoriteBorder
                                },
                                contentDescription = null,
                                tint = if (isFavorite) AppTheme.colors.red else Color.White,
                            )
                        }
                        TextButton(onClick = onClose) {
                            Text("Vollbild beenden", color = AppTheme.colors.teal)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevious, enabled = playback.hasPrevious) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = "Vorheriges Video",
                                tint = if (playback.hasPrevious) Color.White else AppTheme.colors.textMuted,
                            )
                        }
                        IconButton(onClick = onTogglePlay) {
                            Icon(
                                imageVector = if (playback.isPlaying) {
                                    Icons.Filled.Pause
                                } else {
                                    Icons.Filled.PlayArrow
                                },
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = onNext, enabled = playback.hasNext) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "Nächstes Video",
                                tint = if (playback.hasNext) Color.White else AppTheme.colors.textMuted,
                            )
                        }
                        Slider(
                            value = if (playback.durationMs > 0L) {
                                (playback.positionMs.toFloat() / playback.durationMs.toFloat())
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                            onValueChange = { fraction ->
                                if (playback.durationMs > 0L) {
                                    onSeek((fraction * playback.durationMs).toLong())
                                }
                            },
                            enabled = playback.durationMs > 0L,
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${formatDuration(playback.positionMs)} / " +
                                formatDuration(playback.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleDialog(
    choices: List<PlayerViewModel.SubtitleChoice>,
    onSelectEmbedded: (PlayerViewModel.SubtitleChoice?) -> Unit,
    onPickFile: () -> Unit,
    onRemoveExternal: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Untertitel") },
        text = {
            Column {
                Text(
                    text = "Eingebettete Untertitel werden direkt aus dem Video gelesen. " +
                        "Externe Untertiteldateien (.srt, .vtt, .ass) werden nur referenziert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    item {
                        SubtitleRow(
                            label = "Aus",
                            selected = choices.isEmpty(),
                            onClick = { onSelectEmbedded(null) },
                        )
                    }
                    items(choices.size) { index ->
                        val choice = choices[index]
                        SubtitleRow(
                            label = choice.label,
                            selected = false,
                            onClick = { onSelectEmbedded(choice) },
                        )
                    }
                }
                HorizontalDivider(color = AppTheme.colors.outlineSoft)
                TextButton(onClick = onPickFile) {
                    Text("Untertiteldatei wählen", color = AppTheme.colors.teal)
                }
                TextButton(onClick = onRemoveExternal) {
                    Text("Externen Untertitel entfernen", color = AppTheme.colors.textMuted)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        },
    )
}

@Composable
private fun SubtitleRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (selected) AppTheme.colors.surfaceHighest else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Subtitles,
                contentDescription = null,
                tint = if (selected) AppTheme.colors.teal else AppTheme.colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = AppTheme.colors.teal,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SeekBar(playback: PlaybackUiState, onSeek: (Long) -> Unit) {
    val duration = playback.durationMs.coerceAtLeast(0L)
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playback.positionMs, duration, isSeeking) {
        if (!isSeeking && duration > 0L) {
            seekFraction = (playback.positionMs.toFloat() / duration.toFloat())
                .coerceIn(0f, 1f)
        }
    }

    val displayPosition = if (isSeeking && duration > 0L) {
        (seekFraction * duration).toLong()
    } else {
        playback.positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
    }

    Column {
        Slider(
            value = if (isSeeking) seekFraction else {
                if (duration > 0L) {
                    (playback.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
            },
            onValueChange = { value ->
                isSeeking = true
                seekFraction = value
            },
            onValueChangeFinished = {
                if (duration > 0L) onSeek((seekFraction * duration).toLong())
                isSeeking = false
            },
            enabled = duration > 0L,
            valueRange = 0f..1f,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(displayPosition),
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.colors.textSecondary,
            )
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.colors.textMuted,
            )
        }
    }
}

@Composable
private fun PlaylistHeader(
    playlistName: String,
    count: Int,
    totalDurationMs: Long,
    onAdd: () -> Unit,
    onAddFromFiles: () -> Unit,
    onAddAudio: () -> Unit,
    onAddMixed: () -> Unit,
    onCheckMissing: () -> Unit,
    onClear: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlistName,
                style = MaterialTheme.typography.titleLarge,
                color = AppTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$count ${if (count == 1) "Medium" else "Medien"} ? " + formatPlaylistDuration(totalDurationMs),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.textSecondary,
            )
        }
        FilledTonalButton(
            onClick = onAdd,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Hinzufügen")
        }
        Spacer(Modifier.width(4.dp))
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Weitere Optionen",
                    tint = AppTheme.colors.textSecondary,
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Aus Dateien hinzufügen") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = null,
                            tint = AppTheme.colors.textSecondary,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onAddFromFiles()
                    },
                )

                DropdownMenuItem(
                    text = { Text("MP3/Audio hinzuf?gen") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = AppTheme.colors.textSecondary,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onAddAudio()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Video + Musik ausw?hlen") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = AppTheme.colors.textSecondary,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onAddMixed()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Fehlende Dateien prüfen") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = AppTheme.colors.textSecondary,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onCheckMissing()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Playlist leeren") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = AppTheme.colors.red,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onClear()
                    },
                )
            }
        }
    }
}

@Composable
private fun PlaylistItemRow(
    video: VideoEntity,
    index: Int,
    isCurrent: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToPlaylist: () -> Unit,
    onSetPlayCount: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) AppTheme.colors.surfaceHighest else AppTheme.colors.surfaceLow,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrent) AppTheme.colors.teal else AppTheme.colors.outlineSoft,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppTheme.colors.surfaceHighest),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(Uri.parse(video.uri))
                        .videoFrameMillis(1_000L)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (video.durationMs > 0L) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp),
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                    ) {
                        Text(
                            text = formatDuration(video.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCurrent) AppTheme.colors.textPrimary else AppTheme.colors.textPrimary.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isFavorite) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorit",
                            tint = AppTheme.colors.red,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                if (!video.lastError.isNullOrBlank()) {
                    Text(
                        text = video.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.red,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (video.missing) {
                    Text(
                        text = "Datei nicht mehr auffindbar – bitte erneut hinzufügen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.amber,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.textMuted,
                        )
                        if (isCurrent) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "LÄUFT",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.colors.teal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (video.durationMs > 0L) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = formatBytes(video.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.colors.textMuted,
                            )
                        }
                        if (video.playCount != 1) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (video.playCount == 0) "∞" else "${video.playCount}×",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.colors.teal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.width(30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = !isFirst,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = "Nach oben",
                        tint = if (isFirst) AppTheme.colors.textMuted.copy(alpha = 0.35f) else AppTheme.colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = !isLast,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = "Nach unten",
                        tint = if (isLast) AppTheme.colors.textMuted.copy(alpha = 0.35f) else AppTheme.colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Video-Optionen",
                        tint = AppTheme.colors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(if (isFavorite) "Aus Favoriten entfernen" else "Favorisieren")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isFavorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Filled.FavoriteBorder
                                },
                                contentDescription = null,
                                tint = AppTheme.colors.red,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleFavorite()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Wiederholungen festlegen") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = null,
                                tint = AppTheme.colors.textSecondary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onSetPlayCount()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("In andere Playlist verschieben") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DriveFileMove,
                                contentDescription = null,
                                tint = AppTheme.colors.textSecondary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onMoveToPlaylist()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Aus Playlist entfernen", color = AppTheme.colors.red) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = AppTheme.colors.red,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

/** Opens the system document picker with persistable read access for multiple videos. */
private class OpenVideosContract : ActivityResultContract<Unit, List<Uri>>() {

    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clipData = intent.clipData
        return if (clipData != null) {
            (0 until clipData.itemCount).mapNotNull { index -> clipData.getItemAt(index).uri }
        } else {
            listOfNotNull(intent.data)
        }
    }
}

private class OpenAudioContract : ActivityResultContract<Unit, List<Uri>>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("audio/*", "audio/mpeg", "audio/mp3", "audio/mp4", "audio/aac", "audio/x-m4a", "audio/ogg", "audio/wav", "audio/flac"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clipData = intent.clipData
        return if (clipData != null) (0 until clipData.itemCount).mapNotNull { clipData.getItemAt(it).uri } else listOfNotNull(intent.data)
    }
}

private class OpenMixedMediaContract : ActivityResultContract<Unit, List<Uri>>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/*", "audio/*"))
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clipData = intent.clipData
        return if (clipData != null) (0 until clipData.itemCount).mapNotNull { clipData.getItemAt(it).uri } else listOfNotNull(intent.data)
    }
}

private fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun formatSpeed(speed: Float): String {
    val text = if (speed % 1f == 0f) {
        speed.toInt().toString()
    } else {
        String.format(Locale.GERMANY, "%.2f", speed).trimEnd('0').trimEnd(',')
    }
    return "$text×"
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

/** Enters PiP when supported. Returns false instead of crashing on older devices. */
private fun Context.enterPipMode(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val activity = findActivity() ?: return false
    val params = android.app.PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
        .build()
    return runCatching { activity.enterPictureInPictureMode(params) }.getOrDefault(false)
}

private const val KEY_NOTIFICATION_HINT_DISMISSED = "notification_hint_dismissed"
