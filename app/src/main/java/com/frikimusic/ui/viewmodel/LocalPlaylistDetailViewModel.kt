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
import com.frikimusic.data.repository.DownloadRepository
import com.frikimusic.data.repository.LocalPlaylistRepository
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.data.share.ShareResult
import com.frikimusic.data.share.SharedPlaylistRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LocalPlaylistDetailViewModel @Inject constructor(
    private val repository: LocalPlaylistRepository,
    private val music: MusicRepository,
    private val player: MusicPlayer,
    private val queueManager: QueueManager,
    private val downloadRepository: DownloadRepository,
    private val sharedPlaylists: SharedPlaylistRepository,
) : ViewModel() {
    val currentSong = player.currentSong
    val isPlaying = player.isPlaying
    val progress = player.progress
    val duration = player.duration
    val downloads = downloadRepository.tasks

    private lateinit var playlistId: String

    val shareAvailable: Boolean get() = sharedPlaylists.isConfigured
    fun hasShareLinks(): Boolean = sharedPlaylists.hasLinks(playlistId)

    suspend fun createShareLink(): Result<ShareResult> {
        val playlist = repository.get(playlistId) ?: return Result.failure(IllegalStateException("La playlist ya no existe"))
        return sharedPlaylists.create(playlist)
    }

    suspend fun stopSharing(): Result<Int> = sharedPlaylists.revokeAll(playlistId)

    fun playlistState(id: String) = repository.playlists
        .map { list -> list.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.get(id))

    fun load(id: String) {
        playlistId = id
    }

    fun play(song: Song, songs: List<Song>) = playCollection(songs, song, shuffle = false)

    fun playInOrder(songs: List<Song>) = songs.firstOrNull()?.let { playCollection(songs, it, shuffle = false) }

    fun playRandom(songs: List<Song>) {
        if (songs.isNotEmpty()) playCollection(songs, songs.random(), shuffle = true)
    }

    fun addToQueue(song: Song) = queueManager.addToQueue(song)

    fun togglePlayPause() = player.togglePlayPause()

    fun rename(newName: String) = repository.rename(playlistId, newName)

    fun removeSong(songId: String) = repository.removeSong(playlistId, songId)

    fun moveSong(fromIndex: Int, toIndex: Int) = repository.moveSong(playlistId, fromIndex, toIndex)

    fun setCoverFromGallery(uri: Uri, isVideo: Boolean) = viewModelScope.launch {
        repository.setCoverFromGallery(playlistId, uri, isVideo)
    }

    fun clearCover() = repository.clearCover(playlistId)

    fun deletePlaylist() = repository.delete(playlistId)

    fun downloadSong(song: Song) = downloadRepository.download(song)

    fun downloadAll(songs: List<Song>) = downloadRepository.downloadAll(songs)

    private fun playCollection(songs: List<Song>, selected: Song, shuffle: Boolean) = viewModelScope.launch {
        if (songs.isEmpty()) return@launch
        queueManager.setQueue(songs, songs.indexOf(selected).coerceAtLeast(0))
        if (queueManager.isShuffled.value != shuffle) queueManager.toggleShuffle()
        val songToPlay = queueManager.getCurrentSong() ?: selected
        music.getAudioStreamUrlOrNotify(songToPlay)?.let { player.playSong(songToPlay, it) }
    }
}
