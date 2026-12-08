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
