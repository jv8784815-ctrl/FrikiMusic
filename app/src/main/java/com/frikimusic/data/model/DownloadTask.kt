package com.frikimusic.data.model

enum class DownloadState { QUEUED, DOWNLOADING, COMPLETED, FAILED }

data class DownloadTask(
    val song: Song,
    val state: DownloadState,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val localUri: String? = null,
    val error: String? = null,
    val format: DownloadFormat? = null,
)
