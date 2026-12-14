/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.Song
import com.frikimusic.ui.feedback.AppFeedback
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalLibraryRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val downloadRepository: dagger.Lazy<DownloadRepository>,
    private val playerAudioSettingsRepository: PlayerAudioSettingsRepository,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val songListType = object : TypeToken<List<Song>>() {}.type

    private val _likedSongs = MutableStateFlow(readLikedSongs())
    val likedSongs: StateFlow<List<Song>> = _likedSongs.asStateFlow()

    private val _likedSongIds = MutableStateFlow(
        _likedSongs.value.mapTo(linkedSetOf()) { it.id }
    )
    val likedSongIds: StateFlow<Set<String>> = _likedSongIds.asStateFlow()

    fun toggleLike(song: Song, announce: Boolean = true) {
        var wasAdded = false
        var removedIndex = -1
        val updated = _likedSongs.value.toMutableList().apply {
            val index = indexOfFirst { it.id == song.id }
            if (index >= 0) {
                removeAt(index)
                removedIndex = index
            } else {
                add(0, song)
                wasAdded = true
            }
        }
        saveLikedSongs(updated)
        _likedSongs.value = updated
        _likedSongIds.value = updated.mapTo(linkedSetOf()) { it.id }

        if (wasAdded && playerAudioSettingsRepository.autoDownloadOnLikeEnabled.value) {
            downloadRepository.get().download(song, announce = false)
        }

        if (announce) {
            if (wasAdded) {
                AppFeedback.show("Añadida a Me gusta", actionLabel = "Deshacer") {
                    toggleLike(song, announce = false)
                }
            } else {
                AppFeedback.show("Quitada de Me gusta", actionLabel = "Deshacer") {
                    restoreLike(song, removedIndex)
                }
            }
        }
    }

     
    private fun restoreLike(song: Song, index: Int) {
        if (_likedSongs.value.any { it.id == song.id }) return
        val updated = _likedSongs.value.toMutableList().apply {
            add(index.coerceIn(0, size), song)
        }
        saveLikedSongs(updated)
        _likedSongs.value = updated
        _likedSongIds.value = updated.mapTo(linkedSetOf()) { it.id }
    }

    private fun readLikedSongs(): List<Song> = runCatching {
        gson.fromJson<List<Song>>(preferences.getString(LIKED_SONGS_KEY, null), songListType).orEmpty()
    }.getOrDefault(emptyList())

    private fun saveLikedSongs(songs: List<Song>) {
        preferences.edit().putString(LIKED_SONGS_KEY, gson.toJson(songs)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "frikimusic_library"
        const val LIKED_SONGS_KEY = "local_liked_songs"
    }
}
