package com.frikimusic.data.repository

 
sealed interface ImportState {
    data object Idle : ImportState
    data object Syncing : ImportState
    data class Done(val playlists: Int, val songs: Int) : ImportState
    data class Failed(val message: String) : ImportState
}
