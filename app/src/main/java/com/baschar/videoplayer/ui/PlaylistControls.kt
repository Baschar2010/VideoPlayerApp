package com.baschar.videoplayer.ui

import com.baschar.videoplayer.ui.theme.AppTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.baschar.videoplayer.data.PlaylistEntity

/** Compact playlist switcher with create, rename, delete and missing-file check actions. */
@Composable
fun PlaylistSwitcher(
    playlists: List<PlaylistEntity>,
    activePlaylist: PlaylistEntity?,
    videoCount: Int,
    onSwitch: (Long) -> Unit,
    onCreate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onCheckMissing: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = AppTheme.colors.surfaceLow,
        border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { menuOpen = true }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.PlaylistPlay,
                contentDescription = null,
                tint = AppTheme.colors.teal,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AKTIVE PLAYLIST",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.textMuted,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = activePlaylist?.name ?: "Meine Playlist",
                    style = MaterialTheme.typography.titleMedium,
                    color = AppTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$videoCount ${if (videoCount == 1) "Video" else "Videos"} · " +
                        "${playlists.size} ${if (playlists.size == 1) "Playlist" else "Playlists"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.textSecondary,
                )
            }
            Box {
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = "Playlists verwalten",
                    tint = AppTheme.colors.textSecondary,
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    playlists.forEach { playlist ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = playlist.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                if (playlist.id == activePlaylist?.id) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = AppTheme.colors.teal,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlaylistPlay,
                                        contentDescription = null,
                                        tint = AppTheme.colors.textSecondary,
                                    )
                                }
                            },
                            onClick = {
                                menuOpen = false
                                onSwitch(playlist.id)
                            },
                        )
                    }
                    HorizontalDivider(color = AppTheme.colors.outlineSoft)
                    DropdownMenuItem(
                        text = { Text("Neue Playlist") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = AppTheme.colors.teal,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onCreate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Aktive Playlist umbenennen") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = AppTheme.colors.textSecondary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onRename()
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
                        text = { Text("Aktive Playlist löschen", color = AppTheme.colors.red) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = AppTheme.colors.red,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.padding(top = 6.dp))
                Text(
                    text = "Der Name wird nur lokal auf diesem Gerät gespeichert.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.textMuted,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    onConfirm(name.trim())
                },
            ) {
                Text(confirmLabel, color = AppTheme.colors.teal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
fun DeletePlaylistDialog(
    playlistName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playlist löschen?") },
        text = {
            Text(
                "\"$playlistName\" und ihre Einträge werden entfernt. Deine Videodateien " +
                    "werden nicht gelöscht oder verändert. Die letzte verbleibende Playlist " +
                    "kann nicht gelöscht werden.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Löschen", color = AppTheme.colors.red, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
fun MoveToPlaylistDialog(
    videoTitle: String,
    targets: List<PlaylistEntity>,
    onMove: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Video verschieben") },
        text = {
            Column {
                Text(
                    text = "\"$videoTitle\" wird aus der aktuellen Playlist entfernt und an " +
                        "das Ende der gewählten Playlist gesetzt. Die Datei selbst bleibt " +
                        "unverändert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
                Spacer(Modifier.padding(top = 10.dp))
                if (targets.isEmpty()) {
                    Text(
                        text = "Es gibt noch keine andere Playlist. Erstelle zuerst eine neue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.textMuted,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(targets, key = { it.id }) { playlist ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMove(playlist.id) },
                                color = AppTheme.colors.surfaceHigh,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DriveFileMove,
                                        contentDescription = null,
                                        tint = AppTheme.colors.teal,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = playlist.name,
                                        color = AppTheme.colors.textPrimary,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
fun PlayCountDialog(
    videoTitle: String,
    currentCount: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var custom by remember { mutableStateOf("") }
    val customValue = custom.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wiederholungen pro Video") },
        text = {
            Column {
                Text(
                    text = "\u201E$videoTitle\u201C",
                    style = MaterialTheme.typography.titleSmall,
                    color = AppTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.padding(top = 6.dp))
                Text(
                    text = "Wie oft soll dieses eine Video abgespielt werden, bevor die " +
                        "Playlist weitergeht? Die Einstellung gilt nur f\u00FCr dieses Video.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
                Spacer(Modifier.padding(top = 12.dp))
                Text(
                    text = "SCHNELLAUSWAHL",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.textMuted,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayCountChip("1\u00D7", 1, currentCount, onConfirm)
                    PlayCountChip("2\u00D7", 2, currentCount, onConfirm)
                    PlayCountChip("5\u00D7", 5, currentCount, onConfirm)
                    PlayCountChip("10\u00D7", 10, currentCount, onConfirm)
                }
                Spacer(Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = currentCount == 0,
                        onClick = { onConfirm(0) },
                        label = { Text("Unendlich") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.AllInclusive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
                Spacer(Modifier.padding(top = 12.dp))
                OutlinedTextField(
                    value = custom,
                    onValueChange = { value ->
                        custom = value.filter { it.isDigit() }.take(2)
                    },
                    label = { Text("Eigene Anzahl (1\u201310)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.padding(top = 4.dp))
                Text(
                    text = "Tippe eine Zahl von 1 bis 10 ein. 1 = einmal abspielen (keine " +
                        "Extra-Wiederholung), Unendlich = dieses Video l\u00E4uft dauerhaft.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.textMuted,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = customValue != null && customValue in 1..10,
                onClick = { customValue?.let(onConfirm) },
            ) {
                Text("\u00DCbernehmen", color = AppTheme.colors.teal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
private fun PlayCountChip(
    label: String,
    value: Int,
    currentCount: Int,
    onConfirm: (Int) -> Unit,
) {
    FilterChip(
        selected = currentCount == value,
        onClick = { onConfirm(value) },
        label = { Text(label) },
    )
}