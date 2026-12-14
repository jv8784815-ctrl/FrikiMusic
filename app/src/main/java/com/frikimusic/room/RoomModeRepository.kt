/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.room

import android.util.Log
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.MusicRepository
import com.frikimusic.player.MusicPlayer
import com.frikimusic.player.QueueManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

 






@Singleton
class RoomModeRepository @Inject constructor(
    private val musicPlayer: MusicPlayer,
    private val queueManager: QueueManager,
    private val musicRepository: MusicRepository,
) {
    companion object {
        private const val TAG = "RoomModeRepository"
        private const val POSITION_DRIFT_TOLERANCE_MS = 2_500L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val relay = RoomRelayClient()

    private val _state = MutableStateFlow(RoomState())
    val state: StateFlow<RoomState> = _state.asStateFlow()

    private var sessionToken: String? = null
    private var pendingUsername: String = ""

     
    @Volatile private var isApplyingRemote = false

    init {
        scope.launch {
            relay.events.collect { envelope -> handleEnvelope(envelope) }
        }
         
         
         
        scope.launch {
            combine(musicPlayer.currentSong, musicPlayer.isPlaying, ::Pair)
                .distinctUntilChanged()
                .drop(1)
                .collect { (song, playing) -> broadcastLocalPlaybackIfNeeded(song, playing) }
        }
        scope.launch {
            queueManager.queue.drop(1).collect { queue ->
                broadcastQueueIfNeeded(queue)
            }
        }
    }

    private fun update(block: (RoomState) -> RoomState) {
        _state.value = block(_state.value)
    }

     

    fun createRoom(username: String) {
        pendingUsername = username
        update { RoomState(status = RoomConnectionStatus.CONNECTING) }
        relay.connect()
        awaitOpenThenSend("create_room") { put("username", username) }
    }

    fun joinRoom(code: String, username: String) {
        pendingUsername = username
        update { RoomState(status = RoomConnectionStatus.CONNECTING) }
        relay.connect()
        awaitOpenThenSend("join_room") {
            put("room_code", code.trim().uppercase())
            put("username", username)
        }
    }

    private fun awaitOpenThenSend(type: String, payload: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) {
        scope.launch {
            val opened = relay.connectionOpen.first()
            if (opened) {
                relay.send(type, payload)
            } else if (_state.value.status == RoomConnectionStatus.CONNECTING) {
                update { it.copy(status = RoomConnectionStatus.ERROR, errorMessage = "No se pudo conectar con el relay de sala") }
            }
        }
    }

    fun approveJoin(userId: String) {
        relay.send("approve_join") { put("user_id", userId) }
    }

    fun rejectJoin(userId: String, reason: String? = null) {
        relay.send("reject_join") {
            put("user_id", userId)
            if (reason != null) put("reason", reason)
        }
    }

    fun kickUser(userId: String) {
        relay.send("kick_user") { put("user_id", userId) }
    }

    fun transferHost(userId: String) {
        relay.send("transfer_host") { put("new_host_id", userId) }
    }

    fun setAllowParticipantControl(allow: Boolean) {
        relay.send("update_room_settings") { put("allow_participant_control", allow) }
    }

    fun sendChat(message: String, replyTo: String? = null) {
        if (message.isBlank()) return
        relay.send("chat") {
            put("message", message.take(500))
            if (replyTo != null) put("reply_to", replyTo)
        }
         
        update {
            it.copy(
                chat = it.chat + RoomChatMessage(
                    userId = it.selfUserId.orEmpty(),
                    username = "Tú",
                    message = message.take(500),
                    timestampMs = System.currentTimeMillis(),
                    replyTo = replyTo,
                    isMine = true,
                ),
            )
        }
    }

    fun suggestTrack(song: Song) {
        relay.send("suggest_track") {
            put("track_info", trackInfoJson(RoomTrack.fromSong(song)))
        }
    }

    fun approveSuggestion(suggestionId: String) {
        relay.send("approve_suggestion") { put("suggestion_id", suggestionId) }
    }

    fun rejectSuggestion(suggestionId: String, reason: String? = null) {
        relay.send("reject_suggestion") {
            put("suggestion_id", suggestionId)
            if (reason != null) put("reason", reason)
        }
    }

     
    fun playTrackInRoom(song: Song) {
        relay.send("playback_action") {
            put("action", "change_track")
            put("track_info", trackInfoJson(RoomTrack.fromSong(song)))
        }
    }

    fun togglePlayPauseInRoom() {
        val playing = _state.value.isPlaying
        relay.send("playback_action") { put("action", if (playing) "pause" else "play") }
    }

    fun seekInRoom(positionMs: Long) {
        relay.send("playback_action") {
            put("action", "seek")
            put("position", positionMs)
        }
    }

    fun leaveRoom() {
        runCatching { relay.send("leave_room") }
        relay.disconnect()
        sessionToken = null
        update { RoomState() }
    }

     

    private fun handleEnvelope(envelope: RoomEnvelope) {
        when (envelope.type) {
            "room_created" -> {
                val userId = envelope.payload?.get("user_id")?.jsonPrimitiveContentOrNull()
                val code = envelope.payload?.get("room_code")?.jsonPrimitiveContentOrNull()
                sessionToken = envelope.payload?.get("session_token")?.jsonPrimitiveContentOrNull()
                update {
                    it.copy(
                        status = RoomConnectionStatus.IN_ROOM,
                        roomCode = code,
                        selfUserId = userId,
                        isHost = true,
                        allowParticipantControl = false,
                    )
                }
            }

            "join_request" -> {
                val userId = envelope.payload?.get("user_id")?.jsonPrimitiveContentOrNull() ?: return
                val username = envelope.payload?.get("username")?.jsonPrimitiveContentOrNull() ?: "Invitado"
                update { it.copy(pendingJoinRequests = it.pendingJoinRequests + RoomPendingJoin(userId, username)) }
            }

            "join_approved" -> {
                val dto = relay.decode(envelope, RoomPublicStateDto.serializer()) ?: return
                sessionToken = envelope.payload?.get("session_token")?.jsonPrimitiveContentOrNull()
                val userId = envelope.payload?.get("user_id")?.jsonPrimitiveContentOrNull()
                applyPublicState(dto, selfUserId = userId, isHost = false, status = RoomConnectionStatus.IN_ROOM)
            }

            "join_rejected" -> {
                val reason = envelope.payload?.get("reason")?.jsonPrimitiveContentOrNull()
                    ?: "El anfitrión rechazó tu pedido de unirte"
                relay.disconnect()
                update { RoomState(status = RoomConnectionStatus.ERROR, errorMessage = reason) }
            }

            "reconnected" -> {
                val state = envelope.payload?.get("state") as? JsonObject ?: return
                val dto = relay.decode(RoomEnvelope("state", state), RoomPublicStateDto.serializer()) ?: return
                val userId = envelope.payload?.get("user_id")?.jsonPrimitiveContentOrNull()
                val isHost = envelope.payload?.get("is_host")?.jsonPrimitiveContentOrNull() == "true"
                applyPublicState(dto, selfUserId = userId, isHost = isHost, status = RoomConnectionStatus.IN_ROOM)
            }

            "user_joined" -> requestSync()

            "user_left", "user_reconnected", "host_changed" -> requestSync()

            "kicked" -> {
                val reason = envelope.payload?.get("reason")?.jsonPrimitiveContentOrNull() ?: "Te expulsaron de la sala"
                relay.disconnect()
                update { RoomState(status = RoomConnectionStatus.ERROR, errorMessage = reason) }
            }

            "sync_playback", "sync_state" -> {
                val currentTrack = (envelope.payload?.get("current_track") as? JsonObject)
                    ?.let { relay.decode(RoomEnvelope("t", it), TrackInfoDto.serializer()) }
                    ?.toRoomTrack()
                val isPlaying = envelope.payload?.get("is_playing")?.jsonPrimitiveContentOrNull() == "true"
                val position = envelope.payload?.get("position")?.jsonPrimitiveContentOrNull()?.toLongOrNull() ?: 0L
                val queue = (envelope.payload?.get("queue") as? kotlinx.serialization.json.JsonArray)
                    ?.mapNotNull { el -> (el as? JsonObject)?.let { relay.decode(RoomEnvelope("t", it), TrackInfoDto.serializer())?.toRoomTrack() } }
                    ?: _state.value.queue
                update { it.copy(currentTrack = currentTrack, isPlaying = isPlaying, queue = queue) }
                applyPlaybackToLocalPlayer(currentTrack, isPlaying, position)
            }

            "suggestion_received" -> {
                val suggestionId = envelope.payload?.get("suggestion_id")?.jsonPrimitiveContentOrNull() ?: return
                val fromUserId = envelope.payload?.get("from_user_id")?.jsonPrimitiveContentOrNull().orEmpty()
                val fromUsername = envelope.payload?.get("from_username")?.jsonPrimitiveContentOrNull() ?: "Invitado"
                val track = (envelope.payload?.get("track_info") as? JsonObject)
                    ?.let { relay.decode(RoomEnvelope("t", it), TrackInfoDto.serializer()) }
                    ?.toRoomTrack() ?: return
                update {
                    it.copy(pendingSuggestions = it.pendingSuggestions + RoomSuggestion(suggestionId, fromUserId, fromUsername, track))
                }
            }

            "suggestion_approved" -> {
                val suggestionId = envelope.payload?.get("suggestion_id")?.jsonPrimitiveContentOrNull()
                update { it.copy(pendingSuggestions = it.pendingSuggestions.filterNot { s -> s.suggestionId == suggestionId }) }
            }

            "suggestion_rejected" -> {
                val suggestionId = envelope.payload?.get("suggestion_id")?.jsonPrimitiveContentOrNull()
                update { it.copy(pendingSuggestions = it.pendingSuggestions.filterNot { s -> s.suggestionId == suggestionId }) }
            }

            "room_settings_changed" -> {
                val allow = envelope.payload?.get("allow_participant_control")?.jsonPrimitiveContentOrNull() == "true"
                update { it.copy(allowParticipantControl = allow) }
            }

            "chat" -> {
                val userId = envelope.payload?.get("user_id")?.jsonPrimitiveContentOrNull().orEmpty()
                if (userId == _state.value.selfUserId) return  
                val username = envelope.payload?.get("username")?.jsonPrimitiveContentOrNull() ?: "Invitado"
                val message = envelope.payload?.get("message")?.jsonPrimitiveContentOrNull().orEmpty()
                val timestamp = envelope.payload?.get("timestamp")?.jsonPrimitiveContentOrNull()?.toLongOrNull()
                    ?: System.currentTimeMillis()
                val replyTo = envelope.payload?.get("reply_to")?.jsonPrimitiveContentOrNull()
                update { it.copy(chat = it.chat + RoomChatMessage(userId, username, message, timestamp, replyTo, isMine = false)) }
            }

            "error" -> {
                val message = envelope.payload?.get("message")?.jsonPrimitiveContentOrNull() ?: "Error desconocido de la sala"
                if (_state.value.status == RoomConnectionStatus.CONNECTING) {
                    update { RoomState(status = RoomConnectionStatus.ERROR, errorMessage = message) }
                } else {
                    update { it.copy(errorMessage = message) }
                }
            }

            "pong" -> Unit
        }
    }

    private fun applyPublicState(
        dto: RoomPublicStateDto,
        selfUserId: String?,
        isHost: Boolean,
        status: RoomConnectionStatus,
    ) {
        val users = dto.users.map { RoomUser(it.user_id, it.username, it.is_host, it.is_connected) }
        val currentTrack = dto.current_track?.toRoomTrack()
        update {
            it.copy(
                status = status,
                roomCode = dto.room_code,
                selfUserId = selfUserId ?: it.selfUserId,
                isHost = isHost,
                users = users,
                queue = dto.queue.map { t -> t.toRoomTrack() },
                currentTrack = currentTrack,
                isPlaying = dto.is_playing,
                allowParticipantControl = dto.allow_participant_control,
            )
        }
        applyPlaybackToLocalPlayer(currentTrack, dto.is_playing, dto.position)
    }

    fun requestSync() {
        if (_state.value.status != RoomConnectionStatus.IN_ROOM) return
        relay.send("request_sync")
    }

    fun clearError() {
        update { it.copy(errorMessage = null) }
    }

     

    private fun applyPlaybackToLocalPlayer(track: RoomTrack?, playing: Boolean, positionMs: Long) {
        if (track == null) return
        isApplyingRemote = true
        scope.launch {
            try {
                val current = musicPlayer.currentSong.value
                if (current?.videoId != track.videoId) {
                    val streamUrl = runCatching { musicRepository.getAudioStreamUrl(track.toSong()) }.getOrNull()
                    if (streamUrl != null) {
                        musicPlayer.playSong(track.toSong(), streamUrl)
                        if (positionMs > 500) musicPlayer.seekTo(positionMs)
                        if (!playing) musicPlayer.player.pause()
                    }
                } else {
                    if (musicPlayer.isPlaying.value != playing) {
                        if (playing) musicPlayer.player.play() else musicPlayer.player.pause()
                    }
                    val drift = kotlin.math.abs(musicPlayer.player.currentPosition - positionMs)
                    if (drift > POSITION_DRIFT_TOLERANCE_MS) {
                        musicPlayer.seekTo(positionMs)
                    }
                }
            } finally {
                isApplyingRemote = false
            }
        }
    }

    private var lastBroadcastTrackId: String? = null
    private var lastBroadcastPlaying: Boolean? = null

    private fun broadcastLocalPlaybackIfNeeded(song: Song?, playing: Boolean) {
        val current = _state.value
        if (current.status != RoomConnectionStatus.IN_ROOM || !current.canControl) return
        if (isApplyingRemote) return
        if (song == null) return

        if (song.id != lastBroadcastTrackId) {
            lastBroadcastTrackId = song.id
            lastBroadcastPlaying = playing
            relay.send("playback_action") {
                put("action", "change_track")
                put("track_info", trackInfoJson(RoomTrack.fromSong(song)))
            }
            return
        }
        if (playing != lastBroadcastPlaying) {
            lastBroadcastPlaying = playing
            relay.send("playback_action") { put("action", if (playing) "play" else "pause") }
        }
    }

    private fun broadcastQueueIfNeeded(queue: List<Song>) {
        val current = _state.value
        if (current.status != RoomConnectionStatus.IN_ROOM || !current.canControl) return
        relay.send("playback_action") {
            put("action", "sync_queue")
            put("queue", buildJsonArray { queue.forEach { add(trackInfoJson(RoomTrack.fromSong(it))) } })
        }
    }

    private fun trackInfoJson(track: RoomTrack): JsonObject = buildJsonObject {
        put("id", track.id)
        put("videoId", track.videoId)
        put("title", track.title)
        put("artist", track.artist)
        put("thumbnailUrl", track.thumbnailUrl)
        put("durationSeconds", track.durationSeconds)
        track.album?.let { put("album", it) }
        track.albumId?.let { put("albumId", it) }
    }
}

private fun kotlinx.serialization.json.JsonElement.jsonPrimitiveContentOrNull(): String? =
    (this as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
