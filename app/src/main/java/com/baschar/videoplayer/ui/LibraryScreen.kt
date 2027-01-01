package com.baschar.videoplayer.ui

import com.baschar.videoplayer.ui.theme.AppTheme

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.baschar.videoplayer.VideoPlayerApp
import com.baschar.videoplayer.data.LibraryPrefs
import com.baschar.videoplayer.data.LibrarySortMode
import com.baschar.videoplayer.data.LibraryVideo
import com.baschar.videoplayer.data.MediaStoreVideoSource
import com.baschar.videoplayer.data.PlaylistEntity
import com.baschar.videoplayer.data.filterAndSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-app video gallery backed by MediaStore. Videos are only read; nothing is copied or modified.
 * If the read permission is denied, the existing system pickers remain available as a fallback.
 */
@Composable
fun LibraryScreen(
    existingUris: Set<String>,
    favorites: Set<String>,
    recent: List<LibraryPrefs.RecentItem>,
    playlists: List<PlaylistEntity>,
    activePlaylistId: Long,
    onToggleFavorite: (String) -> Unit,
    onAdd: (List<Uri>) -> Unit,
    onAddToPlaylist: (Long, List<Uri>) -> Unit,
    onOpenSystemGallery: () -> Unit,
    onOpenFiles: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as VideoPlayerApp
    val source = remember { app.container.mediaStoreVideoSource }

    var permissionGranted by remember { mutableStateOf(source.hasPermission()) }
    var permissionDenied by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var videos by remember { mutableStateOf<List<LibraryVideo>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it }
        permissionGranted = granted
        permissionDenied = !granted
    }

    LaunchedEffect(permissionGranted) {
        if (!permissionGranted) return@LaunchedEffect
        loading = true
        videos = withContext(Dispatchers.IO) { source.loadAll() }
        loading = false
    }

    var tab by remember { mutableStateOf(LibraryTab.ALL) }
    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(LibrarySortMode.DATE_ADDED) }
    var ascending by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<LibraryVideo?>(null) }
    val selection = remember { mutableStateMapOf<String, LibraryVideo>() }

    val displayed: List<LibraryVideo> = when (tab) {
        LibraryTab.RECENT -> recent.map { item ->
            LibraryVideo(
                id = 0L,
                uri = Uri.parse(item.uri),
                title = item.title,
                durationMs = 0L,
                sizeBytes = 0L,
                dateAddedSeconds = item.playedAtMs / 1_000L,
            )
        }.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
        LibraryTab.ALL, LibraryTab.FAVORITES -> videos.filterAndSort(
            query = query,
            sortMode = sortMode,
            ascending = ascending,
            favoritesOnly = tab == LibraryTab.FAVORITES,
            favoriteUris = favorites,
        )
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Videogalerie",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AppTheme.colors.textPrimary,
                        )
                        Text(
                            text = "Nur Lesen Â· lokale Dateien Â· keine Cloud",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.textMuted,
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Galerie schlieÃŸen",
                            tint = AppTheme.colors.textSecondary,
                        )
                    }
                }

                if (!permissionGranted) {
                    PermissionContent(
                        denied = permissionDenied,
                        onRequest = {
                            permissionLauncher.launch(MediaStoreVideoSource.requiredPermissions())
                        },
                        onOpenSystemGallery = onOpenSystemGallery,
                        onOpenFiles = onOpenFiles,
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        singleLine = true,
                        placeholder = { Text("Nach Namen suchen") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = AppTheme.colors.textMuted,
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Suche lÃ¶schen",
                                        tint = AppTheme.colors.textMuted,
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = tab == LibraryTab.ALL,
                            onClick = { tab = LibraryTab.ALL },
                            label = { Text("Alle (${videos.size})") },
                        )
                        FilterChip(
                            selected = tab == LibraryTab.FAVORITES,
                            onClick = { tab = LibraryTab.FAVORITES },
                            label = {
                                Text("Favoriten (${videos.count { it.uriString in favorites }})")
                            },
                        )
                        FilterChip(
                            selected = tab == LibraryTab.RECENT,
                            onClick = { tab = LibraryTab.RECENT },
                            label = { Text("Zuletzt") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        Spacer(Modifier.weight(1f))
                        SortMenu(
                            sortMode = sortMode,
                            ascending = ascending,
                            onSortMode = { sortMode = it },
                            onToggleDirection = { ascending = !ascending },
                        )
                    }

                    if (loading) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = AppTheme.colors.teal)
                                Spacer(Modifier.height(10.dp))
                                Text("Videos werden gelesen â€¦", color = AppTheme.colors.textSecondary)
                            }
                        }
                    } else if (displayed.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                modifier = Modifier.padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = null,
                                    tint = AppTheme.colors.textMuted,
                                    modifier = Modifier.size(46.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = when {
                                        query.isNotBlank() -> "Kein Video gefunden."
                                        tab == LibraryTab.FAVORITES ->
                                            "Noch keine Favoriten markiert."
                                        tab == LibraryTab.RECENT ->
                                            "Noch keine zuletzt abgespielten Videos."
                                        else -> "Keine Videos auf diesem GerÃ¤t gefunden."
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AppTheme.colors.textSecondary,
                                )
                                if (tab == LibraryTab.ALL) {
                                    Spacer(Modifier.height(14.dp))
                                    OutlinedButton(onClick = onOpenFiles) {
                                        Text("Aus Dateien auswÃ¤hlen")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 150.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(displayed, key = { it.uriString }) { video ->
                                LibraryVideoCard(
                                    video = video,
                                    selected = video.uriString in selection,
                                    favorite = video.uriString in favorites,
                                    inPlaylist = video.uriString in existingUris,
                                    onOpen = { preview = video },
                                    onToggleSelected = {
                                        if (selection.containsKey(video.uriString)) {
                                            selection.remove(video.uriString)
                                        } else {
                                            selection[video.uriString] = video
                                        }
                                    },
                                    onToggleFavorite = { onToggleFavorite(video.uriString) },
                                )
                            }
                        }
                    }

                    if (selection.isNotEmpty()) {
                        SelectionBar(
                            count = selection.size,
                            playlists = playlists,
                            activePlaylistId = activePlaylistId,
                            onClear = { selection.clear() },
                            onAdd = {
                                onAdd(selection.values.map { it.uri })
                                selection.clear()
                                onClose()
                            },
                            onAddToPlaylist = { targetId ->
                                onAddToPlaylist(targetId, selection.values.map { it.uri })
                                selection.clear()
                                onClose()
                            },
                        )
                    }
                }
            }
        }
    }

    preview?.let { video ->
        VideoPreviewDialog(
            video = video,
            selected = video.uriString in selection,
            favorite = video.uriString in favorites,
            inPlaylist = video.uriString in existingUris,
            onToggleSelected = {
                if (selection.containsKey(video.uriString)) {
                    selection.remove(video.uriString)
                } else {
                    selection[video.uriString] = video
                }
            },
            onToggleFavorite = { onToggleFavorite(video.uriString) },
            onDismiss = { preview = null },
        )
    }
}

