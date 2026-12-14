/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

enum class PlaylistSource { YOUTUBE, SPOTIFY }

data class Playlist(
    val id: String,
    val title: String,
    val thumbnailUrl: String,
    val songCount: Int,
    val isLikedSongs: Boolean = false,
    val source: PlaylistSource = PlaylistSource.YOUTUBE,
)
