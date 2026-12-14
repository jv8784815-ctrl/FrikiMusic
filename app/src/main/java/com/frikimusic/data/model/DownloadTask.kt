/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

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
