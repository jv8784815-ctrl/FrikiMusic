/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.PlayEvent
import com.frikimusic.data.model.Song
import com.frikimusic.data.social.FrikiSession
import com.frikimusic.data.social.FrikiSocialProfile
import com.frikimusic.data.social.FrikiSocialRepository
import com.frikimusic.data.social.SocialProfileTrack
import com.frikimusic.data.social.SocialFriendRequest
import com.frikimusic.data.social.SocialMessage
import com.frikimusic.data.social.SocialPerson
import com.frikimusic.data.social.SocialPlaylist
import com.frikimusic.data.social.SocialPlaylistTrack
import com.frikimusic.data.social.SocialTrackInput
import com.frikimusic.data.repository.LocalPlaylistRepository
import com.frikimusic.data.repository.LocalLibraryRepository
import com.frikimusic.data.repository.PlayHistoryRepository
import com.frikimusic.data.repository.UserProfileRepository
import com.frikimusic.player.MusicPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import dagger.hilt.android.qualifiers.ApplicationContext

enum class SocialTab { ACTIVITY, FRIENDS, CHATS, PLAYLISTS }

data class FrikiSocialUiState(
    val localName: String = "",
    val hasFrikiAccount: Boolean = false,
    val session: FrikiSession? = null,
    val likedSongs: List<Song> = emptyList(),
    val viewingProfile: FrikiSocialProfile? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val selectedTab: SocialTab = SocialTab.ACTIVITY,
    val friends: List<SocialPerson> = emptyList(),
    val requests: List<SocialFriendRequest> = emptyList(),
    val searchResults: List<SocialPerson> = emptyList(),
    val playlists: List<SocialPlaylist> = emptyList(),
    val localPlaylists: List<LocalPlaylist> = emptyList(),
    val viewingPlaylist: SocialPlaylist? = null,
    val playlistTracks: List<SocialPlaylistTrack> = emptyList(),
    val activeChatFriend: SocialPerson? = null,
    val activeConversationId: String? = null,
    val messages: List<SocialMessage> = emptyList(),
    val messagesLoading: Boolean = false,
    val avatarShape: String = "circle",
)

