/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.social

import android.content.Context
import com.frikimusic.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class FrikiSocialProfile(
    @SerializedName("user_id")
    val userId: String,
    @SerializedName("display_name")
    val displayName: String,
    @SerializedName("username")
    val username: String?,
    @SerializedName("avatar_url")
    val avatarUrl: String?,
    @SerializedName("share_activity")
    val shareActivity: Boolean = false,
    val bio: String = "",
    @SerializedName("favorite_tracks")
    val favoriteTracks: List<SocialProfileTrack> = emptyList(),
    @SerializedName("top_tracks")
    val topTracks: List<SocialProfileTrack> = emptyList(),
    @SerializedName("account_title")
    val accountTitle: String = "user",
    @SerializedName("friend_count")
    val friendCount: Int = 0,
    @SerializedName("playlist_count")
    val playlistCount: Int = 0,
    @SerializedName("mutual_friends")
    val mutualFriends: Int = 0,
    @SerializedName("avatar_shape")
    val avatarShape: String? = null,
)

data class SocialProfileTrack(
    @SerializedName("song_id")
    val songId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    @SerializedName("artwork_url")
    val artworkUrl: String? = null,
    @SerializedName("duration_ms")
    val durationMs: Long? = null,
    @SerializedName("play_count")
    val playCount: Int? = null,
)

data class FrikiSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val profile: FrikiSocialProfile,
)

data class SocialPerson(
    @SerializedName("user_id")
    val userId: String,
    @SerializedName("display_name")
    val displayName: String,
    @SerializedName("username")
    val username: String?,
    @SerializedName("avatar_url")
    val avatarUrl: String?,
    @SerializedName("account_title")
    val accountTitle: String = "user",
    @SerializedName("is_friend")
    val isFriend: Boolean = false,
    @SerializedName("request_status")
    val requestStatus: String? = null,
    @SerializedName("is_playing")
    val isPlaying: Boolean = false,
    @SerializedName("video_id")
    val videoId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    @SerializedName("artwork_url")
    val artworkUrl: String? = null,
    @SerializedName("activity_updated_at")
    val activityUpdatedAt: String? = null,
    @SerializedName("avatar_shape")
    val avatarShape: String? = null,
)

data class SocialFriendRequest(
    @SerializedName("request_id")
    val requestId: String,
    @SerializedName("other_user_id")
    val otherUserId: String,
    @SerializedName("display_name")
    val displayName: String,
    @SerializedName("username")
    val username: String?,
    @SerializedName("avatar_url")
    val avatarUrl: String?,
    @SerializedName("account_title")
    val accountTitle: String = "user",
    val direction: String,
    @SerializedName("created_at")
    val createdAt: String,
    @SerializedName("avatar_shape")
    val avatarShape: String? = null,
)

data class SocialPlaylist(
    @SerializedName("playlist_id")
    val playlistId: String,
    val name: String,
    val description: String?,
    @SerializedName("artwork_url")
    val artworkUrl: String?,
    @SerializedName("owner_id")
    val ownerId: String,
    @SerializedName("owner_name")
    val ownerName: String?,
    val role: String,
    @SerializedName("track_count")
    val trackCount: Long,
    @SerializedName("updated_at")
    val updatedAt: String,
)

data class SocialPlaylistTrack(
    @SerializedName("track_id")
    val trackId: String,
    @SerializedName("track_position")
    val position: Int,
    val provider: String,
    @SerializedName("provider_track_id")
    val providerTrackId: String,
    val title: String,
    val artist: String,
    val album: String?,
    @SerializedName("artwork_url")
    val artworkUrl: String?,
    @SerializedName("duration_ms")
    val durationMs: Long?,
    @SerializedName("added_by")
    val addedBy: String?,
)

data class SocialMessage(
    val id: String,
    @SerializedName("conversation_id")
    val conversationId: String,
    @SerializedName("sender_id")
    val senderId: String,
    val body: String,
    @SerializedName("created_at")
    val createdAt: String,
    @SerializedName("edited_at")
    val editedAt: String?,
    @SerializedName("deleted_at")
    val deletedAt: String?,
)

