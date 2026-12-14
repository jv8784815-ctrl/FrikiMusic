/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

 






package com.frikimusic.spotify.models

import kotlinx.serialization.Serializable

 









@Serializable
sealed class SpotifyLibraryItem {
    abstract val uri: String

    @Serializable
    data class Playlist(
        val playlist: SpotifyPlaylist,
    ) : SpotifyLibraryItem() {
        override val uri: String get() = playlist.uri ?: "spotify:playlist:${playlist.id}"
    }

    @Serializable
    data class Folder(
        val folder: SpotifyLibraryFolder,
    ) : SpotifyLibraryItem() {
        override val uri: String get() = folder.uri
    }
}

 




@Serializable
data class SpotifyLibraryFolder(
    val uri: String,
    val name: String,
    val totalChildren: Int = 0,
)