@HiltViewModel
class FrikiSocialViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val social: FrikiSocialRepository,
    private val userProfile: UserProfileRepository,
    private val localPlaylists: LocalPlaylistRepository,
    private val localLibrary: LocalLibraryRepository,
    private val playHistory: PlayHistoryRepository,
    private val musicPlayer: MusicPlayer,
) : ViewModel() {
    private val _state = MutableStateFlow(
        FrikiSocialUiState(
            localName = userProfile.userName.value.orEmpty(),
            hasFrikiAccount = social.hasAccountOnDevice(),
            avatarShape = context.getSharedPreferences("friki_social_device", Context.MODE_PRIVATE)
                .getString("avatar_shape", "circle").orEmpty().ifBlank { "circle" },
        ),
    )
    val state: StateFlow<FrikiSocialUiState> = _state.asStateFlow()
    private var activityJob: Job? = null
    private var topTracksUserId: String? = null
    private var uploadedTopTracksSignature: String? = null

    init {
        viewModelScope.launch {
            var syncedUserId: String? = null
            social.session.collect { session ->
                val profile = session?.profile
                val serverShape = profile?.avatarShape
                if (profile != null && serverShape != null && syncedUserId != profile.userId) {
                    syncedUserId = profile.userId
                    syncAvatarShape(profile.userId, serverShape)
                }
                if (session == null) syncedUserId = null
            }
        }
        viewModelScope.launch {
            userProfile.userName.collect { name -> _state.update { it.copy(localName = name.orEmpty()) } }
        }
        viewModelScope.launch {
            localPlaylists.playlists.collect { list -> _state.update { it.copy(localPlaylists = list.filterNot { playlist -> playlist.isDevice }) } }
        }
        viewModelScope.launch {
            localLibrary.likedSongs.collect { songs -> _state.update { it.copy(likedSongs = songs) } }
        }
        viewModelScope.launch {
            combine(playHistory.events, social.session) { events, session -> events to session }
                .collect { (events, session) -> syncTopTracks(events, session) }
        }
        viewModelScope.launch {
            social.session.collectLatest { session ->
                _state.update { it.copy(session = session, hasFrikiAccount = it.hasFrikiAccount || session != null, error = null) }
                if (session != null) {
                    refreshAll()
                    startActivityPublisher()
                } else {
                    activityJob?.cancel()
                    activityJob = null
                    _state.update {
                        it.copy(
                            friends = emptyList(), requests = emptyList(), searchResults = emptyList(),
                            playlists = emptyList(), activeChatFriend = null, activeConversationId = null,
                            messages = emptyList(), viewingProfile = null,
                        )
                    }
                }
            }
        }
    }

    fun selectTab(tab: SocialTab) = _state.update { it.copy(selectedTab = tab, error = null, notice = null) }

    fun createAccount(password: String, confirmation: String) {
        if (password != confirmation) {
            _state.update { it.copy(error = "Las contraseñas no coinciden.") }
            return
        }
        val name = state.value.localName.trim()
        if (name.length < 2) {
            _state.update { it.copy(error = "Primero elige un nombre en la bienvenida de FrikiMusic.") }
            return
        }
        launchBusy {
            social.register(name, password)
            _state.update { it.copy(notice = "Cuenta Friki Auth creada.") }
        }
    }

    fun signIn(password: String) {
        val name = state.value.localName.trim()
        if (name.length < 2) {
            _state.update { it.copy(error = "No se encontró el nombre guardado en este dispositivo.") }
            return
        }
        launchBusy {
            social.signIn(name, password)
            _state.update { it.copy(notice = "Sesión iniciada.") }
        }
    }

    fun searchProfiles(query: String) = viewModelScope.launch {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), error = null) }
            return@launch
        }
        runCatching { social.searchProfiles(trimmed) }
            .onSuccess { results -> _state.update { it.copy(searchResults = results, error = null) } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "No se pudo buscar perfiles.") } }
    }

    fun sendFriendRequest(userId: String) = launchBusy {
        social.sendFriendRequest(userId)
        refreshAll()
        _state.update { it.copy(notice = "Solicitud de amistad enviada.") }
    }

    fun respondToRequest(requestId: String, accept: Boolean) = launchBusy {
        social.respondToRequest(requestId, accept)
        refreshAll()
        _state.update { it.copy(notice = if (accept) "Ahora son amigos." else "Solicitud rechazada.") }
    }

    fun removeFriend(userId: String) = launchBusy {
        social.removeFriend(userId)
        refreshAll()
        _state.update { it.copy(notice = "Amistad eliminada.") }
    }

    fun setActivityPrivacy(share: Boolean) = launchBusy {
        social.setActivityPrivacy(share)
        refreshAll()
        _state.update { it.copy(notice = if (share) "Tus amistades verán lo que escuchas." else "Tu actividad quedó privada.") }
    }

    fun openChat(friend: SocialPerson) = launchBusy {
        val id = social.createOrGetConversation(friend.userId)
        _state.update { it.copy(activeChatFriend = friend, activeConversationId = id, messages = emptyList()) }
        refreshMessages()
    }

    fun closeChat() = _state.update { it.copy(activeChatFriend = null, activeConversationId = null, messages = emptyList()) }

    fun openProfile(userId: String) = launchBusy {
        val profile = social.getProfile(userId)
        _state.update { it.copy(viewingProfile = profile) }
    }

    fun closeProfile() = _state.update { it.copy(viewingProfile = null) }

    fun setOwnerTitle(userId: String, makeOwner: Boolean) = launchBusy {
        social.setOwnerTitle(userId, makeOwner)
        val title = if (makeOwner) "owner" else "user"
        _state.update {
            it.copy(
                viewingProfile = it.viewingProfile?.takeIf { profile -> profile.userId == userId }?.copy(accountTitle = title)
                    ?: it.viewingProfile,
                searchResults = it.searchResults.map { person ->
                    if (person.userId == userId) person.copy(accountTitle = title) else person
                },
                friends = it.friends.map { person ->
                    if (person.userId == userId) person.copy(accountTitle = title) else person
                },
                notice = if (makeOwner) "Título Owner asignado." else "Título de usuario restaurado.",
            )
        }
        refreshAll()
    }

    fun refreshMessages() = viewModelScope.launch {
        val conversationId = state.value.activeConversationId ?: return@launch
        if (state.value.messagesLoading) return@launch
        _state.update { it.copy(messagesLoading = true) }
        runCatching { social.listMessages(conversationId) }
            .onSuccess { messages -> _state.update { it.copy(messages = messages, messagesLoading = false) } }
            .onFailure { error -> _state.update { it.copy(messagesLoading = false, error = error.message ?: "No se pudieron cargar los mensajes.") } }
    }

    fun sendMessage(message: String) = launchBusy {
        val conversationId = state.value.activeConversationId ?: error("Abre una conversación primero.")
        val sent = social.sendMessage(conversationId, message)
        _state.update { current ->
            if (current.messages.any { it.id == sent.id }) current
            else current.copy(messages = current.messages + sent)
        }
    }

    fun setAvatarShape(id: String) {
        val prefs = context.getSharedPreferences("friki_social_device", Context.MODE_PRIVATE)
        prefs.edit().putString("avatar_shape", id).putBoolean("avatar_shape_pending", true).apply()
        _state.update { it.copy(avatarShape = id) }
        if (!social.hasActiveSession()) return
        shapePushJob?.cancel()
        shapePushJob = viewModelScope.launch {
            delay(700L)
            runCatching { social.setAvatarShape(id) }
                .onSuccess {
                    prefs.edit().putBoolean("avatar_shape_pending", false).putBoolean("avatar_shape_synced", true).apply()
                }
                .onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    _state.update {
                        it.copy(error = "La forma se guardó aquí, pero no se pudo publicar para los demás: ${error.message.orEmpty()}")
                    }
                }
        }
    }

    private var shapePushJob: kotlinx.coroutines.Job? = null

    private fun syncAvatarShape(userId: String, serverShape: String) {
        val prefs = context.getSharedPreferences("friki_social_device", Context.MODE_PRIVATE)
        val localShape = prefs.getString("avatar_shape", null)
        val needsPush = localShape != null &&
            (prefs.getBoolean("avatar_shape_pending", false) || !prefs.getBoolean("avatar_shape_synced", false))
        viewModelScope.launch {
            if (needsPush && localShape != null) {
                if (localShape == serverShape) {
                    prefs.edit().putBoolean("avatar_shape_pending", false).putBoolean("avatar_shape_synced", true).apply()
                } else {
                    runCatching { social.setAvatarShape(localShape) }.onSuccess {
                        prefs.edit().putBoolean("avatar_shape_pending", false).putBoolean("avatar_shape_synced", true).apply()
                    }
                }
            } else {
                prefs.edit().putString("avatar_shape", serverShape).putBoolean("avatar_shape_synced", true).apply()
                _state.update { it.copy(avatarShape = serverShape) }
            }
        }
    }

    fun shareLocalPlaylist(playlistId: String, invitedUserIds: List<String>) = launchBusy {
        val playlist = localPlaylists.get(playlistId) ?: error("La playlist ya no existe.")
        val tracks = playlist.songs
            .filter { it.localUri == null && !it.isLive && it.videoId.isNotBlank() }
            .take(500)
            .map { song ->
                SocialTrackInput(
                    providerTrackId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    artworkUrl = song.thumbnailUrl.ifBlank { null },
                    durationMs = song.durationSeconds.coerceAtLeast(0).toLong() * 1000L,
                )
            }
        if (tracks.isEmpty()) error("Esta playlist no tiene canciones de YouTube para compartir.")
        social.sharePlaylist(playlist.name, null, null, tracks, invitedUserIds)
        refreshAll()
        _state.update { it.copy(selectedTab = SocialTab.PLAYLISTS, notice = "Playlist compartida con tus amistades.") }
    }

    fun openPlaylist(playlist: SocialPlaylist) = launchBusy {
        val tracks = social.getPlaylistTracks(playlist.playlistId)
        _state.update { it.copy(viewingPlaylist = playlist, playlistTracks = tracks) }
    }

    fun closePlaylist() = _state.update { it.copy(viewingPlaylist = null, playlistTracks = emptyList()) }

    fun addLocalPlaylistToShared(sharedPlaylistId: String, localPlaylistId: String) = launchBusy {
        val playlist = localPlaylists.get(localPlaylistId) ?: error("La playlist ya no existe.")
        val songs = playlist.songs.filter { it.localUri == null && !it.isLive && it.videoId.isNotBlank() }
        if (songs.isEmpty()) error("Esa playlist local no tiene canciones de YouTube para añadir.")
        songs.take(500).forEach { song ->
            social.addPlaylistTrack(
                sharedPlaylistId,
                SocialTrackInput(
                    providerTrackId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    artworkUrl = song.thumbnailUrl.ifBlank { null },
                    durationMs = song.durationSeconds.coerceAtLeast(0).toLong() * 1000L,
                ),
            )
        }
        val selected = state.value.viewingPlaylist
        if (selected?.playlistId == sharedPlaylistId) {
            val refreshedTracks = social.getPlaylistTracks(sharedPlaylistId)
            _state.update { it.copy(playlistTracks = refreshedTracks) }
        }
        refreshAll()
        _state.update { it.copy(notice = "Se añadieron ${songs.size.coerceAtMost(500)} canciones.") }
    }

    fun addTrack(playlistId: String, track: SocialPlaylistTrack) = launchBusy {
        social.addPlaylistTrack(
            playlistId,
            SocialTrackInput(
                provider = track.provider,
                providerTrackId = track.providerTrackId,
                title = track.title,
                artist = track.artist,
                album = track.album,
                artworkUrl = track.artworkUrl,
                durationMs = track.durationMs,
            ),
        )
        refreshAll()
        _state.update { it.copy(notice = "Canción añadida a la playlist.") }
    }

    fun updateName(name: String) = launchBusy {
        val profile = social.updateName(name)
        userProfile.setUserName(profile.displayName)
        _state.update { it.copy(localName = profile.displayName, notice = "Nombre actualizado.") }
    }

    fun updateProfile(bio: String, favoriteSongIds: List<String>, onSuccess: () -> Unit = {}) = launchBusy {
        if (bio.trim().length > 240) error("La descripción admite hasta 240 caracteres.")
        val localTracks = state.value.likedSongs
            .filter { it.localUri == null && it.thumbnailUrl.startsWith("https://") }
            .associateBy { it.id }
        val existingTracks = state.value.session?.profile?.favoriteTracks.orEmpty().associateBy { it.songId }
        val favoriteTracks = favoriteSongIds.distinct().take(6).mapNotNull { songId ->
            localTracks[songId]?.let { song ->
                SocialProfileTrack(
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    artworkUrl = song.thumbnailUrl,
                    durationMs = song.durationSeconds.coerceAtLeast(0).toLong() * 1000L,
                )
            } ?: existingTracks[songId]
        }
        social.updateProfile(bio, favoriteTracks)
        _state.update { it.copy(notice = "Perfil actualizado.") }
        onSuccess()
    }

    fun updateProfileAvatar(uri: Uri) = launchBusy {
        val mimeType = context.contentResolver.getType(uri)?.lowercase()
            ?: error("No se pudo identificar el formato de la imagen.")
        if (mimeType !in setOf("image/jpeg", "image/png", "image/webp")) {
            error("Elige una imagen JPG, PNG o WebP.")
        }
        val bytes = kotlinx.coroutines.withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { input -> input.readBytes() }
                ?: error("No se pudo leer la imagen seleccionada.")
        }
        if (bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) {
            error("La foto debe pesar menos de 5 MB.")
        }
        social.uploadProfileAvatar(bytes, mimeType)
        _state.update { it.copy(notice = "Foto de perfil actualizada.") }
    }

    fun changePassword(current: String, new: String, confirmation: String) {
        if (new != confirmation) {
            _state.update { it.copy(error = "Las contraseñas nuevas no coinciden.") }
            return
        }
        launchBusy {
            social.changePassword(current, new)
            _state.update { it.copy(notice = "Contraseña cambiada. No se puede mostrar la contraseña guardada.") }
        }
    }

    fun deleteAccount(password: String) = launchBusy {
        social.deleteAccount(password)
        _state.update { it.copy(hasFrikiAccount = false, notice = "Cuenta Friki Auth eliminada.") }
    }

    fun signOut() = viewModelScope.launch {
        runCatching { social.publishActivity(null) }
        social.signOut()
    }

    fun refreshAll() = viewModelScope.launch {
        if (!social.hasActiveSession()) return@launch
        val friends = runCatching { social.listFriends() }.getOrElse { emptyList() }
        val requests = runCatching { social.listFriendRequests() }.getOrElse { emptyList() }
        val playlists = runCatching { social.listPlaylists() }.getOrElse { emptyList() }
        _state.update { it.copy(friends = friends, requests = requests, playlists = playlists) }
    }

    private fun startActivityPublisher() {
        if (activityJob?.isActive == true) return
        activityJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive && social.hasActiveSession()) {
                val profile = state.value.session?.profile
                val song = musicPlayer.currentSong.value
                val shareable = profile?.shareActivity == true && song != null && song.localUri == null &&
                    !song.isLive && song.videoId.isNotBlank()
                runCatching {
                    if (shareable && song != null) {
                        social.publishActivity(
                            videoId = song.videoId,
                            title = song.title,
                            artist = song.artist,
                            artworkUrl = song.thumbnailUrl.ifBlank { null },
                            durationMs = song.durationSeconds.coerceAtLeast(0).toLong() * 1000L,
                            positionMs = musicPlayer.progress.value,
                            isPlaying = musicPlayer.isPlaying.value,
                        )
                    } else {
                        social.publishActivity(null)
                    }
                }
                refreshAll()
                delay(15_000L)
            }
        }
    }

    private suspend fun syncTopTracks(events: List<PlayEvent>, session: FrikiSession?) {
        if (session == null) {
            topTracksUserId = null
            uploadedTopTracksSignature = null
            return
        }
        val topTracks = events.groupBy { it.songId }
            .mapNotNull { (_, plays) ->
                val latest = plays.maxByOrNull { it.playedAtMillis } ?: return@mapNotNull null
                if (latest.songId.isBlank() || !latest.thumbnailUrl.startsWith("https://")) return@mapNotNull null
                SocialProfileTrack(
                    songId = latest.songId,
                    title = latest.title,
                    artist = latest.artist,
                    album = latest.album,
                    artworkUrl = latest.thumbnailUrl,
                    durationMs = latest.durationSeconds.coerceAtLeast(0).toLong() * 1000L,
                    playCount = plays.size,
                )
            }
            .sortedByDescending { it.playCount ?: 0 }
            .take(3)
        val signature = topTracks.joinToString("|") { "${it.songId}:${it.playCount}" }
        if (topTracksUserId != session.profile.userId) {
            topTracksUserId = session.profile.userId
            uploadedTopTracksSignature = session.profile.topTracks.joinToString("|") { "${it.songId}:${it.playCount}" }
        }
        if (signature == uploadedTopTracksSignature) return
        runCatching { social.updateTopTracks(topTracks) }
            .onSuccess { uploadedTopTracksSignature = signature }
    }

    private fun launchBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null, notice = null) }
            runCatching { block() }
                .onFailure { error -> _state.update { it.copy(error = error.message ?: "No se pudo completar la acción.") } }
            _state.update { it.copy(busy = false) }
        }
    }
}
