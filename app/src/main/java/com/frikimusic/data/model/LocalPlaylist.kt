/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

 










data class LocalPlaylist(
    val id: String,
    val name: String,
    val songs: List<Song> = emptyList(),
    val coverUri: String? = null,
    val coverIsVideo: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
     
    val isDevice: Boolean = false,
    val spotifyId: String? = null,
    val spotifyTotal: Int = 0,
    val spotifyTrackIds: List<String>? = null,
)
