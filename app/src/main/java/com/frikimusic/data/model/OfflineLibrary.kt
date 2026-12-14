/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

data class OfflineTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val albumId: String?,
    val durationSeconds: Int,
    val localUri: String,
    val artworkPath: String?,
    val lyricsPath: String?,
    val downloadedAt: Long = System.currentTimeMillis(),
     
    val videoId: String? = null,
    val downloadFormat: DownloadFormat? = null,
) {
    fun asSong() = Song(
        id = id,
        title = title,
        artist = artist,
        durationSeconds = durationSeconds,
        thumbnailUrl = artworkPath.orEmpty(),
        videoId = videoId ?: id,
        album = album,
        albumId = albumId,
        localUri = localUri,
        localLyricsPath = lyricsPath,
    )
}

data class OfflineAlbum(
    val title: String,
    val artist: String,
    val artworkPath: String?,
    val tracks: List<OfflineTrack>,
) {
    val songCount: Int get() = tracks.size
}
