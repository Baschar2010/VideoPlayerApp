package com.baschar.videoplayer.ui

import com.baschar.videoplayer.update.ReleaseInfo

data class UpdateUiState(
    val installedVersion: String,
    val release: ReleaseInfo? = null,
    val checking: Boolean = false,
    val autoCheckEnabled: Boolean = true,
    val lastCheckedAt: Long? = null,
    val lastError: String? = null,
    val shouldAutoPrompt: Boolean = false,
    val download: UpdateDownloadState = UpdateDownloadState.Idle,
) {
    val updateAvailable: Boolean get() = release != null
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateDownloadState {
        val percent: Int?
            get() = if (totalBytes > 0L) {
                ((downloadedBytes * 100L) / totalBytes).coerceIn(0L, 100L).toInt()
            } else {
                null
            }
    }

    data object Verifying : UpdateDownloadState
    data class Ready(
        val filePath: String,
        val version: String,
    ) : UpdateDownloadState

    data class Error(val message: String) : UpdateDownloadState
}
