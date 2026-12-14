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
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.room.RoomModeRepository
import com.frikimusic.room.RoomState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RoomViewModel @Inject constructor(
    private val roomModeRepository: RoomModeRepository,
    private val musicRepository: MusicRepository,
) : ViewModel() {

    val roomState: StateFlow<RoomState> = roomModeRepository.state

    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var roomSearchJob: Job? = null

    fun createRoom(username: String) = roomModeRepository.createRoom(username.ifBlank { "Anfitrión" })

    fun joinRoom(code: String, username: String) =
        roomModeRepository.joinRoom(code, username.ifBlank { "Invitado" })

    fun approveJoin(userId: String) = roomModeRepository.approveJoin(userId)
    fun rejectJoin(userId: String) = roomModeRepository.rejectJoin(userId)
    fun kickUser(userId: String) = roomModeRepository.kickUser(userId)
    fun transferHost(userId: String) = roomModeRepository.transferHost(userId)
    fun setAllowParticipantControl(allow: Boolean) = roomModeRepository.setAllowParticipantControl(allow)
    fun sendChat(message: String) = roomModeRepository.sendChat(message)
    fun approveSuggestion(id: String) = roomModeRepository.approveSuggestion(id)
    fun rejectSuggestion(id: String) = roomModeRepository.rejectSuggestion(id)
    fun playTrackInRoom(song: Song) = roomModeRepository.playTrackInRoom(song)
    fun togglePlayPauseInRoom() = roomModeRepository.togglePlayPauseInRoom()
    fun suggestTrack(song: Song) = roomModeRepository.suggestTrack(song)
    fun leaveRoom() = roomModeRepository.leaveRoom()
    fun clearError() = roomModeRepository.clearError()

    fun searchForRoom(query: String) {
        roomSearchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        roomSearchJob = viewModelScope.launch {
            delay(350)
            _isSearching.value = true
            try {
                _searchResults.value = musicRepository.search(query).songs
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _searchResults.value = emptyList()
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        roomSearchJob?.cancel()
        _searchResults.value = emptyList()
        _isSearching.value = false
    }
}
