/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.together

import com.frikimusic.data.model.Song
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

object RoomMessageType {
    const val CREATE_ROOM = "create_room"
    const val JOIN_ROOM = "join_room"
    const val LEAVE_ROOM = "leave_room"
    const val RECONNECT = "reconnect"
    const val APPROVE_JOIN = "approve_join"
    const val REJECT_JOIN = "reject_join"
    const val PLAYBACK_ACTION = "playback_action"
    const val REQUEST_SYNC = "request_sync"
    const val SUGGEST_TRACK = "suggest_track"
    const val APPROVE_SUGGESTION = "approve_suggestion"
    const val REJECT_SUGGESTION = "reject_suggestion"
    const val UPDATE_ROOM_SETTINGS = "update_room_settings"
    const val CHAT = "chat"
    const val KICK_USER = "kick_user"
    const val TRANSFER_HOST = "transfer_host"
    const val PING = "ping"

    const val ROOM_CREATED = "room_created"
    const val JOIN_REQUEST = "join_request"
    const val JOIN_APPROVED = "join_approved"
    const val JOIN_REJECTED = "join_rejected"
    const val USER_JOINED = "user_joined"
    const val USER_LEFT = "user_left"
    const val USER_RECONNECTED = "user_reconnected"
    const val RECONNECTED = "reconnected"
    const val SYNC_PLAYBACK = "sync_playback"
    const val SYNC_STATE = "sync_state"
    const val ERROR = "error"
    const val PONG = "pong"
    const val HOST_CHANGED = "host_changed"
    const val KICKED = "kicked"
    const val ROOM_SETTINGS_CHANGED = "room_settings_changed"
    const val SUGGESTION_RECEIVED = "suggestion_received"
    const val SUGGESTION_APPROVED = "suggestion_approved"
    const val SUGGESTION_REJECTED = "suggestion_rejected"
}

object PlaybackAction {
    const val PLAY = "play"
    const val PAUSE = "pause"
    const val SEEK = "seek"
    const val CHANGE_TRACK = "change_track"
    const val QUEUE_ADD = "queue_add"
    const val QUEUE_REMOVE = "queue_remove"
    const val QUEUE_CLEAR = "queue_clear"
    const val SYNC_QUEUE = "sync_queue"
    const val SET_VOLUME = "set_volume"
}

@Serializable
data class RoomEnvelope(
    val type: String,
    val payload: JsonElement? = null,
)

@Serializable
data class RoomTrackInfo(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val duration: Long,
    val thumbnail: String? = null,
    @SerialName("video_id") val videoId: String,
    @SerialName("suggested_by") val suggestedBy: String? = null,
)

fun Song.toRoomTrackInfo(suggestedBy: String? = null): RoomTrackInfo = RoomTrackInfo(
    id = videoId,
    title = title,
    artist = artist,
    album = album,
    duration = durationSeconds * 1000L,
    thumbnail = thumbnailUrl,
    videoId = videoId,
    suggestedBy = suggestedBy,
)

fun RoomTrackInfo.toSong(): Song = Song(
    id = id,
    title = title,
    artist = artist,
    durationSeconds = (duration / 1000L).toInt(),
    thumbnailUrl = thumbnail.orEmpty(),
    videoId = videoId,
    album = album,
)

@Serializable
data class RoomUserInfo(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("is_host") val isHost: Boolean,
    @SerialName("is_connected") val isConnected: Boolean = true,
)

@Serializable
data class RoomStatePayload(
    @SerialName("room_code") val roomCode: String,
    @SerialName("host_id") val hostId: String,
    val users: List<RoomUserInfo>,
    @SerialName("current_track") val currentTrack: RoomTrackInfo? = null,
    @SerialName("is_playing") val isPlaying: Boolean,
    val position: Long,
    @SerialName("last_update") val lastUpdate: Long,
    val volume: Float = 1f,
    val queue: List<RoomTrackInfo> = emptyList(),
    @SerialName("allow_participant_control") val allowParticipantControl: Boolean = false,
)

@Serializable
data class CreateRoomPayload(val username: String)

@Serializable
data class JoinRoomPayload(@SerialName("room_code") val roomCode: String, val username: String)

