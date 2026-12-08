package com.frikimusic.data.share

import android.content.Context
import com.frikimusic.BuildConfig
import com.frikimusic.data.model.LocalPlaylist
import com.frikimusic.data.model.Song
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Una canción dentro de una playlist compartida (mismas columnas que playlist_tracks de Supabase). */
data class SharedTrack(
    @SerializedName("provider") val provider: String = "youtube",
    @SerializedName("provider_track_id") val provider_track_id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("artist") val artist: String = "",
    @SerializedName("album") val album: String? = null,
    @SerializedName("artwork_url") val artwork_url: String? = null,
    @SerializedName("duration_ms") val duration_ms: Long? = null,
)

data class SharedPlaylist(
    val code: String,
    val name: String,
    val description: String?,
    val ownerName: String?,
    val tracks: List<SharedTrack>,
) {
    /** Solo las canciones de YouTube se pueden reproducir en la app. */
    fun toSongs(): List<Song> = tracks
        .filter { it.provider == "youtube" && it.provider_track_id.isNotBlank() }
        .map {
            Song(
                id = it.provider_track_id,
                title = it.title,
                artist = it.artist,
                durationSeconds = ((it.duration_ms ?: 0L) / 1000L).toInt(),
                thumbnailUrl = it.artwork_url.orEmpty(),
                videoId = it.provider_track_id,
                album = it.album,
            )
        }
}

data class ShareResult(val code: String, val url: String, val skipped: Int)

/**
 * Compartir playlists por enlace usando las funciones RPC de Supabase (ver compartir-playlists.sql).
 * El enlace es una copia de la lista en el momento de compartir.
 */
