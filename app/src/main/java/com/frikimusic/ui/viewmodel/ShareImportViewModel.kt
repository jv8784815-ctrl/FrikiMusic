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
import com.frikimusic.data.repository.LocalPlaylistRepository
import com.frikimusic.data.share.ShareLinkInbox
import com.frikimusic.data.share.SharedPlaylist
import com.frikimusic.data.share.SharedPlaylistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ShareImportState {
    data object Loading : ShareImportState
    data class Ready(val playlist: SharedPlaylist, val playable: Int) : ShareImportState
    data class Failed(val message: String) : ShareImportState
}

@HiltViewModel
class ShareImportViewModel @Inject constructor(
    private val shared: SharedPlaylistRepository,
    private val playlists: LocalPlaylistRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<ShareImportState?>(null)
    val state: StateFlow<ShareImportState?> = _state

    init {
        viewModelScope.launch {
            ShareLinkInbox.pending.filterNotNull().collect { code ->
                ShareLinkInbox.consume()
                load(code)
            }
        }
    }

    private fun load(code: String) {
        _state.value = ShareImportState.Loading
        viewModelScope.launch {
            shared.fetch(code).fold(
                onSuccess = { playlist ->
                    _state.value = when {
                        playlist == null -> ShareImportState.Failed("Este enlace no existe, caducó o su dueño lo desactivó.")
                        playlist.toSongs().isEmpty() -> ShareImportState.Failed("Esta playlist no tiene canciones que se puedan reproducir.")
                        else -> ShareImportState.Ready(playlist, playlist.toSongs().size)
                    }
                },
                onFailure = { _state.value = ShareImportState.Failed(it.message ?: "No se pudo abrir el enlace.") },
            )
        }
    }

    fun confirmImport() {
        val ready = _state.value as? ShareImportState.Ready ?: return
        playlists.createWithSongs(ready.playlist.name, ready.playlist.toSongs())
        _state.value = null
    }

    fun dismiss() {
        _state.value = null
    }
}
