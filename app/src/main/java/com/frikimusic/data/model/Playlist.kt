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
