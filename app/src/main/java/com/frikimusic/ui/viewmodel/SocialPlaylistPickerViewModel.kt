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
import com.frikimusic.data.model.Song
import com.frikimusic.data.social.FrikiSocialRepository
import com.frikimusic.data.social.SocialPlaylist
import com.frikimusic.data.social.SocialTrackInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SocialPlaylistPickerState(
    val signedIn: Boolean = false,
    val loading: Boolean = false,
    val playlists: List<SocialPlaylist> = emptyList(),
    val addedIds: Set<String> = emptySet(),
    val busyId: String? = null,
    val message: String? = null,
)

@HiltViewModel
class SocialPlaylistPickerViewModel @Inject constructor(
    private val social: FrikiSocialRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SocialPlaylistPickerState())
    val state: StateFlow<SocialPlaylistPickerState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            social.session.collectLatest { session ->
                if (session == null) {
                    _state.value = SocialPlaylistPickerState()
                } else {
                    _state.update { it.copy(signedIn = true) }
                    load()
                }
            }
        }
    }

    fun load() {
        if (!social.hasActiveSession()) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            runCatching { social.listPlaylists() }
                .onSuccess { list ->
                    _state.update { it.copy(loading = false, playlists = list.filter { playlist -> playlist.role == "editor" }) }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, message = error.message ?: "No se pudieron cargar las playlists sociales.") }
                }
        }
    }

    fun add(playlist: SocialPlaylist, song: Song) {
        if (_state.value.busyId != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyId = playlist.playlistId, message = null) }
            runCatching {
                val existing = social.getPlaylistTracks(playlist.playlistId)
                if (existing.any { it.providerTrackId == song.videoId }) {
                    false
                } else {
                    social.addPlaylistTrack(
                        playlist.playlistId,
                        SocialTrackInput(
                            providerTrackId = song.videoId,
                            title = song.title,
                            artist = song.artist,
                            album = song.album,
                            artworkUrl = song.thumbnailUrl.ifBlank { null },
                            durationMs = song.durationSeconds.coerceAtLeast(0).toLong() * 1000L,
                        ),
                    )
                    true
                }
            }.onSuccess { added ->
                _state.update {
                    it.copy(
                        busyId = null,
                        addedIds = it.addedIds + playlist.playlistId,
                        message = if (added) "Añadida a ${playlist.name}" else "Ya estaba en ${playlist.name}",
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(busyId = null, message = error.message ?: "No se pudo añadir la canción.") }
            }
        }
    }
}
