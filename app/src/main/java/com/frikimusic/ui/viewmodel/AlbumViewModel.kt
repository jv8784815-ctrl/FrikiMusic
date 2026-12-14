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
import com.frikimusic.data.model.Album
import com.frikimusic.data.model.AlbumSource
import com.frikimusic.data.model.DownloadTask
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.DownloadRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.repository.SpotifyRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlbumViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val downloadsRepository: DownloadRepository,
    private val musicPlayer: MusicPlayer,
    private val queueManager: QueueManager,
    private val spotifyRepository: SpotifyRepository,
) : ViewModel() {
    private var loadedAlbum: Album? = null
    private var loadJob: Job? = null
    private var loadGeneration = 0L
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    val downloads: StateFlow<Map<String, DownloadTask>> = downloadsRepository.tasks
    val currentSong = musicPlayer.currentSong
    val isPlaying = musicPlayer.isPlaying
    val progress = musicPlayer.progress
    val duration = musicPlayer.duration

    fun load(album: Album) {
        if (loadedAlbum?.id == album.id &&
            loadedAlbum?.source == album.source &&
            (_songs.value.isNotEmpty() || loadJob?.isActive == true)
        ) return

        loadedAlbum = album
        val generation = ++loadGeneration
        loadJob?.cancel()
         
         
         
        _songs.value = emptyList()
        loadJob = viewModelScope.launch {
            _loading.value = true
            try {
                val loadedSongs = if (album.source == AlbumSource.SPOTIFY && spotifyRepository.authenticated.value) {
                    spotifyRepository.mapTracks(spotifyRepository.spotifyAlbum(album.id).getOrNull()?.tracks?.items.orEmpty())
                } else {
                    musicRepository.getAlbumSongs(album.id)
                        .ifEmpty {
                            kotlinx.coroutines.delay(900)
                            musicRepository.getAlbumSongs(album.id)
                        }
                }
                val normalizedSongs = loadedSongs.map { song ->
                    song.copy(
                        album = album.title,
                        albumId = album.id,
                        artist = song.artist.takeUnless {
                            it.isBlank() || it.equals("Artista desconocido", ignoreCase = true)
                        } ?: album.artist,

                        thumbnailUrl = song.thumbnailUrl.ifBlank { album.thumbnailUrl },
                    )
                }

                if (generation != loadGeneration ||
                    loadedAlbum?.id != album.id ||
                    loadedAlbum?.source != album.source
                ) return@launch

                _songs.value = normalizedSongs
            } finally {
                if (generation == loadGeneration) _loading.value = false
            }
        }
    }

    fun play(song: Song) {
        val list = _songs.value.ifEmpty { listOf(song) }
        queueManager.setQueue(list, list.indexOfFirst { it.id == song.id }.coerceAtLeast(0))
        viewModelScope.launch {
            musicRepository.getAudioStreamUrlOrNotify(song)?.let { musicPlayer.playSong(song, it) }
        }
    }

    fun playAll(shuffle: Boolean) {
        val list = if (shuffle) _songs.value.shuffled() else _songs.value
        val first = list.firstOrNull() ?: return
        queueManager.setQueue(list, 0)
        viewModelScope.launch { musicRepository.getAudioStreamUrlOrNotify(first)?.let { musicPlayer.playSong(first, it) } }
    }

    fun download(song: Song) = downloadsRepository.download(song, loadedAlbum)
    fun downloadAll() = downloadsRepository.downloadAll(_songs.value, loadedAlbum)
    fun togglePlayPause() = musicPlayer.togglePlayPause()
}
