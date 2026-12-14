/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.room

import com.frikimusic.data.model.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

 



object RoomRelayConfig {
    const val BASE_HTTPS_URL = "https://frikimusic-room-relay.onrender.com"
    const val WS_URL = "wss://frikimusic-room-relay.onrender.com/ws"
}

enum class RoomConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    WAITING_APPROVAL,
    IN_ROOM,
    ERROR,
}

data class RoomUser(
    val userId: String,
    val username: String,
    val isHost: Boolean,
    val isConnected: Boolean,
)

data class RoomPendingJoin(
    val userId: String,
    val username: String,
)

data class RoomChatMessage(
    val userId: String,
    val username: String,
    val message: String,
    val timestampMs: Long,
    val replyTo: String? = null,
    val isMine: Boolean = false,
)

data class RoomSuggestion(
    val suggestionId: String,
    val fromUserId: String,
    val fromUsername: String,
    val track: RoomTrack,
)

 
data class RoomTrack(
    val id: String,
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSeconds: Int,
    val album: String? = null,
    val albumId: String? = null,
) {
    fun toSong(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        durationSeconds = durationSeconds,
        thumbnailUrl = thumbnailUrl,
        videoId = videoId,
        album = album,
        albumId = albumId,
    )

    companion object {
        fun fromSong(song: Song): RoomTrack = RoomTrack(
            id = song.id,
            videoId = song.videoId,
            title = song.title,
            artist = song.artist,
            thumbnailUrl = song.thumbnailUrl,
            durationSeconds = song.durationSeconds,
            album = song.album,
            albumId = song.albumId,
        )
    }
}

data class RoomState(
    val status: RoomConnectionStatus = RoomConnectionStatus.DISCONNECTED,
    val roomCode: String? = null,
    val selfUserId: String? = null,
    val isHost: Boolean = false,
    val users: List<RoomUser> = emptyList(),
    val pendingJoinRequests: List<RoomPendingJoin> = emptyList(),
    val pendingSuggestions: List<RoomSuggestion> = emptyList(),
    val chat: List<RoomChatMessage> = emptyList(),
    val queue: List<RoomTrack> = emptyList(),
    val currentTrack: RoomTrack? = null,
    val isPlaying: Boolean = false,
    val allowParticipantControl: Boolean = false,
    val errorMessage: String? = null,
) {
     
    val canControl: Boolean get() = isHost || allowParticipantControl
}

 

@Serializable
internal data class RoomEnvelope(
    val type: String,
    val payload: JsonObject? = null,
)

@Serializable
internal data class TrackInfoDto(
    val id: String = "",
    val videoId: String = "",
    val title: String = "",
    val artist: String = "",
    val thumbnailUrl: String = "",
    val durationSeconds: Int = 0,
    val album: String? = null,
    val albumId: String? = null,
) {
    fun toRoomTrack(): RoomTrack = RoomTrack(
        id = id,
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        album = album,
        albumId = albumId,
    )

    companion object {
        fun fromRoomTrack(track: RoomTrack): TrackInfoDto = TrackInfoDto(
            id = track.id,
            videoId = track.videoId,
            title = track.title,
            artist = track.artist,
            thumbnailUrl = track.thumbnailUrl,
            durationSeconds = track.durationSeconds,
            album = track.album,
            albumId = track.albumId,
        )
    }
}

@Serializable
internal data class UserDto(
    val user_id: String = "",
    val username: String = "",
    val is_host: Boolean = false,
    val is_connected: Boolean = true,
)

@Serializable
internal data class RoomPublicStateDto(
    val room_code: String = "",
    val host_id: String = "",
    val users: List<UserDto> = emptyList(),
    val current_track: TrackInfoDto? = null,
    val is_playing: Boolean = false,
    val position: Long = 0L,
    val last_update: Long = 0L,
    val volume: Float = 1f,
    val queue: List<TrackInfoDto> = emptyList(),
    val allow_participant_control: Boolean = false,
)
