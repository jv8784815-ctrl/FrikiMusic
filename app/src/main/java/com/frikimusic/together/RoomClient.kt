/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.together

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class RoomSocketState { DISCONNECTED, CONNECTING, OPEN }

sealed interface RoomEvent {
    data class RoomCreated(val payload: RoomCreatedPayload) : RoomEvent
    data class JoinRequest(val payload: JoinRequestPayload) : RoomEvent
    data class JoinApproved(val payload: JoinApprovedPayload) : RoomEvent
    data class JoinRejected(val payload: JoinRejectedPayload) : RoomEvent
    data class Reconnected(val payload: ReconnectedPayload) : RoomEvent
    data class UserJoined(val payload: UserEventPayload) : RoomEvent
    data class UserLeft(val payload: UserEventPayload) : RoomEvent
    data class UserReconnected(val payload: UserEventPayload) : RoomEvent
    data class SyncPlayback(val payload: SyncPlaybackPayload) : RoomEvent
    data class SyncState(val payload: SyncStatePayload) : RoomEvent
    data class HostChanged(val payload: HostChangedPayload) : RoomEvent
    data class Kicked(val payload: KickedPayload) : RoomEvent
    data class RoomSettingsChanged(val payload: RoomSettingsChangedPayload) : RoomEvent
    data class SuggestionReceived(val payload: SuggestionReceivedPayload) : RoomEvent
    data class SuggestionApproved(val payload: SuggestionApprovedPayload) : RoomEvent
    data class SuggestionRejected(val payload: SuggestionIdPayload) : RoomEvent
    data class Chat(val payload: ChatMessagePayload) : RoomEvent
    data class ServerError(val payload: ErrorPayload) : RoomEvent
    data object Pong : RoomEvent
    data class SocketClosed(val reason: String?) : RoomEvent
}

