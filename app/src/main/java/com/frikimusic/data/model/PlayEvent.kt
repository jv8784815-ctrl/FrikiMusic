/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

data class PlayEvent(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val album: String?,
    val durationSeconds: Int,
    val playedAtMillis: Long,
    val listenedSeconds: Int,
)
