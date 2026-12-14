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
import com.frikimusic.data.model.PlaylistSource
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.YouTubeSyncRepository
import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val sync: YouTubeSyncRepository,
    private val music: MusicRepository,
    private val player: MusicPlayer,
    private val queueManager: QueueManager,
    private val spotify: SpotifyRepository
) : ViewModel() {
    private val _songs = MutableStateFlow<List<Song>>(emptyList()); val songs = _songs.asStateFlow()
    private val _loading = MutableStateFlow(false); val loading = _loading.asStateFlow()
    val currentSong = player.currentSong; val isPlaying = player.isPlaying
    private var loadJob: Job? = null
    private var loadGeneration = 0L

    fun load(id: String, source: PlaylistSource = PlaylistSource.YOUTUBE) {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _loading.value = true
            try {
                if (source == PlaylistSource.SPOTIFY) {
                    _songs.value = emptyList()
                    val tracks = spotify.allPlaylistTracks(id)
                    val resolved = mutableListOf<Song>()
                    for (chunk in tracks.chunked(10)) {
                        resolved += spotify.mapTracks(chunk)
                        if (generation == loadGeneration) _songs.value = resolved.toList()
                    }
                } else {
                    _songs.value = sync.getPlaylistSongs(id)
                }
            } finally { if (generation == loadGeneration) _loading.value = false }
        }
    }
    fun play(song: Song) = playCollection(_songs.value, song, shuffle = false)

    fun playInOrder() = _songs.value.firstOrNull()?.let { playCollection(_songs.value, it, shuffle = false) }

    fun playRandom() {
        val list = _songs.value
        if (list.isNotEmpty()) playCollection(list, list.random(), shuffle = true)
    }

    fun addToQueue(song: Song) = queueManager.addToQueue(song)

    private fun playCollection(songs: List<Song>, selected: Song, shuffle: Boolean) = viewModelScope.launch {
        if (songs.isEmpty()) return@launch
        queueManager.setQueue(songs, songs.indexOf(selected).coerceAtLeast(0))
        if (queueManager.isShuffled.value != shuffle) queueManager.toggleShuffle()
        val songToPlay = queueManager.getCurrentSong() ?: selected
        music.getAudioStreamUrlOrNotify(songToPlay)?.let { player.playSong(songToPlay, it) }
    }
}
