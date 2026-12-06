package com.baschar.videoplayer.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.baschar.videoplayer.data.VideoEntity
import com.baschar.videoplayer.ui.theme.Amber
import com.baschar.videoplayer.ui.theme.Ink
import com.baschar.videoplayer.ui.theme.OutlineSoft
import com.baschar.videoplayer.ui.theme.Red
import com.baschar.videoplayer.ui.theme.SurfaceHigh
import com.baschar.videoplayer.ui.theme.SurfaceHighest
import com.baschar.videoplayer.ui.theme.SurfaceLow
import com.baschar.videoplayer.ui.theme.Teal
import com.baschar.videoplayer.ui.theme.TealDeep
import com.baschar.videoplayer.ui.theme.TextMuted
import com.baschar.videoplayer.ui.theme.TextPrimary
import com.baschar.videoplayer.ui.theme.TextSecondary
import com.baschar.videoplayer.update.ReleaseInfo
import kotlinx.coroutines.launch

/**
 * Root screen. All state comes from the two ViewModels; this file contains only presentation and
 * user intent, which keeps the playback/update logic testable and the UI replaceable.
 */
@Composable
fun PlayerRoute(
    playerViewModel: PlayerViewModel,
    updateViewModel: UpdateViewModel,
) {
    val context = LocalContext.current
    val videos by playerViewModel.videos.collectAsStateWithLifecycle()
    val playback by playerViewModel.playback.collectAsStateWithLifecycle()
    val controller by playerViewModel.controllerState.collectAsStateWithLifecycle()
    val importState by playerViewModel.importState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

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

    // Primary path: the system photo picker shows the gallery and starts in multi-select mode.
    // It needs no storage permission and returns the selected videos in selection order.
    val galleryVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) playerViewModel.addVideos(uris)
    }
    // Secondary path: the document picker for videos that are not indexed by the gallery.
    val filesVideoLauncher = rememberLauncherForActivityResult(OpenVideosContract()) { uris ->
        if (uris.isNotEmpty()) playerViewModel.addVideos(uris)
    }
    val launchGalleryPicker: () -> Unit = {
        galleryVideoLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
        )
    }
    val launchFilesPicker: () -> Unit = { filesVideoLauncher.launch(Unit) }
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
                    titleContentColor = TextPrimary,
                    actionIconContentColor = TextSecondary,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Teal),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Ink,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "VideoPlayer",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Deine Videos. Offline. Ohne Werbung.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                    }
                },
                actions = {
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

            if (videos.isEmpty()) {
                item(key = "empty_state") {
                    EmptyState(
                        onAdd = launchGalleryPicker,
                        onAddFromFiles = launchFilesPicker,
                    )
                }
            } else {
                item(key = "player_card") {
                    PlayerCard(
                        controller = controller,
                        playback = playback,
                        currentVideo = currentVideo,
                        onTogglePlay = playerViewModel::togglePlayPause,
                        onNext = playerViewModel::next,
                        onPrevious = playerViewModel::previous,
                        onSeek = playerViewModel::seekTo,
                        onVolume = playerViewModel::setVolume,
                        onToggleMute = playerViewModel::toggleMute,
                        onCycleRepeat = playerViewModel::cycleRepeatMode,
                    )
                }

                item(key = "playlist_header") {
                    PlaylistHeader(
                        count = videos.size,
                        totalDurationMs = videos.sumOf { it.durationMs },
                        onAdd = launchGalleryPicker,
                        onAddFromFiles = launchFilesPicker,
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
                        onPlay = { playerViewModel.playItem(video.id) },
                        onMoveUp = {
                            if (index > 0) playerViewModel.moveVideo(index, index - 1)
                        },
                        onMoveDown = {
                            if (index < videos.lastIndex) playerViewModel.moveVideo(index, index + 1)
                        },
                        onRemove = { playerViewModel.removeVideo(video.id) },
                    )
                }

                item(key = "playlist_footer") {
                    Text(
                        text = "Deine Originaldateien bleiben unverändert. Die App speichert nur " +
                            "Verweise auf die ausgewählten Videos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            updateState = updateState,
            lastCheckLabel = updateViewModel.formattedLastCheck(),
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
                    Text("Playlist leeren", color = Red)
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
                tint = if (release.critical) Red else Teal,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Update ${release.version} verfügbar",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = if (release.critical) {
                        "Wichtiges Sicherheitsupdate – bitte aktualisieren."
                    } else {
                        "Neu: Version ${release.version}. Jetzt ansehen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            TextButton(onClick = onOpen) {
                Text("Ansehen", color = Teal, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NotificationHintCard(onEnable: () -> Unit, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceHigh),
        border = BorderStroke(1.dp, OutlineSoft),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = Amber,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Wiedergabe im Hintergrund steuern",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Erlaube Benachrichtigungen, damit du Play/Pause, Zurück und Weiter auch " +
                    "bei gesperrtem Bildschirm bedienen kannst.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Später", color = TextMuted)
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
        colors = CardDefaults.cardColors(containerColor = SurfaceHigh),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Videos werden hinzugefügt …",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            if (importState.total > 0) {
                LinearProgressIndicator(
                    progress = {
                        (importState.processed.toFloat() / importState.total.toFloat())
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = Teal,
                    trackColor = SurfaceHighest,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${importState.processed.coerceAtMost(importState.total)} von " +
                        "${importState.total} geprüft",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Teal,
                    trackColor = SurfaceHighest,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit, onAddFromFiles: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceLow),
        border = BorderStroke(1.dp, OutlineSoft),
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
                        Brush.linearGradient(listOf(TealDeep, SurfaceHighest)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.VideoLibrary,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Noch keine Videos",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Wähle mehrere Videos gleichzeitig aus deiner Galerie oder aus dem " +
                    "Dateispeicher. Die Dateien werden nur gelesen, nie kopiert oder verändert.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Videos aus Galerie auswählen")
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onAddFromFiles) {
                Text("Aus Dateien auswählen")
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Mehrfachauswahl möglich · ein Klick zum Hinzufügen",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Keine Werbung · kein Konto · keine Cloud",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun PlayerCard(
    controller: MediaController?,
    playback: PlaybackUiState,
    currentVideo: VideoEntity?,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceLow),
        border = BorderStroke(1.dp, OutlineSoft),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column {
            VideoSurface(
                controller = controller,
                playback = playback,
                onTogglePlay = onTogglePlay,
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "JETZT",
                    style = MaterialTheme.typography.labelSmall,
                    color = Teal,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = currentVideo?.title ?: "Keine Wiedergabe",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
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
                    color = TextSecondary,
                )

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
                    OutlinedButton(
                        onClick = onCycleRepeat,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (playback.repeatMode != Player.REPEAT_MODE_OFF) Teal else OutlineSoft,
                        ),
                    ) {
                        Icon(
                            imageVector = if (playback.repeatMode == Player.REPEAT_MODE_ONE) {
                                Icons.Filled.RepeatOne
                            } else {
                                Icons.Filled.Repeat
                            },
                            contentDescription = "Wiederholung",
                            tint = if (playback.repeatMode != Player.REPEAT_MODE_OFF) Teal else TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Wiederholung: ${repeatModeLabel(playback.repeatMode)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (playback.repeatMode != Player.REPEAT_MODE_OFF) {
                                TextPrimary
                            } else {
                                TextSecondary
                            },
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = onPrevious,
                        enabled = playback.hasPrevious,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Vorheriges Video",
                            modifier = Modifier.size(30.dp),
                            tint = if (playback.hasPrevious) TextPrimary else TextMuted,
                        )
                    }

                    Spacer(Modifier.width(4.dp))
                    FilledIconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(58.dp),
                    ) {
                        if (playback.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = Ink,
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
                                tint = Ink,
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))

                    IconButton(
                        onClick = onNext,
                        enabled = playback.hasNext,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Nächstes Video",
                            modifier = Modifier.size(30.dp),
                            tint = if (playback.hasNext) TextPrimary else TextMuted,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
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
                            tint = TextSecondary,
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
                        color = TextMuted,
                        modifier = Modifier.width(42.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoSurface(
    controller: MediaController?,
    playback: PlaybackUiState,
    onTogglePlay: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black),
    ) {
        if (controller != null) {
            AndroidView(
                factory = { context ->
                    PlayerView(context).apply {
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
                        Brush.linearGradient(listOf(Ink, SurfaceHighest)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Teal, strokeWidth = 2.dp)
            }
        }

        // Transparent tap target: tapping the video toggles playback. The native PlayerView has no
        // controls of its own, so all controls stay consistent between app and notification.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTogglePlay,
                ),
        )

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
                color = TextSecondary,
            )
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun PlaylistHeader(
    count: Int,
    totalDurationMs: Long,
    onAdd: () -> Unit,
    onAddFromFiles: () -> Unit,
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
                text = "Playlist",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Text(
                text = "$count ${if (count == 1) "Video" else "Videos"} · " +
                    formatPlaylistDuration(totalDurationMs),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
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
                    tint = TextSecondary,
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
                            tint = TextSecondary,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onAddFromFiles()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Playlist leeren") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = Red,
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
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) SurfaceHighest else SurfaceLow,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrent) Teal else OutlineSoft,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceHighest),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(Uri.parse(video.uri))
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
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) TextPrimary else TextPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                if (!video.lastError.isNullOrBlank()) {
                    Text(
                        text = video.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Red,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                        if (isCurrent) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "LÄUFT",
                                style = MaterialTheme.typography.labelSmall,
                                color = Teal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.width(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = !isFirst,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = "Nach oben",
                        tint = if (isFirst) TextMuted.copy(alpha = 0.35f) else TextSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = !isLast,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = "Nach unten",
                        tint = if (isLast) TextMuted.copy(alpha = 0.35f) else TextSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Aus Playlist entfernen",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp),
                )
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

private const val KEY_NOTIFICATION_HINT_DISMISSED = "notification_hint_dismissed"
