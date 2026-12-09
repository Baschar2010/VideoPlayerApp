package com.baschar.videoplayer.ui

import androidx.media3.common.Player
import java.text.DateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(milliseconds: Long): String {
    if (milliseconds <= 0L) return "0:00"
    val totalSeconds = milliseconds / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.GERMANY, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.GERMANY, "%d:%02d", minutes, seconds)
    }
}

fun formatPlaylistDuration(milliseconds: Long): String {
    if (milliseconds <= 0L) return "0 Min."
    val minutes = milliseconds / 60_000L
    return when {
        minutes < 1L -> "< 1 Min."
        minutes < 60L -> "$minutes Min."
        else -> {
            val hours = minutes / 60L
            val rest = minutes % 60L
            if (rest == 0L) "$hours Std." else "$hours Std. $rest Min."
        }
    }
}

fun formatDate(milliseconds: Long?): String {
    if (milliseconds == null || milliseconds <= 0L) return "unbekannt"
    return DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.GERMANY)
        .format(Date(milliseconds))
}

fun repeatModeLabel(mode: Int): String = when (mode) {
    Player.REPEAT_MODE_ALL -> "Alle"
    Player.REPEAT_MODE_ONE -> "Eins"
    else -> "Aus"
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "–"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.GERMANY, "%.1f GB", gb)
        mb >= 1.0 -> String.format(Locale.GERMANY, "%.1f MB", mb)
        else -> String.format(Locale.GERMANY, "%.0f KB", kb)
    }
}

fun formatAddedDate(seconds: Long): String =
    if (seconds <= 0L) "unbekannt" else formatDate(seconds * 1_000L)
