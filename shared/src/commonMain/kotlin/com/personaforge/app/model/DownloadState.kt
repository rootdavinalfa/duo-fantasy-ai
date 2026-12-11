package com.personaforge.app.model

import okio.Path

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Running(val downloaded: Long, val total: Long) : DownloadState
    data class Completed(val path: Path) : DownloadState
    data class Failed(val message: String) : DownloadState
}