private enum class LibraryTab { ALL, FAVORITES, RECENT }

@Composable
private fun PermissionContent(
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenSystemGallery: () -> Unit,
    onOpenFiles: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceLow),
            border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    tint = AppTheme.colors.teal,
                    modifier = Modifier.size(46.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Galerie-Zugriff erlauben",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppTheme.colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "FÃ¼r die eigene Galerie liest die App ausschlieÃŸlich Video-Dateien " +
                        "auf diesem GerÃ¤t. Es wird nichts hochgeladen, kopiert oder verÃ¤ndert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
                if (denied) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Der Zugriff wurde abgelehnt. Du kannst weiterhin die " +
                            "Systemauswahl oder den Dateispeicher verwenden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.red,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRequest) {
                    Text("Zugriff erlauben")
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onOpenSystemGallery) {
                    Text("Systemauswahl verwenden")
                }
                TextButton(onClick = onOpenFiles) {
                    Text("Aus Dateien auswÃ¤hlen")
                }
            }
        }
    }
}

@Composable
private fun SortMenu(
    sortMode: LibrarySortMode,
    ascending: Boolean,
    onSortMode: (LibrarySortMode) -> Unit,
    onToggleDirection: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggleDirection) {
            Icon(
                imageVector = if (ascending) {
                    Icons.Filled.ArrowUpward
                } else {
                    Icons.Filled.ArrowDownward
                },
                contentDescription = if (ascending) "Aufsteigend" else "Absteigend",
                tint = AppTheme.colors.textSecondary,
            )
        }
        Box {
            IconButton(onClick = { open = true }) {
                Icon(
                    imageVector = Icons.Filled.Sort,
                    contentDescription = "Sortieren",
                    tint = AppTheme.colors.textSecondary,
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                sortOptions(sortMode).forEach { (mode, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onSortMode(mode)
                            open = false
                        },
                        trailingIcon = {
                            if (mode == sortMode) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = AppTheme.colors.teal)
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun sortOptions(current: LibrarySortMode): List<Pair<LibrarySortMode, String>> = listOf(
    LibrarySortMode.NAME to "Nach Name",
    LibrarySortMode.DATE_ADDED to "Nach Datum",
    LibrarySortMode.SIZE to "Nach GrÃ¶ÃŸe",
    LibrarySortMode.DURATION to "Nach Dauer",
).sortedBy { if (it.first == current) 0 else 1 }

@Composable
private fun LibraryVideoCard(
    video: LibraryVideo,
    selected: Boolean,
    favorite: Boolean,
    inPlaylist: Boolean,
    onOpen: () -> Unit,
    onToggleSelected: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceLow),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) AppTheme.colors.teal else AppTheme.colors.outlineSoft,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(AppTheme.colors.surfaceHighest),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(video.uri)
                        .videoFrameMillis(1_000L)
                        .crossfade(true)
                        .build(),
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.10f)),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) AppTheme.colors.teal else Color.Black.copy(alpha = 0.55f),
                        )
                        .clickable(onClick = onToggleSelected),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "AusgewÃ¤hlt",
                            tint = AppTheme.colors.onTeal,
                            modifier = Modifier.size(19.dp),
                        )
                    } else {
                        Text(
                            text = "+",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.align(Alignment.TopEnd).size(38.dp),
                ) {
                    Icon(
                        imageVector = if (favorite) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Filled.FavoriteBorder
                        },
                        contentDescription = if (favorite) {
                            "Aus Favoriten entfernen"
                        } else {
                            "Zu Favoriten hinzufÃ¼gen"
                        },
                        tint = if (favorite) AppTheme.colors.red else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (video.durationMs > 0L) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
                        shape = RoundedCornerShape(5.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = formatDuration(video.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }

                if (inPlaylist) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomStart).padding(5.dp),
                        shape = RoundedCornerShape(5.dp),
                        color = AppTheme.colors.teal.copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = "In Playlist",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.onTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(9.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!video.folder.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = AppTheme.colors.textMuted,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = video.folder,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = formatBytes(video.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    playlists: List<PlaylistEntity>,
    activePlaylistId: Long,
    onClear: () -> Unit,
    onAdd: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
) {
    var playlistMenuOpen by remember { mutableStateOf(false) }
    Surface(color = AppTheme.colors.surfaceHigh, tonalElevation = 4.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$count ausgewÃ¤hlt",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.colors.textPrimary,
                )
                TextButton(onClick = onClear) {
                    Text("Auswahl aufheben", color = AppTheme.colors.textMuted)
                }
            }
            Button(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Aktive ($count)")
            }
            Spacer(Modifier.width(8.dp))
            Box {
                OutlinedButton(onClick = { playlistMenuOpen = true }) {
                    Text("In Playlist")
                }
                DropdownMenu(
                    expanded = playlistMenuOpen,
                    onDismissRequest = { playlistMenuOpen = false },
                ) {
                    playlists.forEach { playlist ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    playlist.name +
                                        if (playlist.id == activePlaylistId) " (aktiv)" else "",
                                )
                            },
                            onClick = {
                                playlistMenuOpen = false
                                onAddToPlaylist(playlist.id)
                            },
                        )
                    }
                }            }
        }
    }
}

