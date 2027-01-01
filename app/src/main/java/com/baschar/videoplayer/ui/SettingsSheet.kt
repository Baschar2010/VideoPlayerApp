package com.baschar.videoplayer.ui

import com.baschar.videoplayer.ui.theme.AppTheme
import com.baschar.videoplayer.ui.theme.ThemeMode

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun SettingsSheet(
    updateState: UpdateUiState,
    lastCheckLabel: String?,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onShowUpdate: () -> Unit,
    onShowPrivacy: () -> Unit,
    onShowLicenses: () -> Unit,
    onShowAbout: () -> Unit,
    onOpenRepository: () -> Unit,
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
    onConvertToMp3: () -> Unit = {},
    backupBusy: Boolean = false,
    convertBusy: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppTheme.colors.surfaceLow,
        contentColor = AppTheme.colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Einstellungen",
                style = MaterialTheme.typography.headlineSmall,
                color = AppTheme.colors.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Version ${updateState.installedVersion} Â· Open Source Â· MIT",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.textSecondary,
            )

            Spacer(Modifier.height(20.dp))
            SectionLabel("Updates")
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHigh),
                border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Automatisch nach Updates suchen",
                                style = MaterialTheme.typography.titleSmall,
                                color = AppTheme.colors.textPrimary,
                            )
                            Text(
                                text = "TÃ¤glich hÃ¶chstens einmal, nur Ã¼ber GitHub.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.textSecondary,
                            )
                        }
                        Switch(
                            checked = updateState.autoCheckEnabled,
                            onCheckedChange = onToggleAutoCheck,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = lastCheckLabel?.let { "Zuletzt geprÃ¼ft: $it" }
                            ?: "Noch nicht geprÃ¼ft.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.textMuted,
                    )
                    if (updateState.lastError != null) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = updateState.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.amber,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onCheckNow,
                        enabled = !updateState.checking,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        if (updateState.checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AppTheme.colors.onTeal,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (updateState.checking) "PrÃ¼fe â€¦" else "Jetzt prÃ¼fen")
                    }

                    if (updateState.release != null) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onShowUpdate),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    tint = AppTheme.colors.teal,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Update ${updateState.release.version} verfÃ¼gbar",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AppTheme.colors.textPrimary,
                                    )
                                    Text(
                                        text = "Installiert: ${updateState.installedVersion}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppTheme.colors.textSecondary,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = AppTheme.colors.textSecondary,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Updates werden ausschlieÃŸlich von " +
                            "github.com/Baschar2010/VideoPlayerApp geladen und vor der " +
                            "Installation per SHA-256 und App-Signatur geprÃ¼ft. Es gibt keine " +
                            "stille Installation.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.textMuted,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("Sicherung & Werkzeuge")
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHigh),
                border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Playlists sichern und wiederherstellen", style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("ZIP-Sicherung mit echten Mediendateien (Videos/MP3). Funktioniert auch nach Neuinstallation.", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBackup, enabled = !backupBusy) { Text("Sichern") }
                        TextButton(onClick = onRestore, enabled = !backupBusy) { Text("Wiederherstellen") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Video in MP3 umwandeln (lokal, Original bleibt unverändert)", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onConvertToMp3, enabled = !convertBusy) { Text(if (convertBusy) "MP3 wird erstellt…" else "Video in MP3 umwandeln") }
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("Darstellung")
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHigh),
                border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Erscheinungsbild",
                        style = MaterialTheme.typography.titleSmall,
                        color = AppTheme.colors.textPrimary,
                    )
                    Text(
                        text = "Die Auswahl wird lokal gespeichert.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.textSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                            label = { Text("System") },
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                            label = { Text("Hell") },
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { onThemeModeChange(ThemeMode.DARK) },
                            label = { Text("Dunkel") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("Rechtliches & Ãœber")
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHigh),
                border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column {
                    SettingsRow(
                        icon = Icons.Filled.Security,
                        title = "Datenschutz",
                        subtitle = "Was gespeichert wird und was nicht",
                        onClick = onShowPrivacy,
                    )
                    HorizontalDivider(color = AppTheme.colors.outlineSoft)
                    SettingsRow(
                        icon = Icons.Filled.Gavel,
                        title = "Open-Source-Lizenzen",
                        subtitle = "MIT, Apache 2.0 und weitere",
                        onClick = onShowLicenses,
                    )
                    HorizontalDivider(color = AppTheme.colors.outlineSoft)
                    SettingsRow(
                        icon = Icons.Filled.Info,
                        title = "Ãœber die App",
                        subtitle = "Version, Herkunft, Projekt",
                        onClick = onShowAbout,
                    )
                    HorizontalDivider(color = AppTheme.colors.outlineSoft)
                    SettingsRow(
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        title = "GitHub-Projekt Ã¶ffnen",
                        subtitle = "github.com/Baschar2010/VideoPlayerApp",
                        onClick = onOpenRepository,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfaceHighest),
                border = BorderStroke(1.dp, AppTheme.colors.outlineSoft),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = AppTheme.colors.teal,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Keine Werbung, kein Konto, keine Cloud",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppTheme.colors.textPrimary,
                        )
                        Text(
                            text = "Deine Videos und Wiedergabedaten verlassen das GerÃ¤t nicht. " +
                                "Die Update-PrÃ¼fung ist die einzige Verbindung ins Internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = AppTheme.colors.textMuted,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AppTheme.colors.textSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = AppTheme.colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = AppTheme.colors.textMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun LegalDialog(
    title: String,
    intro: String,
    sections: List<LegalTexts.Section>,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = AppTheme.colors.surfaceHigh,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = AppTheme.colors.teal,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AppTheme.colors.textPrimary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = intro,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(sections) { section ->
                        Column {
                            Text(
                                text = section.heading,
                                style = MaterialTheme.typography.titleSmall,
                                color = AppTheme.colors.teal,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.textPrimary.copy(alpha = 0.9f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("SchlieÃŸen", color = AppTheme.colors.teal, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}


