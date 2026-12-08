package com.frikimusic.data.model

data class SearchResult(
    val songs: List<Song>,
    val continuation: String? = null
)
