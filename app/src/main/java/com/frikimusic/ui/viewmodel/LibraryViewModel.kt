/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.LocalLibraryRepository
import com.frikimusic.data.repository.OfflineLibraryRepository
import com.frikimusic.data.repository.YouTubeSyncRepository
import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val sync: YouTubeSyncRepository,
    private val music: MusicRepository,
    private val player: MusicPlayer,
    localLibrary: LocalLibraryRepository,
    private val offlineLibrary: OfflineLibraryRepository,
    private val queueManager: QueueManager,
    private val spotify: SpotifyRepository,
) : ViewModel() {
    private val _signedIn = MutableStateFlow(sync.isSignedIn()); val signedIn = _signedIn.asStateFlow()
    val spotifySignedIn = spotify.authenticated
    val spotifyLiked = spotify.likedSongs
    val spotifyPlaylists = spotify.playlists
    val spotifyImporting = spotify.importing
    private val _liked = MutableStateFlow<List<Song>>(emptyList()); val liked = _liked.asStateFlow()
    val localLiked = localLibrary.likedSongs
    val offlineTracks = offlineLibrary.tracks
    val offlineAlbums = offlineLibrary.tracks.map { offlineLibrary.albums }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList()); val playlists = _playlists.asStateFlow()
    private val _loading = MutableStateFlow(false); val loading = _loading.asStateFlow()
    val currentSong = player.currentSong; val isPlaying = player.isPlaying
    init {
        if (_signedIn.value) refresh()
        viewModelScope.launch {
            if (spotify.restoreSession()) { spotify.startAutoSync(); runCatching { spotify.syncUserContent() } }
        }
    }
    fun onLoginResult() { _signedIn.value = sync.isSignedIn(); if (_signedIn.value) refresh() }
    fun onSignedIn() { _signedIn.value = sync.isSignedIn(); if (_signedIn.value) refresh() }
    fun refreshSpotify() = viewModelScope.launch { runCatching { spotify.syncUserContent() } }
    fun signOutSpotify() = spotify.logout()
    fun refresh() = viewModelScope.launch { _loading.value = true; try { _liked.value = sync.getLikedSongs(); _playlists.value = sync.getMyPlaylists() } finally { _loading.value = false } }
    fun play(song: Song) = viewModelScope.launch { music.getAudioStreamUrlOrNotify(song)?.let { player.playSong(song, it) } }
    fun addToQueue(song: Song) = queueManager.addToQueue(song)
    fun playOffline(song: Song) {
         
        viewModelScope.launch { music.getAudioStreamUrlOrNotify(song)?.let { player.playSong(song, it) } }
    }
    fun toggle() = player.togglePlayPause()
    fun signOut() = viewModelScope.launch { sync.signOut(); _signedIn.value = false; _liked.value = emptyList(); _playlists.value = emptyList() }
    suspend fun playSpotifyTrack(song: Song) { music.getAudioStreamUrlOrNotify(song)?.let { player.playSong(song, it) } }
}