@Singleton
class SharedPlaylistRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("shared_playlists", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_ANON_KEY.isNotBlank() &&
            BuildConfig.SHARE_HOST.isNotBlank()

    private fun urlFor(code: String) = "https://${BuildConfig.SHARE_HOST}/p/$code"

    /** Crea un enlace nuevo con el contenido actual de la playlist. */
    suspend fun create(playlist: LocalPlaylist): Result<ShareResult> = withContext(Dispatchers.IO) {
        runCatching {
            check(isConfigured) { "Compartir no está configurado en esta versión de la app" }
            val shareable = playlist.songs.filter { it.localUri == null && !it.isLive && it.videoId.isNotBlank() }
            check(shareable.isNotEmpty()) { "Esta playlist no tiene canciones de YouTube que se puedan compartir" }
            val sent = shareable.take(MAX_TRACKS)
            val tracks = sent.map {
                SharedTrack(
                    provider_track_id = it.videoId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    artwork_url = it.thumbnailUrl.ifBlank { null },
                    duration_ms = it.durationSeconds.toLong() * 1000L,
                )
            }
            val body = JsonObject().apply {
                addProperty("p_name", playlist.name)
                add("p_tracks", gson.toJsonTree(tracks))
            }
            val json = rpc("create_shared_playlist", body)?.asJsonObject
                ?: error("Respuesta vacía del servidor")
            val code = json.get("code").asString
            val key = json.get("manage_key").asString
            saveLink(playlist.id, code, key)
            ShareResult(code = code, url = urlFor(code), skipped = playlist.songs.size - sent.size)
        }
    }

    /** Lee una playlist compartida. Devuelve null dentro del Result si el enlace no existe o fue desactivado. */
    suspend fun fetch(code: String): Result<SharedPlaylist?> = withContext(Dispatchers.IO) {
        runCatching {
            check(isConfigured) { "Compartir no está configurado en esta versión de la app" }
            val body = JsonObject().apply { addProperty("p_code", code) }
            val json = rpc("get_shared_playlist", body)
            if (json == null || json.isJsonNull) return@runCatching null
            val o = json.asJsonObject
            SharedPlaylist(
                code = o.get("code").asString,
                name = o.get("name").asString,
                description = o.get("description")?.takeIf { !it.isJsonNull }?.asString,
                ownerName = o.get("owner_name")?.takeIf { !it.isJsonNull }?.asString,
                tracks = o.getAsJsonArray("tracks").map { gson.fromJson(it, SharedTrack::class.java) },
            )
        }
    }

    fun hasLinks(playlistId: String): Boolean = links(playlistId).isNotEmpty()

    /** Desactiva todos los enlaces creados para esa playlist. Devuelve cuántos se desactivaron. */
    suspend fun revokeAll(playlistId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val remaining = mutableListOf<Pair<String, String>>()
            var done = 0
            for ((code, key) in links(playlistId)) {
                val body = JsonObject().apply {
                    addProperty("p_code", code)
                    addProperty("p_manage_key", key)
                }
                val ok = runCatching { rpc("revoke_shared_playlist", body)?.asBoolean }.getOrNull()
                // true = desactivado ahora; false = ya estaba desactivado o no existe: en ambos casos se olvida.
                if (ok != null) done++ else remaining += code to key
            }
            saveAll(playlistId, remaining)
            check(remaining.isEmpty()) { "No se pudieron desactivar todos los enlaces. Revisa tu conexión." }
            done
        }
    }

    // -- Llamada a Supabase ---------------------------------------------------------------------

    private fun rpc(function: String, body: JsonObject): com.google.gson.JsonElement? {
        val builder = Request.Builder()
            .url("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/$function")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
        // Las claves nuevas (sb_publishable_...) no son JWT y van solo en "apikey";
        // las antiguas (anon, eyJ...) también se mandan como Authorization.
        if (!BuildConfig.SUPABASE_ANON_KEY.startsWith("sb_")) {
            builder.header("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
        }
        val request = builder.build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(friendlyError(text, response.code))
            if (text.isBlank()) return null
            return JsonParser.parseString(text)
        }
    }

    private fun friendlyError(text: String, status: Int): String {
        val error = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull()
        fun field(name: String): String = runCatching {
            error?.get(name)?.takeIf { !it.isJsonNull }?.asString
        }.getOrNull().orEmpty()

        val message = field("message")
        val code = field("code")
        val details = field("details")
        val hint = field("hint")
        return when {
            "demasiadas_solicitudes" in message -> "Has creado demasiados enlaces. Inténtalo de nuevo en un rato."
            "cancion_sin_id" in message -> "Alguna canción de la playlist no tiene identificador válido. Elimínala y vuelve a intentarlo."
            "cantidad_invalida" in message -> "La playlist debe tener entre 1 y $MAX_TRACKS canciones."
            "demasiado_grande" in message -> "La playlist es demasiado grande para compartirla."
            status == 401 || status == 403 -> "La clave de Supabase de la app no es válida."
            status == 404 -> "El servidor no tiene las funciones de compartir (falta ejecutar el SQL)."
            status == 400 -> {
                val reason = listOf(message, details, hint)
                    .filter(String::isNotBlank)
                    .joinToString(" · ")
                    .replace(Regex("[\\r\\n\\t]+"), " ")
                    .take(MAX_ERROR_DETAIL_CHARS)
                if (reason.isBlank()) {
                    "El servidor rechazó los datos de la playlist (400)."
                } else {
                    val errorCode = code.takeIf(String::isNotBlank)?.let { " [$it]" }.orEmpty()
                    "El servidor rechazó los datos de la playlist$errorCode: $reason"
                }
            }
            else -> "No se pudo conectar con el servidor ($status)."
        }
    }

    // -- Enlaces guardados en el dispositivo (para poder desactivarlos luego) ---------------------

    private fun links(playlistId: String): List<Pair<String, String>> =
        prefs.getString("links_$playlistId", "").orEmpty()
            .split(';').filter { it.contains('|') }
            .map { it.substringBefore('|') to it.substringAfter('|') }

    private fun saveLink(playlistId: String, code: String, key: String) {
        saveAll(playlistId, links(playlistId) + (code to key))
    }

    private fun saveAll(playlistId: String, list: List<Pair<String, String>>) {
        val value = list.joinToString(";") { "${it.first}|${it.second}" }
        prefs.edit().apply { if (value.isEmpty()) remove("links_$playlistId") else putString("links_$playlistId", value) }.apply()
    }

    private companion object {
        const val MAX_TRACKS = 500
        const val MAX_ERROR_DETAIL_CHARS = 360
    }
}