@Composable
private fun VideoPreviewDialog(
    video: LibraryVideo,
    selected: Boolean,
    favorite: Boolean,
    inPlaylist: Boolean,
    onToggleSelected: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val exoPlayer = remember(video.uriString) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = AppTheme.colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                if (video.durationMs > 0L) append(formatDuration(video.durationMs))
                                if (video.sizeBytes > 0L) {
                                    if (isNotEmpty()) append(" Â· ")
                                    append(formatBytes(video.sizeBytes))
                                }
                                if (!video.folder.isNullOrBlank()) {
                                    if (isNotEmpty()) append(" Â· ")
                                    append(video.folder)
                                }
                            }.ifBlank { "Lokale Vorschau" },
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.textMuted,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "SchlieÃŸen", tint = AppTheme.colors.textPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = true
                                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                                player = exoPlayer
                            }
                        },
                        update = { view -> if (view.player !== exoPlayer) view.player = exoPlayer },
                        onRelease = { view -> view.player = null },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    if (inPlaylist) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = AppTheme.colors.teal,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Dieses Video ist bereits in der Playlist.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppTheme.colors.textSecondary,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = onToggleFavorite, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (favorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Filled.FavoriteBorder
                                },
                                contentDescription = null,
                                tint = if (favorite) AppTheme.colors.red else AppTheme.colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (favorite) "Favorit" else "Favorisieren")
                        }
                        Button(onClick = onToggleSelected, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (selected) Icons.Filled.Check else Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (selected) "AusgewÃ¤hlt" else "AuswÃ¤hlen")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Die Vorschau nutzt einen eigenen Player. Die Hintergrundwiedergabe " +
                            "ist wÃ¤hrend der Galerie pausiert und wird nach dem SchlieÃŸen fortgesetzt.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.textMuted,
                    )
                }
            }
        }
    }
}

