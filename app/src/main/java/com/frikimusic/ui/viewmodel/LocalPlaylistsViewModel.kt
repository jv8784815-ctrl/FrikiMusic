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
import android.net.Uri
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.LocalPlaylistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LocalPlaylistsViewModel @Inject constructor(
    private val repository: LocalPlaylistRepository,
) : ViewModel() {
     
    val playlists: StateFlow<List<LocalPlaylist>> = repository.playlists
        .map { list -> list.filterNot { it.isDevice } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.playlists.value.filterNot { it.isDevice })

     
    val allPlaylists: StateFlow<List<LocalPlaylist>> = repository.playlists

    fun create(name: String): LocalPlaylist = repository.create(name)

     
    fun addSong(playlistId: String, song: Song) = repository.addSong(playlistId, song, announce = false)

     
    fun createAndAddSong(name: String, song: Song): LocalPlaylist {
        val playlist = repository.create(name, announce = false, isDevice = song.localUri != null)
        repository.addSong(playlist.id, song)
        return playlist
    }

    fun setCoverFromGallery(playlistId: String, uri: Uri, isVideo: Boolean) = viewModelScope.launch {
        repository.setCoverFromGallery(playlistId, uri, isVideo)
    }
}
