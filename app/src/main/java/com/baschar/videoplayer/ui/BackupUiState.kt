package com.baschar.videoplayer.ui

data class BackupUiState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val message: String = "",
)

data class ConvertUiState(
    val running: Boolean = false,
    val percent: Int = 0,
    val message: String = "",
)
