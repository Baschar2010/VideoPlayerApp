package com.baschar.videoplayer.ui

import com.baschar.videoplayer.ui.theme.AppTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.baschar.videoplayer.update.ReleaseInfo

/**
 * In-app update prompt. It shows installed vs. new version, release date and changes, and only
 * ever offers a user-confirmed download/install from the official GitHub release. Critical
 * security releases are highlighted explicitly.
 */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onOpenRelease: (ReleaseInfo) -> Unit,
    onSnooze: (ReleaseInfo) -> Unit,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: () -> Unit,
) {
    val release = state.release ?: return
    val download = state.download

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            shape = RoundedCornerShape(26.dp),
            color = AppTheme.colors.surfaceHigh,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = AppTheme.colors.teal,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Ein neues Update ist verfügbar!",
                            style = MaterialTheme.typography.titleLarge,
                            color = AppTheme.colors.textPrimary,
                        )
                        Text(
                            text = release.name.takeIf { it.isNotBlank() && it != release.tag }
                                ?: "VideoPlayer",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.textSecondary,
                        )
                    }
                }

                if (release.critical) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = AppTheme.colors.red,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Wichtiges Sicherheitsupdate – die Installation wird " +
                                    "empfohlen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.textPrimary,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                VersionComparisonCard(
                    installedVersion = state.installedVersion,
                    newVersion = release.version.toString(),
                    publishedAtMillis = release.publishedAtMillis,
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Änderungen",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.colors.textMuted,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(5.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHighest),
                    border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = displayNotes(release.notes),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.textPrimary.copy(alpha = 0.9f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }

                when (download) {
                    is UpdateDownloadState.Downloading -> {
                        val percent = download.percent
                        Spacer(Modifier.height(14.dp))
                        UpdateProgress(
                            title = percent?.let { "Download … $it %" }
                                ?: "Download …",
                        )
                        Spacer(Modifier.height(6.dp))
                        if (percent != null) {
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = AppTheme.colors.teal,
                                trackColor = AppTheme.colors.surfaceHighest,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = AppTheme.colors.teal,
                                trackColor = AppTheme.colors.surfaceHighest,
                            )
                        }
                    }

                    UpdateDownloadState.Verifying -> {
                        Spacer(Modifier.height(14.dp))
                        UpdateProgress(title = "SHA-256 und Signatur werden geprüft …")
                    }

                    is UpdateDownloadState.Ready -> {
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = AppTheme.colors.teal,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "APK ${download.version} geprüft. Android zeigt beim " +
                                    "Installieren eine Bestätigung.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.textSecondary,
                            )
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = AppTheme.colors.red,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = download.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.red,
                            )
                        }
                    }

                    UpdateDownloadState.Idle -> Unit
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (download) {
                        is UpdateDownloadState.Downloading,
                        is UpdateDownloadState.Verifying -> {
                            TextButton(onClick = onDismiss) { Text("Im Hintergrund") }
                        }

                        is UpdateDownloadState.Ready -> {
                            TextButton(onClick = { onSnooze(release) }) { Text("Später") }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = onInstall) {
                                Text("Jetzt installieren")
                            }
                        }

                        is UpdateDownloadState.Error -> {
                            TextButton(onClick = { onOpenRelease(release) }) {
                                Text("GitHub öffnen")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { onDownload(release) }) {
                                Text("Erneut versuchen")
                            }
                        }

                        UpdateDownloadState.Idle -> {
                            TextButton(onClick = { onSnooze(release) }) {
                                Text("Später")
                            }
                            Spacer(Modifier.width(4.dp))
                            OutlinedButton(onClick = { onOpenRelease(release) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Ansehen")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { onDownload(release) }) {
                                Text("Herunterladen")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = AppTheme.colors.textMuted,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Nur von github.com/Baschar2010/VideoPlayerApp · SHA-256- und " +
                            "Signaturprüfung vor der Installation",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionComparisonCard(
    installedVersion: String,
    newVersion: String,
    publishedAtMillis: Long?,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHighest),
        border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VersionBlock(
                    label = "Installiert",
                    version = installedVersion,
                    color = AppTheme.colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppTheme.colors.textMuted,
                )
                VersionBlock(
                    label = "Neu",
                    version = newVersion,
                    color = AppTheme.colors.teal,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Veröffentlicht am ${formatDate(publishedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = AppTheme.colors.textMuted,
            )
        }
    }
}

@Composable
private fun VersionBlock(
    label: String,
    version: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppTheme.colors.textMuted,
        )
        Text(
            text = version,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun UpdateProgress(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = AppTheme.colors.teal,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.textSecondary,
        )
    }
}

/** Hides the machine-readable checksum line from the human-facing changelog. */
internal fun displayNotes(notes: String): String {
    val filtered = notes.lineSequence()
        .filterNot { line ->
            line.trim().matches(Regex("(?i)^(sha-?256|prüfsumme)\\s*[:=].*"))
        }
        .joinToString("\n")
        .trim()
    return when {
        filtered.isBlank() -> "Dieses Release enthält keine weiteren Änderungshinweise."
        filtered.length > 2_000 -> filtered.take(2_000).trimEnd() + " …"
        else -> filtered
    }
}
