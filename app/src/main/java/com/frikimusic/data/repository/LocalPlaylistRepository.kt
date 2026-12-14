/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import android.net.Uri
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.frikimusic.ui.feedback.AppFeedback
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

 





@Singleton
class LocalPlaylistRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<LocalPlaylist>>() {}.type

    private val _playlists = MutableStateFlow(readPlaylists())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    fun get(id: String): LocalPlaylist? = _playlists.value.firstOrNull { it.id == id }

    fun create(name: String, announce: Boolean = true, isDevice: Boolean = false): LocalPlaylist {
        val playlist = LocalPlaylist(id = UUID.randomUUID().toString(), name = name.ifBlank { "Nueva playlist" }, isDevice = isDevice)
        update { it + playlist }
        if (announce) AppFeedback.show("Playlist creada: ${playlist.name}")
        return playlist
    }

    fun createWithSongs(name: String, songs: List<Song>, announce: Boolean = true): LocalPlaylist {
        val playlist = LocalPlaylist(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Nueva playlist" },
            songs = songs.distinctBy { it.id },
        )
        update { it + playlist }
        if (announce) AppFeedback.show("Playlist importada: ${playlist.name}")
        return playlist
    }

    fun rename(id: String, newName: String) {
        if (newName.isBlank()) return
        updateOne(id) { it.copy(name = newName) }
    }

    fun findBySpotifyId(spotifyId: String): LocalPlaylist? =
        _playlists.value.firstOrNull { it.spotifyId == spotifyId }

    fun isSpotifyDismissed(spotifyId: String): Boolean =
        preferences.getStringSet(DISMISSED_KEY, emptySet())?.contains(spotifyId) == true

    fun clearSpotifyDismissed() {
        preferences.edit().remove(DISMISSED_KEY).apply()
    }

    fun upsertSpotifyPlaylist(spotifyId: String, name: String, coverUrl: String?): LocalPlaylist {
        findBySpotifyId(spotifyId)?.let { existing ->
            val needsCover = !coverUrl.isNullOrBlank() && (existing.coverUri == null || existing.coverUri.startsWith("http")) && existing.coverUri != coverUrl
            if (!needsCover) return existing
            updateOne(existing.id) { it.copy(coverUri = coverUrl, coverIsVideo = false) }
            return get(existing.id) ?: existing
        }
        val playlist = LocalPlaylist(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Playlist de Spotify" },
            coverUri = coverUrl?.takeIf { it.isNotBlank() },
            spotifyId = spotifyId,
        )
        update { it + playlist }
        return playlist
    }

    fun appendSpotifySongs(id: String, songs: List<Song>, trackIds: List<String>, total: Int?) {
        updateOne(id) { current ->
            val known = current.songs.map { it.id }.toHashSet()
            val fresh = songs.filter { known.add(it.id) }
            current.copy(
                songs = current.songs + fresh,
                spotifyTrackIds = ((current.spotifyTrackIds ?: emptyList()) + trackIds).distinct(),
                spotifyTotal = total ?: current.spotifyTotal,
            )
        }
    }

    fun delete(id: String) {
        val existing = get(id)
        existing?.spotifyId?.let { spotifyId ->
            val dismissed = (preferences.getStringSet(DISMISSED_KEY, emptySet()) ?: emptySet()).toMutableSet()
            dismissed.add(spotifyId)
            preferences.edit().putStringSet(DISMISSED_KEY, dismissed).apply()
        }
        update { list -> list.filterNot { it.id == id } }
        existing?.coverUri?.let { runCatching { File(it).takeIf(File::exists)?.delete() } }
         
        existing?.let { AppFeedback.show("Playlist eliminada: ${it.name}") }
    }

    fun addSong(id: String, song: Song, announce: Boolean = true) {
        val playlist = get(id) ?: return
        if (playlist.songs.any { it.id == song.id }) {
            if (announce) AppFeedback.show("Ya está en ${playlist.name}")
            return
        }
        updateOne(id) { current ->
            if (current.songs.any { it.id == song.id }) current else current.copy(songs = current.songs + song)
        }
        if (announce) AppFeedback.show("Añadida a ${playlist.name}")
    }

    fun removeSong(id: String, songId: String) {
        val playlist = get(id)
        val index = playlist?.songs?.indexOfFirst { it.id == songId } ?: -1
        val removed = playlist?.songs?.getOrNull(index)
        updateOne(id) { it.copy(songs = it.songs.filterNot { song -> song.id == songId }) }
        if (playlist != null && removed != null) {
            AppFeedback.show("Quitada de ${playlist.name}", actionLabel = "Deshacer") {
                insertSong(id, removed, index)
            }
        }
    }

     
    private fun insertSong(id: String, song: Song, index: Int) {
        updateOne(id) { playlist ->
            if (playlist.songs.any { it.id == song.id }) playlist
            else playlist.copy(
                songs = playlist.songs.toMutableList().apply { add(index.coerceIn(0, size), song) }
            )
        }
    }

     
    fun moveSong(id: String, fromIndex: Int, toIndex: Int) {
        updateOne(id) { playlist ->
            val songs = playlist.songs.toMutableList()
            if (fromIndex !in songs.indices || toIndex !in songs.indices) return@updateOne playlist
            val moved = songs.removeAt(fromIndex)
            songs.add(toIndex, moved)
            playlist.copy(songs = songs)
        }
    }

     




    suspend fun setCoverFromGallery(id: String, sourceUri: Uri, isVideo: Boolean) = withContext(Dispatchers.IO) {
        val playlist = get(id) ?: return@withContext
        val previousCoverPath = playlist.coverUri
        val coversDir = File(context.filesDir, COVERS_DIR_NAME).apply { mkdirs() }
        val extension = if (isVideo) "mp4" else "jpg"
        val destination = File(coversDir, "${id}_${System.currentTimeMillis()}.$extension")
        runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext
        }.onFailure { return@withContext }
        updateOne(id) { it.copy(coverUri = destination.absolutePath, coverIsVideo = isVideo) }
        previousCoverPath?.let { runCatching { File(it).takeIf(File::exists)?.delete() } }
    }

    fun clearCover(id: String) {
        val playlist = get(id) ?: return
        playlist.coverUri?.let { runCatching { File(it).takeIf(File::exists)?.delete() } }
        updateOne(id) { it.copy(coverUri = null, coverIsVideo = false) }
    }

    private fun updateOne(id: String, transform: (LocalPlaylist) -> LocalPlaylist) {
        update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun update(transform: (List<LocalPlaylist>) -> List<LocalPlaylist>) {
        synchronized(this) {
            val updated = transform(_playlists.value)
            _playlists.value = updated
            preferences.edit().putString(PLAYLISTS_KEY, gson.toJson(updated)).apply()
        }
    }

    private fun readPlaylists(): List<LocalPlaylist> = runCatching {
        gson.fromJson<List<LocalPlaylist>>(preferences.getString(PLAYLISTS_KEY, null), listType).orEmpty()
    }.getOrDefault(emptyList())

    private companion object {
        const val PREFERENCES_NAME = "frikimusic_local_playlists"
        const val PLAYLISTS_KEY = "playlists"
        const val DISMISSED_KEY = "spotify_dismissed_ids"
        const val COVERS_DIR_NAME = "playlist_covers"
    }
}
