package com.frikimusic.data.model

 










data class LocalPlaylist(
    val id: String,
    val name: String,
    val songs: List<Song> = emptyList(),
    val coverUri: String? = null,
    val coverIsVideo: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
     
    val isDevice: Boolean = false,
)
