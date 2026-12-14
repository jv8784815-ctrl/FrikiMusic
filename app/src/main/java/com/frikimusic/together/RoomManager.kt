/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.together

import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.player.MusicPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

enum class RoomRole { NONE, HOST, GUEST }

data class RoomUiState(
    val role: RoomRole = RoomRole.NONE,
    val roomCode: String? = null,
    val myUserId: String? = null,
    val users: List<RoomUserInfo> = emptyList(),
    val pendingJoinRequests: List<JoinRequestPayload> = emptyList(),
    val allowParticipantControl: Boolean = false,
    val queue: List<RoomTrackInfo> = emptyList(),
    val currentTrack: RoomTrackInfo? = null,
    val chatMessages: List<ChatMessagePayload> = emptyList(),
    val connectionState: RoomSocketState = RoomSocketState.DISCONNECTED,
    val errorMessage: String? = null,
) {
    val isInRoom: Boolean get() = role != RoomRole.NONE && roomCode != null
    fun canControl(): Boolean = role == RoomRole.HOST || (role == RoomRole.GUEST && allowParticipantControl)
}

@Singleton
class RoomManager @Inject constructor(
    private val client: RoomClient,
    private val config: RoomServerConfig,
    private val musicPlayer: MusicPlayer,
    private val musicRepository: MusicRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(RoomUiState())
    val state: StateFlow<RoomUiState> = _state.asStateFlow()

    val rawEvents: SharedFlow<RoomEvent> = client.events

    private var pendingUsername: String = "Yo"
    private var lastAppliedTrackId: String? = null

    init {
        scope.launch {
            client.events.collect { event -> handleEvent(event) }
        }
        scope.launch {
            client.socketState.collect { socketState ->
                _state.update { it.copy(connectionState = socketState) }
            }
        }
    }

    fun createRoom(username: String) {
        pendingUsername = username.ifBlank { "Anfitrion" }
        config.saveUsername(pendingUsername)
        _state.update { RoomUiState(role = RoomRole.NONE) }
        runAfterConnected { client.createRoom(pendingUsername) }
    }

    fun joinRoom(roomCode: String, username: String) {
        pendingUsername = username.ifBlank { "Invitado" }
        config.saveUsername(pendingUsername)
        _state.update { RoomUiState(role = RoomRole.NONE) }
        runAfterConnected { client.joinRoom(roomCode.trim().uppercase(), pendingUsername) }
    }

    fun tryResumeSavedSession() {
        if (_state.value.isInRoom) return
        val saved = config.loadSession() ?: return
        pendingUsername = saved.username
        runAfterConnected { client.reconnectSession(saved.sessionToken) }
    }

    private fun runAfterConnected(action: () -> Unit) {
        client.connect()
        scope.launch {
            val open = withTimeoutOrNull(60_000) {
                client.socketState.filter { it == RoomSocketState.OPEN }.first()
            }
            if (open != null) {
                action()
            } else {
                _state.update { it.copy(errorMessage = "No se pudo conectar al relay. Intenta de nuevo en un momento.") }
            }
        }
    }

    private fun handleEvent(event: RoomEvent) {
        when (event) {
            is RoomEvent.RoomCreated -> {
                config.saveSession(event.payload.sessionToken, event.payload.roomCode, true, pendingUsername)
                _state.update {
                    it.copy(
                        role = RoomRole.HOST,
                        roomCode = event.payload.roomCode,
                        myUserId = event.payload.userId,
                        users = listOf(RoomUserInfo(event.payload.userId, pendingUsername, isHost = true)),
                    )
                }
            }

            is RoomEvent.JoinApproved -> {
                config.saveSession(event.payload.sessionToken, event.payload.roomCode, false, pendingUsername)
                applyRoomState(event.payload.state)
                _state.update {
                    it.copy(role = RoomRole.GUEST, roomCode = event.payload.roomCode, myUserId = event.payload.userId)
                }
            }

            is RoomEvent.JoinRejected -> {
                config.clearSession()
                _state.update { RoomUiState(errorMessage = event.payload.reason) }
            }

            is RoomEvent.Reconnected -> {
                applyRoomState(event.payload.state)
                _state.update {
                    it.copy(
                        role = if (event.payload.isHost) RoomRole.HOST else RoomRole.GUEST,
                        roomCode = event.payload.roomCode,
                        myUserId = event.payload.userId,
                    )
                }
            }

            is RoomEvent.JoinRequest -> {
                _state.update { it.copy(pendingJoinRequests = it.pendingJoinRequests + event.payload) }
            }

            is RoomEvent.UserJoined -> {
                _state.update { s ->
                    val already = s.users.any { it.userId == event.payload.userId }
                    val updated = if (already) s.users else s.users + RoomUserInfo(event.payload.userId, event.payload.username, isHost = false)
                    s.copy(users = updated)
                }
            }

            is RoomEvent.UserLeft -> {
                _state.update { s -> s.copy(users = s.users.filterNot { it.userId == event.payload.userId }) }
            }

            is RoomEvent.UserReconnected -> {
                _state.update { s ->
                    s.copy(users = s.users.map { if (it.userId == event.payload.userId) it.copy(isConnected = true) else it })
                }
            }

            is RoomEvent.HostChanged -> {
                _state.update { s ->
                    s.copy(
                        role = if (event.payload.newHostId == s.myUserId) RoomRole.HOST else RoomRole.GUEST,
                        users = s.users.map { it.copy(isHost = it.userId == event.payload.newHostId) },
                    )
                }
            }

            is RoomEvent.Kicked -> {
                config.clearSession()
                _state.update { RoomUiState(errorMessage = "Te expulsaron de la sala: ${event.payload.reason}") }
            }

            is RoomEvent.RoomSettingsChanged -> {
                _state.update { it.copy(allowParticipantControl = event.payload.allowParticipantControl) }
            }

            is RoomEvent.SyncPlayback -> applyRemotePlayback(event.payload)

            is RoomEvent.SyncState -> {
                _state.update { it.copy(currentTrack = event.payload.currentTrack, queue = event.payload.queue) }
                applyRemotePlaybackIfGuest(
                    currentTrack = event.payload.currentTrack,
                    isPlaying = event.payload.isPlaying,
                    position = event.payload.position,
                    lastUpdate = event.payload.lastUpdate,
                    serverTime = event.payload.lastUpdate,
                )
            }

            is RoomEvent.SocketClosed -> {
                _state.update { it.copy(connectionState = RoomSocketState.DISCONNECTED) }
            }

            is RoomEvent.Chat -> {
                _state.update { it.copy(chatMessages = (it.chatMessages + event.payload).takeLast(200)) }
            }

            is RoomEvent.ServerError -> {
                _state.update { it.copy(errorMessage = event.payload.message) }
            }

            else -> Unit
        }
    }

    private fun applyRoomState(state: RoomStatePayload) {
        _state.update {
            it.copy(
                users = state.users,
                allowParticipantControl = state.allowParticipantControl,
                queue = state.queue,
                currentTrack = state.currentTrack,
            )
        }
        applyRemotePlaybackIfGuest(
            currentTrack = state.currentTrack,
            isPlaying = state.isPlaying,
            position = state.position,
            lastUpdate = state.lastUpdate,
            serverTime = state.lastUpdate,
        )
    }

    private fun applyRemotePlayback(payload: SyncPlaybackPayload) {
        _state.update { it.copy(currentTrack = payload.currentTrack, queue = payload.queue) }
        applyRemotePlaybackIfGuest(
            currentTrack = payload.currentTrack,
            isPlaying = payload.isPlaying,
            position = payload.position,
            lastUpdate = payload.lastUpdate,
            serverTime = payload.serverTime,
        )
    }

    private fun applyRemotePlaybackIfGuest(
        currentTrack: RoomTrackInfo?,
        isPlaying: Boolean,
        position: Long,
        lastUpdate: Long,
        serverTime: Long,
    ) {
        if (_state.value.role != RoomRole.GUEST) return
        scope.launch {
            if (currentTrack != null && currentTrack.id != lastAppliedTrackId) {
                lastAppliedTrackId = currentTrack.id
                val streamUrl = runCatching { musicRepository.getAudioStreamUrl(currentTrack.toSong()) }.getOrNull()
                if (streamUrl != null) {
                    withContext(Dispatchers.Main) { musicPlayer.playSong(currentTrack.toSong(), streamUrl) }
                }
            }
            val networkDelay = (System.currentTimeMillis() - serverTime).coerceIn(0, 5_000)
            val targetPosition = position + if (isPlaying) networkDelay else 0
            withContext(Dispatchers.Main) {
                musicPlayer.seekTo(targetPosition)
                if (isPlaying) musicPlayer.player.play() else musicPlayer.player.pause()
            }
        }
    }

    private fun isPrivileged(): Boolean = _state.value.canControl()

    fun hostOrControllerPlay() {
        if (!isPrivileged()) return
        scope.launch(Dispatchers.Main) { musicPlayer.player.play() }
        client.playbackAction(PlaybackActionPayload(action = PlaybackAction.PLAY))
    }

    fun hostOrControllerPause() {
        if (!isPrivileged()) return
        scope.launch(Dispatchers.Main) { musicPlayer.player.pause() }
        client.playbackAction(PlaybackActionPayload(action = PlaybackAction.PAUSE))
    }

    fun hostOrControllerSeek(positionMs: Long) {
        if (!isPrivileged()) return
        scope.launch(Dispatchers.Main) { musicPlayer.seekTo(positionMs) }
        client.playbackAction(PlaybackActionPayload(action = PlaybackAction.SEEK, position = positionMs))
    }

    fun hostOrControllerChangeTrack(song: Song) {
        if (!isPrivileged()) return
        val track = song.toRoomTrackInfo()
        lastAppliedTrackId = track.id
        scope.launch {
            val streamUrl = runCatching { musicRepository.getAudioStreamUrl(song) }.getOrNull()
            if (streamUrl != null) {
                withContext(Dispatchers.Main) { musicPlayer.playSong(song, streamUrl) }
            }
        }
        client.playbackAction(PlaybackActionPayload(action = PlaybackAction.CHANGE_TRACK, trackInfo = track))
    }

    fun suggestTrack(song: Song) {
        if (_state.value.role != RoomRole.GUEST) return
        client.suggestTrack(song.toRoomTrackInfo(suggestedBy = _state.value.myUserId))
    }

    fun approveSuggestion(suggestionId: String) {
        if (_state.value.role != RoomRole.HOST) return
        client.approveSuggestion(suggestionId)
    }

    fun rejectSuggestion(suggestionId: String, reason: String? = null) {
        if (_state.value.role != RoomRole.HOST) return
        client.rejectSuggestion(suggestionId, reason)
    }

    fun approveJoin(userId: String) {
        if (_state.value.role != RoomRole.HOST) return
        client.approveJoin(userId)
        _state.update { it.copy(pendingJoinRequests = it.pendingJoinRequests.filterNot { r -> r.userId == userId }) }
    }

    fun rejectJoin(userId: String, reason: String? = null) {
        if (_state.value.role != RoomRole.HOST) return
        client.rejectJoin(userId, reason)
        _state.update { it.copy(pendingJoinRequests = it.pendingJoinRequests.filterNot { r -> r.userId == userId }) }
    }

    fun kickUser(userId: String, reason: String? = null) {
        if (_state.value.role != RoomRole.HOST) return
        client.kickUser(userId, reason)
    }

    fun setAllowParticipantControl(allow: Boolean) {
        if (_state.value.role != RoomRole.HOST) return
        client.updateRoomSettings(allow)
    }

    fun sendChat(message: String) {
        if (!_state.value.isInRoom || message.isBlank()) return
        client.chat(message.trim())
    }

    fun leaveRoom() {
        client.leaveRoom()
        client.disconnect()
        config.clearSession()
        lastAppliedTrackId = null
        _state.value = RoomUiState()
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
