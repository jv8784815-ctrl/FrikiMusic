/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.OfflineAlbum
import com.frikimusic.data.model.OfflineTrack
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineLibraryRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("offline_library", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<List<OfflineTrack>>() {}.type
    private val _tracks = MutableStateFlow(load())
    val tracks: StateFlow<List<OfflineTrack>> = _tracks.asStateFlow()

    fun save(track: OfflineTrack) {
        _tracks.value = (_tracks.value.filterNot { it.id == track.id } + track)
            .sortedByDescending { it.downloadedAt }
        persist()
    }

    fun remove(id: String) {
        _tracks.value = _tracks.value.filterNot { it.id == id }
        persist()
    }

    fun clear() {
        _tracks.value = emptyList()
        persist()
    }

    val albums: List<OfflineAlbum>
        get() = _tracks.value
            .groupBy { it.albumId ?: it.album ?: "single-${it.id}" }
            .values
            .map { entries ->
                val first = entries.first()
                OfflineAlbum(
                    title = first.album?.takeIf(String::isNotBlank) ?: "Canciones sueltas",
                    artist = first.artist,
                    artworkPath = entries.firstNotNullOfOrNull { it.artworkPath },
                    tracks = entries.sortedBy { it.title.lowercase() },
                )
            }
            .sortedByDescending { album -> album.tracks.maxOfOrNull { it.downloadedAt } ?: 0L }

    private fun load(): List<OfflineTrack> = runCatching {
        gson.fromJson<List<OfflineTrack>>(preferences.getString(KEY_TRACKS, "[]"), type).orEmpty()
    }.getOrDefault(emptyList())

    private fun persist() {
        preferences.edit().putString(KEY_TRACKS, gson.toJson(_tracks.value)).apply()
    }

    private companion object {
        const val KEY_TRACKS = "tracks"
    }
}