@Serializable
data class ReconnectPayload(@SerialName("session_token") val sessionToken: String)

@Serializable
data class UserIdPayload(@SerialName("user_id") val userId: String, val reason: String? = null)

@Serializable
data class NewHostPayload(@SerialName("new_host_id") val newHostId: String)

@Serializable
data class PlaybackActionPayload(
    val action: String,
    @SerialName("track_id") val trackId: String? = null,
    val position: Long? = null,
    @SerialName("track_info") val trackInfo: RoomTrackInfo? = null,
    @SerialName("insert_next") val insertNext: Boolean? = null,
    val queue: List<RoomTrackInfo>? = null,
    val volume: Float? = null,
)

@Serializable
data class ChatPayload(val message: String, @SerialName("reply_to") val replyTo: RepliedMessage? = null)

@Serializable
data class RepliedMessage(val username: String, val message: String)

@Serializable
data class ChatMessagePayload(
    @SerialName("user_id") val userId: String,
    val username: String,
    val message: String,
    val timestamp: Long,
    @SerialName("reply_to") val replyTo: RepliedMessage? = null,
)

@Serializable
data class SuggestTrackPayload(@SerialName("track_info") val trackInfo: RoomTrackInfo)

@Serializable
data class SuggestionIdPayload(@SerialName("suggestion_id") val suggestionId: String, val reason: String? = null)

@Serializable
data class SuggestionReceivedPayload(
    @SerialName("suggestion_id") val suggestionId: String,
    @SerialName("from_user_id") val fromUserId: String,
    @SerialName("from_username") val fromUsername: String,
    @SerialName("track_info") val trackInfo: RoomTrackInfo,
)

@Serializable
data class SuggestionApprovedPayload(
    @SerialName("suggestion_id") val suggestionId: String,
    @SerialName("track_info") val trackInfo: RoomTrackInfo,
)

@Serializable
data class UpdateRoomSettingsPayload(@SerialName("allow_participant_control") val allowParticipantControl: Boolean)

@Serializable
data class RoomCreatedPayload(
    @SerialName("room_code") val roomCode: String,
    @SerialName("user_id") val userId: String,
    @SerialName("session_token") val sessionToken: String,
)

@Serializable
data class JoinRequestPayload(@SerialName("user_id") val userId: String, val username: String)

@Serializable
data class JoinApprovedPayload(
    @SerialName("room_code") val roomCode: String,
    @SerialName("user_id") val userId: String,
    @SerialName("session_token") val sessionToken: String,
    val state: RoomStatePayload,
)

@Serializable
data class JoinRejectedPayload(val reason: String)

@Serializable
data class UserEventPayload(@SerialName("user_id") val userId: String, val username: String)

@Serializable
data class SyncPlaybackPayload(
    @SerialName("current_track") val currentTrack: RoomTrackInfo?,
    @SerialName("is_playing") val isPlaying: Boolean,
    val position: Long,
    @SerialName("last_update") val lastUpdate: Long,
    val queue: List<RoomTrackInfo> = emptyList(),
    val volume: Float = 1f,
    @SerialName("server_time") val serverTime: Long,
)

@Serializable
data class SyncStatePayload(
    @SerialName("current_track") val currentTrack: RoomTrackInfo?,
    @SerialName("is_playing") val isPlaying: Boolean,
    val position: Long,
    @SerialName("last_update") val lastUpdate: Long,
    val queue: List<RoomTrackInfo> = emptyList(),
    val volume: Float = 1f,
)

@Serializable
data class ErrorPayload(val code: String? = null, val message: String)

@Serializable
data class HostChangedPayload(
    @SerialName("new_host_id") val newHostId: String,
    @SerialName("new_host_name") val newHostName: String,
)

@Serializable
data class KickedPayload(val reason: String)

@Serializable
data class RoomSettingsChangedPayload(@SerialName("allow_participant_control") val allowParticipantControl: Boolean)

@Serializable
data class ReconnectedPayload(
    @SerialName("room_code") val roomCode: String,
    @SerialName("user_id") val userId: String,
    @SerialName("is_host") val isHost: Boolean,
    val state: RoomStatePayload,
)
