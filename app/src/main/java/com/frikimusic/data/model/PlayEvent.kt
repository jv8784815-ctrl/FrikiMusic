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