data class SocialTrackInput(
    val provider: String = "youtube_music",
    val providerTrackId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long? = null,
)

@Singleton
class FrikiSocialRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val gson = Gson()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
    private val refreshMutex = Mutex()
    private val sessionStore = SecureSessionStore(context)
    private val storeScope = CoroutineScope(SupervisorJob() + Executors.newSingleThreadExecutor().asCoroutineDispatcher())
    private val devicePreferences = context.getSharedPreferences("friki_social_device", Context.MODE_PRIVATE)

    @Volatile
    private var activeSession: FrikiSession? = null
    private val _session = MutableStateFlow<FrikiSession?>(null)
    val session: StateFlow<FrikiSession?> = _session.asStateFlow()

    init {
        storeScope.launch { runCatching { restoreSession() } }
    }

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    fun hasActiveSession(): Boolean = activeSession != null

    fun hasAccountOnDevice(): Boolean = devicePreferences.getBoolean("account_activated", false)

    suspend fun register(displayName: String, password: String): FrikiSocialProfile {
        val body = JsonObject().apply {
            addProperty("action", "register")
            addProperty("display_name", displayName)
            addProperty("password", password)
        }
        return acceptSession(callFunction("friki-auth", body))
    }

    suspend fun signIn(displayName: String, password: String): FrikiSocialProfile {
        val body = JsonObject().apply {
            addProperty("action", "sign_in")
            addProperty("display_name", displayName)
            addProperty("password", password)
        }
        return acceptSession(callFunction("friki-auth", body))
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val oldSession = activeSession
        activeSession = null
        _session.value = null
        clearStoredSession()
        if (oldSession != null) {
            runCatching {
                requestJson(
                    method = "POST",
                    url = "${BuildConfig.SUPABASE_URL}/auth/v1/logout",
                    body = JsonObject(),
                    accessToken = oldSession.accessToken,
                )
            }
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val body = JsonObject().apply {
            addProperty("action", "change_password")
            addProperty("current_password", currentPassword)
            addProperty("new_password", newPassword)
        }
        callFunction("friki-auth", body, requireSession = true)
    }

    suspend fun updateName(displayName: String): FrikiSocialProfile {
        val body = JsonObject().apply {
            addProperty("action", "update_name")
            addProperty("display_name", displayName)
        }
        val response = callFunction("friki-auth", body, requireSession = true).asJsonObject
        val old = requireSession()
        val updated = old.profile.copy(
            displayName = response.get("display_name").asString,
            username = response.get("username")?.takeUnless { it.isJsonNull }?.asString,
        )
        activeSession = old.copy(profile = updated)
        _session.value = activeSession
        activeSession?.let(::persistSession)
        return updated
    }

    suspend fun deleteAccount(password: String) {
        val body = JsonObject().apply {
            addProperty("action", "delete_account")
            addProperty("password", password)
        }
        callFunction("friki-auth", body, requireSession = true)
        activeSession = null
        _session.value = null
        clearStoredSession()
        devicePreferences.edit().remove("account_activated").apply()
    }

    suspend fun searchProfiles(query: String): List<SocialPerson> =
        rpcList("social_search_profiles", JsonObject().apply { addProperty("p_query", query) })

    suspend fun listFriends(): List<SocialPerson> = rpcList("social_list_friends", JsonObject())

    suspend fun listFriendRequests(): List<SocialFriendRequest> =
        rpcList("social_list_friend_requests", JsonObject())

    suspend fun sendFriendRequest(userId: String) {
        rpc("social_send_friend_request", JsonObject().apply { addProperty("p_recipient_id", userId) })
    }

    suspend fun respondToRequest(requestId: String, accept: Boolean) {
        rpc("social_respond_friend_request", JsonObject().apply {
            addProperty("p_request_id", requestId)
            addProperty("p_accept", accept)
        })
    }

    suspend fun removeFriend(userId: String) {
        rpc("social_remove_friend", JsonObject().apply { addProperty("p_other_user_id", userId) })
    }

    suspend fun setOwnerTitle(userId: String, makeOwner: Boolean) {
        rpc("social_set_owner_title", JsonObject().apply {
            addProperty("p_user_id", userId)
            addProperty("p_make_owner", makeOwner)
        })
    }

    suspend fun setActivityPrivacy(share: Boolean) {
        rpc("social_set_activity_privacy", JsonObject().apply { addProperty("p_share_activity", share) })
        activeSession = activeSession?.copy(profile = activeSession!!.profile.copy(shareActivity = share))
        _session.value = activeSession
        activeSession?.let(::persistSession)
    }

    suspend fun getProfile(userId: String): FrikiSocialProfile {
        val result = rpc("social_get_profile", JsonObject().apply { addProperty("p_user_id", userId) })
        return gson.fromJson(result, FrikiSocialProfile::class.java)
    }

    suspend fun updateProfile(bio: String, favoriteTracks: List<SocialProfileTrack>): FrikiSocialProfile {
        rpc("social_update_profile", JsonObject().apply {
            addProperty("p_bio", bio.trim())
            add("p_favorite_tracks", profileTracksJson(favoriteTracks.take(6)))
        })
        return refreshOwnProfile()
    }

    suspend fun updateTopTracks(topTracks: List<SocialProfileTrack>): FrikiSocialProfile {
        rpc("social_update_top_tracks", JsonObject().apply {
            add("p_top_tracks", profileTracksJson(topTracks.take(3)))
        })
        return refreshOwnProfile()
    }

    suspend fun uploadProfileAvatar(image: ByteArray, mimeType: String): FrikiSocialProfile = withContext(Dispatchers.IO) {
        val session = validSession()
        val userId = session.profile.userId
        val uploadUrl = "${BuildConfig.SUPABASE_URL}/storage/v1/object/profile-avatars/$userId/avatar"
        val upload = Request.Builder()
            .url(uploadUrl)
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Content-Type", mimeType)
            .header("x-upsert", "true")
            .post(image.toRequestBody(mimeType.toMediaType()))
            .build()
        client.newCall(upload).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val parsed = responseText.takeIf(String::isNotBlank)?.let { runCatching { JsonParser.parseString(it) }.getOrNull() }
                val message = parsed?.takeIf { it.isJsonObject }?.asJsonObject?.let { error ->
                    error.get("message")?.takeUnless { it.isJsonNull }?.asString
                        ?: error.get("error")?.takeUnless { it.isJsonNull }?.asString
                }
                throw IllegalStateException(message ?: "No se pudo subir la foto de perfil (${response.code}).")
            }
        }

        val publicUrl = "${BuildConfig.SUPABASE_URL}/storage/v1/object/public/profile-avatars/$userId/avatar?v=${System.currentTimeMillis()}"
        requestJson(
            method = "PATCH",
            url = "${BuildConfig.SUPABASE_URL}/rest/v1/profiles?user_id=eq.$userId",
            body = JsonObject().apply { addProperty("avatar_url", publicUrl) },
            accessToken = session.accessToken,
            prefer = "return=minimal",
        )
        refreshOwnProfile()
    }

    suspend fun publishActivity(
        videoId: String?,
        title: String? = null,
        artist: String? = null,
        artworkUrl: String? = null,
        durationMs: Long = 0L,
        positionMs: Long = 0L,
        isPlaying: Boolean = false,
    ) {
        rpc("social_set_activity", JsonObject().apply {
            if (videoId == null) add("p_video_id", com.google.gson.JsonNull.INSTANCE)
            else addProperty("p_video_id", videoId)
            if (title == null) add("p_title", com.google.gson.JsonNull.INSTANCE) else addProperty("p_title", title)
            if (artist == null) add("p_artist", com.google.gson.JsonNull.INSTANCE) else addProperty("p_artist", artist)
            if (artworkUrl == null) add("p_artwork_url", com.google.gson.JsonNull.INSTANCE) else addProperty("p_artwork_url", artworkUrl)
            addProperty("p_duration_ms", durationMs.coerceAtLeast(0L))
            addProperty("p_position_ms", positionMs.coerceAtLeast(0L))
            addProperty("p_is_playing", isPlaying)
        })
    }

    suspend fun sharePlaylist(
        name: String,
        description: String?,
        artworkUrl: String?,
        tracks: List<SocialTrackInput>,
        invitedUserIds: List<String>,
    ): String {
        val trackArray = JsonArray().apply {
            tracks.take(500).forEach { track ->
                add(JsonObject().apply {
                    addProperty("provider", track.provider)
                    addProperty("provider_track_id", track.providerTrackId)
                    addProperty("title", track.title)
                    addProperty("artist", track.artist)
                    addNullable("album", track.album)
                    addNullable("artwork_url", track.artworkUrl)
                    addNullable("duration_ms", track.durationMs)
                })
            }
        }
        val result = rpc("social_share_playlist", JsonObject().apply {
            addProperty("p_name", name)
            addNullable("p_description", description)
            addNullable("p_artwork_url", artworkUrl)
            add("p_tracks", trackArray)
            add("p_invited_user_ids", gson.toJsonTree(invitedUserIds))
        })
        return result.asString
    }

    suspend fun setAvatarShape(shape: String) {
        rpc("social_set_avatar_shape", JsonObject().apply { addProperty("p_shape", shape) })
        val current = requireSession()
        activeSession = current.copy(profile = current.profile.copy(avatarShape = shape))
        _session.value = activeSession
        activeSession?.let(::persistSession)
    }

    suspend fun listPlaylists(): List<SocialPlaylist> = rpcList("social_list_playlists", JsonObject())

    suspend fun getPlaylistTracks(playlistId: String): List<SocialPlaylistTrack> =
        rpcList("social_get_playlist_tracks", JsonObject().apply { addProperty("p_playlist_id", playlistId) })

    suspend fun addPlaylistTrack(playlistId: String, track: SocialTrackInput) {
        rpc("social_add_playlist_track", JsonObject().apply {
            addProperty("p_playlist_id", playlistId)
            addProperty("p_provider", track.provider)
            addProperty("p_provider_track_id", track.providerTrackId)
            addProperty("p_title", track.title)
            addProperty("p_artist", track.artist)
            addNullable("p_album", track.album)
            addNullable("p_artwork_url", track.artworkUrl)
            addNullable("p_duration_ms", track.durationMs)
        })
    }

    suspend fun createOrGetConversation(otherUserId: String): String {
        val result = rpc("social_create_or_get_conversation", JsonObject().apply {
            addProperty("p_other_user_id", otherUserId)
        })
        return result.asString
    }

    suspend fun listMessages(conversationId: String, limit: Int = 100): List<SocialMessage> = withContext(Dispatchers.IO) {
        val session = validSession()
        val url = "${BuildConfig.SUPABASE_URL}/rest/v1/social_messages".toHttpUrl().newBuilder()
            .addQueryParameter("select", "id,conversation_id,sender_id,body,created_at,edited_at,deleted_at")
            .addQueryParameter("conversation_id", "eq.$conversationId")
            .addQueryParameter("order", "created_at.desc")
            .addQueryParameter("limit", limit.coerceIn(1, 200).toString())
            .build()
        val result = requestJson("GET", url.toString(), accessToken = session.accessToken)
        result.asJsonArray.map { gson.fromJson(it, SocialMessage::class.java) }.reversed()
    }

    suspend fun sendMessage(conversationId: String, body: String): SocialMessage = withContext(Dispatchers.IO) {
        val session = validSession()
        val payload = JsonObject().apply {
            addProperty("conversation_id", conversationId)
            addProperty("sender_id", session.profile.userId)
            addProperty("body", body.trim())
        }
        val url = "${BuildConfig.SUPABASE_URL}/rest/v1/social_messages?select=*"
        val result = requestJson("POST", url, payload, session.accessToken, prefer = "return=representation")
        gson.fromJson(result.asJsonArray.first(), SocialMessage::class.java)
    }

    private suspend fun rpc(function: String, body: JsonObject): JsonElement = withContext(Dispatchers.IO) {
        val session = validSession()
        requestJson(
            method = "POST",
            url = "${BuildConfig.SUPABASE_URL}/rest/v1/rpc/$function",
            body = body,
            accessToken = session.accessToken,
        )
    }

    private suspend fun refreshOwnProfile(): FrikiSocialProfile {
        val current = requireSession()
        val profile = getProfile(current.profile.userId)
        activeSession = current.copy(profile = profile)
        _session.value = activeSession
        activeSession?.let(::persistSession)
        return profile
    }

    private fun profileTracksJson(tracks: List<SocialProfileTrack>): JsonArray = JsonArray().apply {
        tracks.forEach { track ->
            add(JsonObject().apply {
                addProperty("song_id", track.songId)
                addProperty("title", track.title)
                addProperty("artist", track.artist)
                addNullable("album", track.album)
                addNullable("artwork_url", track.artworkUrl)
                addNullable("duration_ms", track.durationMs)
                addNullable("play_count", track.playCount?.toLong())
            })
        }
    }

    private suspend inline fun <reified T> rpcList(function: String, body: JsonObject): List<T> {
        val result = rpc(function, body)
        if (!result.isJsonArray) return emptyList()
        return result.asJsonArray.map { gson.fromJson(it, T::class.java) }
    }

    private suspend fun callFunction(
        function: String,
        body: JsonObject,
        requireSession: Boolean = false,
    ): JsonElement = withContext(Dispatchers.IO) {
        val session = if (requireSession) validSession() else null
        requestJson(
            method = "POST",
            url = "${BuildConfig.SUPABASE_URL}/functions/v1/$function",
            body = body,
            accessToken = session?.accessToken,
        )
    }

    private suspend fun requestJson(
        method: String,
        url: String,
        body: JsonObject? = null,
        accessToken: String? = null,
        prefer: String? = null,
    ): JsonElement {
        check(isConfigured) { "Friki Auth no está configurado en esta versión." }
        val builder = Request.Builder()
            .url(url)
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Accept", "application/json")
        if (body != null) builder.header("Content-Type", "application/json")
        if (!accessToken.isNullOrBlank()) builder.header("Authorization", "Bearer $accessToken")
        if (prefer != null) builder.header("Prefer", prefer)
        val requestBody = body?.toString()?.toRequestBody(jsonType)
        builder.method(method, when (method) {
            "GET" -> null
            "POST" -> requestBody ?: "{}".toRequestBody(jsonType)
            else -> requestBody
        })
        client.newCall(builder.build()).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            val parsed = responseText.takeIf(String::isNotBlank)?.let {
                runCatching { JsonParser.parseString(it) }.getOrNull()
            }
            if (!response.isSuccessful) {
                val errorText = parsed?.takeIf { it.isJsonObject }?.asJsonObject?.let { error ->
                    error.get("error")?.takeUnless { it.isJsonNull }?.asString
                        ?: error.get("message")?.takeUnless { it.isJsonNull }?.asString
                }
                throw HttpStatusException(response.code, errorText ?: "Solicitud rechazada por Supabase (${response.code}).")
            }
            if (responseText.isBlank()) return JsonObject()
            return parsed ?: throw IllegalStateException("Supabase devolvió una respuesta ilegible.")
        }
    }

    private suspend fun acceptSession(result: JsonElement): FrikiSocialProfile {
        val root = result.asJsonObject
        val session = root.getAsJsonObject("session") ?: error("Respuesta de autenticación incompleta.")
        val profileJson = root.getAsJsonObject("profile") ?: error("Respuesta de perfil incompleta.")
        val profile = gson.fromJson(profileJson, FrikiSocialProfile::class.java)
        val expiresAtSeconds = session.get("expires_at")?.takeUnless { it.isJsonNull }?.asLong
        val expiresInSeconds = session.get("expires_in")?.takeUnless { it.isJsonNull }?.asLong ?: 3600L
        val expiresAt = expiresAtSeconds?.times(1000L) ?: (System.currentTimeMillis() + expiresInSeconds * 1000L)
        activeSession = FrikiSession(
            accessToken = session.get("access_token").asString,
            refreshToken = session.get("refresh_token").asString,
            expiresAtMs = expiresAt,
            profile = profile,
        )
        _session.value = activeSession
        devicePreferences.edit().putBoolean("account_activated", true).apply()
        activeSession?.let(::persistSession)
        return profile
    }

    private fun persistSession(session: FrikiSession) {
        val json = JsonObject().apply {
            addProperty("refresh_token", session.refreshToken)
            add("profile", gson.toJsonTree(session.profile))
        }
        val serialized = json.toString()
        storeScope.launch { runCatching { sessionStore.save(serialized) } }
    }

    private fun clearStoredSession() {
        storeScope.launch { runCatching { sessionStore.clear() } }
    }

    private fun restoreSession() {
        val raw = sessionStore.load() ?: return
        if (activeSession != null) return
        runCatching {
            val root = JsonParser.parseString(raw).asJsonObject
            val profile = gson.fromJson(root.getAsJsonObject("profile"), FrikiSocialProfile::class.java)
            val refreshToken = root.get("refresh_token").asString
            check(refreshToken.isNotBlank())
            activeSession = FrikiSession(
                accessToken = "",
                refreshToken = refreshToken,
                expiresAtMs = 0L,
                profile = profile,
            )
            _session.value = activeSession
        }.onFailure { sessionStore.clear() }
    }

    private fun dropSession() {
        activeSession = null
        _session.value = null
        clearStoredSession()
    }

    private fun requireSession(): FrikiSession = activeSession ?: error("Inicia sesión en Friki Auth.")

    private suspend fun validSession(): FrikiSession {
        val current = requireSession()
        if (current.expiresAtMs > System.currentTimeMillis() + 60_000L) return current
        return refreshMutex.withLock {
            val latest = requireSession()
            if (latest.expiresAtMs > System.currentTimeMillis() + 60_000L) return@withLock latest
            val body = JsonObject().apply { addProperty("refresh_token", latest.refreshToken) }
            val response = try {
                requestJson(
                    method = "POST",
                    url = "${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token",
                    body = body,
                ).asJsonObject
            } catch (error: HttpStatusException) {
                if (error.status in 400..403) {
                    dropSession()
                    throw IllegalStateException("Tu sesión caducó. Inicia sesión de nuevo en Friki Auth.")
                }
                throw error
            }
            val profile = latest.profile
            val expiresIn = response.get("expires_in")?.asLong ?: 3600L
            val expiresAt = response.get("expires_at")?.takeUnless { it.isJsonNull }?.asLong
                ?.times(1000L) ?: (System.currentTimeMillis() + expiresIn * 1000L)
            val refreshed = latest.copy(
                accessToken = response.get("access_token").asString,
                refreshToken = response.get("refresh_token").asString,
                expiresAtMs = expiresAt,
                profile = profile,
            )
            activeSession = refreshed
            _session.value = refreshed
            persistSession(refreshed)
            refreshed
        }
    }

    private fun JsonObject.addNullable(name: String, value: String?) {
        if (value == null) add(name, com.google.gson.JsonNull.INSTANCE) else addProperty(name, value)
    }

    private fun JsonObject.addNullable(name: String, value: Long?) {
        if (value == null) add(name, com.google.gson.JsonNull.INSTANCE) else addProperty(name, value)
    }
}

private class HttpStatusException(val status: Int, message: String) : IllegalStateException(message)