@Singleton
class RoomClient @Inject constructor(
    private val config: RoomServerConfig,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var webSocket: WebSocket? = null

    private val _socketState = MutableStateFlow(RoomSocketState.DISCONNECTED)
    val socketState: StateFlow<RoomSocketState> = _socketState.asStateFlow()

    private val _events = MutableSharedFlow<RoomEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<RoomEvent> = _events.asSharedFlow()

    fun connect() {
        if (_socketState.value != RoomSocketState.DISCONNECTED) return
        _socketState.value = RoomSocketState.CONNECTING
        val request = Request.Builder().url(config.serverUrl.value).build()
        webSocket = httpClient.newWebSocket(request, listener)
    }

    fun disconnect() {
        webSocket?.close(1000, "bye")
        webSocket = null
        _socketState.value = RoomSocketState.DISCONNECTED
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            _socketState.value = RoomSocketState.OPEN
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            handleIncoming(text)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            _socketState.value = RoomSocketState.DISCONNECTED
            scope.launch { _events.emit(RoomEvent.SocketClosed(reason)) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.w(TAG, "socket failure", t)
            _socketState.value = RoomSocketState.DISCONNECTED
            scope.launch { _events.emit(RoomEvent.SocketClosed(t.message)) }
        }
    }

    private fun handleIncoming(text: String) {
        val envelope = runCatching { json.decodeFromString(RoomEnvelope.serializer(), text) }.getOrNull() ?: return
        val payloadElement = envelope.payload
        val event = runCatching { decodeEvent(envelope.type, payloadElement) }.getOrNull() ?: return
        scope.launch { _events.emit(event) }
    }

    private fun decodeEvent(type: String, payload: JsonElement?): RoomEvent? {
        if (type == RoomMessageType.PONG) return RoomEvent.Pong
        val p = payload ?: return null
        return when (type) {
            RoomMessageType.ROOM_CREATED -> RoomEvent.RoomCreated(json.decodeFromJsonElement(p))
            RoomMessageType.JOIN_REQUEST -> RoomEvent.JoinRequest(json.decodeFromJsonElement(p))
            RoomMessageType.JOIN_APPROVED -> RoomEvent.JoinApproved(json.decodeFromJsonElement(p))
            RoomMessageType.JOIN_REJECTED -> RoomEvent.JoinRejected(json.decodeFromJsonElement(p))
            RoomMessageType.RECONNECTED -> RoomEvent.Reconnected(json.decodeFromJsonElement(p))
            RoomMessageType.USER_JOINED -> RoomEvent.UserJoined(json.decodeFromJsonElement(p))
            RoomMessageType.USER_LEFT -> RoomEvent.UserLeft(json.decodeFromJsonElement(p))
            RoomMessageType.USER_RECONNECTED -> RoomEvent.UserReconnected(json.decodeFromJsonElement(p))
            RoomMessageType.SYNC_PLAYBACK -> RoomEvent.SyncPlayback(json.decodeFromJsonElement(p))
            RoomMessageType.SYNC_STATE -> RoomEvent.SyncState(json.decodeFromJsonElement(p))
            RoomMessageType.HOST_CHANGED -> RoomEvent.HostChanged(json.decodeFromJsonElement(p))
            RoomMessageType.KICKED -> RoomEvent.Kicked(json.decodeFromJsonElement(p))
            RoomMessageType.ROOM_SETTINGS_CHANGED -> RoomEvent.RoomSettingsChanged(json.decodeFromJsonElement(p))
            RoomMessageType.SUGGESTION_RECEIVED -> RoomEvent.SuggestionReceived(json.decodeFromJsonElement(p))
            RoomMessageType.SUGGESTION_APPROVED -> RoomEvent.SuggestionApproved(json.decodeFromJsonElement(p))
            RoomMessageType.SUGGESTION_REJECTED -> RoomEvent.SuggestionRejected(json.decodeFromJsonElement(p))
            RoomMessageType.CHAT -> RoomEvent.Chat(json.decodeFromJsonElement(p))
            RoomMessageType.ERROR -> RoomEvent.ServerError(json.decodeFromJsonElement(p))
            else -> null
        }
    }

    private inline fun <reified T> send(type: String, payload: T) {
        val element = json.encodeToJsonElement(payload)
        val envelope = RoomEnvelope(type = type, payload = element)
        webSocket?.send(json.encodeToString(envelope))
    }

    fun createRoom(username: String) = send(RoomMessageType.CREATE_ROOM, CreateRoomPayload(username))

    fun joinRoom(roomCode: String, username: String) =
        send(RoomMessageType.JOIN_ROOM, JoinRoomPayload(roomCode, username))

    fun reconnectSession(sessionToken: String) =
        send(RoomMessageType.RECONNECT, ReconnectPayload(sessionToken))

    fun approveJoin(userId: String) = send(RoomMessageType.APPROVE_JOIN, UserIdPayload(userId))

    fun rejectJoin(userId: String, reason: String? = null) =
        send(RoomMessageType.REJECT_JOIN, UserIdPayload(userId, reason))

    fun playbackAction(payload: PlaybackActionPayload) = send(RoomMessageType.PLAYBACK_ACTION, payload)

    fun requestSync() = webSocket?.send(json.encodeToString(RoomEnvelope(RoomMessageType.REQUEST_SYNC)))

    fun suggestTrack(track: RoomTrackInfo) = send(RoomMessageType.SUGGEST_TRACK, SuggestTrackPayload(track))

    fun approveSuggestion(suggestionId: String) =
        send(RoomMessageType.APPROVE_SUGGESTION, SuggestionIdPayload(suggestionId))

    fun rejectSuggestion(suggestionId: String, reason: String? = null) =
        send(RoomMessageType.REJECT_SUGGESTION, SuggestionIdPayload(suggestionId, reason))

    fun updateRoomSettings(allowParticipantControl: Boolean) =
        send(RoomMessageType.UPDATE_ROOM_SETTINGS, UpdateRoomSettingsPayload(allowParticipantControl))

    fun chat(message: String, replyTo: RepliedMessage? = null) =
        send(RoomMessageType.CHAT, ChatPayload(message, replyTo))

    fun kickUser(userId: String, reason: String? = null) =
        send(RoomMessageType.KICK_USER, UserIdPayload(userId, reason))

    fun transferHost(newHostId: String) =
        send(RoomMessageType.TRANSFER_HOST, NewHostPayload(newHostId))

    fun leaveRoom() {
        webSocket?.send(json.encodeToString(RoomEnvelope(RoomMessageType.LEAVE_ROOM)))
    }

    fun ping() {
        webSocket?.send(json.encodeToString(RoomEnvelope(RoomMessageType.PING)))
    }

    companion object {
        private const val TAG = "RoomClient"
    }
}
