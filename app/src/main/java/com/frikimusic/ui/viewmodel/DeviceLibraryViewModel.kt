/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.DeviceAudioTrack
import com.frikimusic.data.repository.DeviceLibraryRepository
import com.frikimusic.data.repository.ArtistPhotoRepository
import com.frikimusic.data.repository.LocalPlaylistRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DeviceLibraryViewModel @Inject constructor(
    private val repository: DeviceLibraryRepository,
    private val artistPhotoRepository: ArtistPhotoRepository,
    private val playlistRepository: LocalPlaylistRepository,
    private val music: MusicRepository,
    private val player: MusicPlayer,
    private val queueManager: QueueManager,
) : ViewModel() {

     
    val devicePlaylists: StateFlow<List<LocalPlaylist>> = playlistRepository.playlists
        .map { list -> list.filter { it.isDevice } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), playlistRepository.playlists.value.filter { it.isDevice })

    fun createPlaylist(name: String): LocalPlaylist = playlistRepository.create(name, announce = true, isDevice = true)

     
    fun playQueue(songs: List<Song>, start: Song, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            queueManager.setQueue(songs, songs.indexOf(start).coerceAtLeast(0))
            if (queueManager.isShuffled.value != shuffle) queueManager.toggleShuffle()
            val songToPlay = queueManager.getCurrentSong() ?: start
            music.getAudioStreamUrlOrNotify(songToPlay)?.let { player.playSong(songToPlay, it) }
        }
    }

    private val _allTracks = MutableStateFlow<List<DeviceAudioTrack>>(emptyList())
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _hasScanned = MutableStateFlow(false)
    val hasScanned: StateFlow<Boolean> = _hasScanned.asStateFlow()

    init {
        viewModelScope.launch {
            repository.metadataUpdates.collect { updated ->
                _allTracks.update { tracks -> tracks.map { if (it.id == updated.id) updated else it } }
            }
        }
    }

    val omitWhatsappAudio: StateFlow<Boolean> = repository.omitWhatsappAudio
    val artistPhotos: StateFlow<Map<String, String>> = artistPhotoRepository.photos

    val visibleTracks: StateFlow<List<DeviceAudioTrack>> = combine(_allTracks, repository.omitWhatsappAudio) { tracks, omit ->
        if (omit) tracks.filterNot { it.isWhatsappAudio } else tracks
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalCount: StateFlow<Int> = _allTracks.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val whatsappCount: StateFlow<Int> = _allTracks.map { tracks -> tracks.count { it.isWhatsappAudio } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun scan() {
        if (_loading.value) return
        viewModelScope.launch {
            _loading.value = true
            try {
                val tracks = repository.scan()
                _allTracks.value = tracks
                tracks.asSequence()
                    .map { it.artist.trim() }
                    .filter(String::isNotBlank)
                    .distinctBy { it.lowercase() }
                    .forEach(artistPhotoRepository::ensurePhoto)
                tracks.forEach(repository::ensureOnlineMetadata)
                _hasScanned.value = true
            } finally {
                _loading.value = false
            }
        }
    }

    val folderPath: StateFlow<String?> = repository.folderPath
    val useWholeDevice: StateFlow<Boolean> = repository.useWholeDevice

    val isConfigured: StateFlow<Boolean> = combine(repository.folderPath, repository.useWholeDevice) { path, all ->
        all || !path.isNullOrBlank()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.isConfigured())

    fun setFolder(treeUri: Uri) {
        if (repository.setFolderFromTree(treeUri)) scan()
    }

    fun useWholeDevice() {
        repository.setUseWholeDevice()
        scan()
    }

    fun setOmitWhatsappAudio(omit: Boolean) = repository.setOmitWhatsappAudio(omit)
}
