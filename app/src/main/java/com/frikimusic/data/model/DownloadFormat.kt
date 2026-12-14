/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

enum class DownloadFormat {
    OPUS,
    LOSSLESS,
}

data class DownloadSelectionRequest(
    val id: Long,
    val songs: List<Song>,
    val album: Album? = null,
)
