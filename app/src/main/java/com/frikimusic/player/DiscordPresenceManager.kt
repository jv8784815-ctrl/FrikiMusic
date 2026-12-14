/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import android.util.Log
import com.frikimusic.data.model.Song
import com.frikimusic.data.repository.DiscordSettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlin.random.Random

@Singleton
class DiscordPresenceManager @Inject constructor(
    private val settings: DiscordSettingsRepository,
    private val musicPlayer: MusicPlayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()

        .pingInterval(0, TimeUnit.SECONDS)
        .build()

    private var activeSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var sequence: Int? = null
    private val isReady = MutableStateFlow(false)

    private var trackedSongId: String? = null
    private var trackedStartMillis: Long = 0L

     
     
     
     
    private val resolvedAssetCache = object : LinkedHashMap<String, String?>(MAX_ARTWORK_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, String?>): Boolean =
            size > MAX_ARTWORK_CACHE_ENTRIES
    }

    init {

        scope.launch {
            combine(settings.enabled, settings.token) { enabled, token -> enabled to token }
                .collectLatest { (enabled, token) ->
                    if (!enabled || token.isNullOrBlank()) {
                        isReady.value = false
                        return@collectLatest
                    }
                    runConnectionLoop(token)
                }
        }

        scope.launch {
            combine(musicPlayer.currentSong, musicPlayer.isPlaying, isReady) { song, playing, ready ->
                Triple(song, playing, ready)
            }.collectLatest { (song, playing, ready) ->
                if (!ready) return@collectLatest
                if (song == null) sendClearPresence() else sendPresence(song, playing)
            }
        }
    }

     



    private suspend fun resolveArtworkAsset(url: String): String? {
        resolvedAssetCache[url]?.let { return it }
        if (resolvedAssetCache.containsKey(url)) return null  

        return withContext(Dispatchers.IO) {
            runCatching {
                val token = settings.token.value ?: return@runCatching null
                val body = JSONObject().put("urls", JSONArray().put(url)).toString()
                    .toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url("https://discord.com/api/v9/applications/$DISCORD_APPLICATION_ID/external-assets")
                    .addHeader("Authorization", token)
                    .addHeader("Content-Type", "application/json")
                    .post(body)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val json = JSONArray(response.body?.string().orEmpty())
                    if (json.length() == 0) return@use null
                    "mp:" + json.getJSONObject(0).getString("external_asset_path")
                }
            }.onFailure { Log.w(TAG, "No se pudo resolver la portada para Discord", it) }
                .getOrNull()
                .also { resolvedAssetCache[url] = it }
        }
    }

    private suspend fun runConnectionLoop(token: String) {
        var attempt = 0
        while (true) {
            val closed = CompletableDeferred<Unit>()
            openSocket(token, closed)
            try {
                closed.await()
            } finally {
                stopHeartbeat()
                activeSocket = null
                isReady.value = false
            }
            attempt++
            delay(min(30_000L, 1_000L * (1L shl min(attempt, 5))))
        }
    }

    private fun openSocket(token: String, closed: CompletableDeferred<Unit>) {
        val request = Request.Builder().url(GATEWAY_URL).build()
        activeSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleMessage(webSocket, token, text)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    Log.d(TAG, "Gateway de Discord cerrado: $code $reason")
                    if (!closed.isCompleted) closed.complete(Unit)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.w(TAG, "Conexión con el Gateway de Discord perdida", t)
                    if (!closed.isCompleted) closed.complete(Unit)
                }
            },
        )
    }

    private fun handleMessage(webSocket: WebSocket, token: String, text: String) {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
        if (json.has("s") && !json.isNull("s")) sequence = json.optInt("s")

        when (json.optInt("op", -1)) {
            OP_HELLO -> {
                val interval = json.optJSONObject("d")?.optLong("heartbeat_interval") ?: return
                startHeartbeat(webSocket, interval)
                identify(webSocket, token)
            }
            OP_DISPATCH -> if (json.optString("t") == "READY") {
                Log.d(TAG, "Sesión de Discord lista")
                isReady.value = true
            }
            OP_INVALID_SESSION, OP_RECONNECT -> runCatching { webSocket.close(4000, "reconnect") }
        }
    }

    private fun identify(webSocket: WebSocket, token: String) {
        val payload = JSONObject().put("op", OP_IDENTIFY).put(
            "d",
            JSONObject().apply {
                put("token", token)
                put(
                    "properties",
                    JSONObject().apply {
                        put("os", "android")
                        put("browser", "FrikiMusic")
                        put("device", "FrikiMusic")
                    },
                )
                put("compress", false)
            },
        )
        webSocket.send(payload.toString())
    }

    private fun startHeartbeat(webSocket: WebSocket, intervalMs: Long) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {

            delay((intervalMs * Random.nextDouble()).toLong())
            while (isActive) {
                webSocket.send(JSONObject().put("op", OP_HEARTBEAT).put("d", sequence).toString())
                delay(intervalMs)
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private suspend fun sendPresence(song: Song, playing: Boolean) {
        val isNewSong = trackedSongId != song.id
        if (isNewSong) {
            trackedSongId = song.id
            trackedStartMillis = System.currentTimeMillis()
        }

         
         
        val resolvedArtwork = song.thumbnailUrl.takeIf { it.isNotBlank() }?.let { resolveArtworkAsset(it) }

        val activity = JSONObject().apply {
            put("name", "en FrikiMusic")
            put("application_id", DISCORD_APPLICATION_ID)
            put("type", 2)
            put("details", song.title.take(128))
            put("state", song.artist.take(128))

            if (playing) {
                val timestamps = JSONObject().put("start", trackedStartMillis)
                if (song.durationSeconds > 0) {
                    timestamps.put("end", trackedStartMillis + song.durationSeconds * 1000L)
                }
                put("timestamps", timestamps)
            }
            resolvedArtwork?.let { artworkAsset ->
                put(
                    "assets",
                    JSONObject().apply {
                        put("large_image", artworkAsset)
                        put("large_text", song.album?.takeIf { it.isNotBlank() } ?: song.title)
                    },
                )
            }
            put("instance", false)
        }
        sendPresenceUpdate(JSONArray().put(activity))
    }

    private fun sendClearPresence() {
        trackedSongId = null
        sendPresenceUpdate(JSONArray())
    }

    private fun sendPresenceUpdate(activities: JSONArray) {
        val socket = activeSocket ?: return
        val data = JSONObject().apply {
            put("since", 0)
            put("activities", activities)
            put("status", "online")
            put("afk", false)
        }
        socket.send(JSONObject().put("op", OP_PRESENCE_UPDATE).put("d", data).toString())
    }

    private companion object {
        const val TAG = "Frikimusic"
        const val GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json"

         
         
         
         
         
        const val DISCORD_APPLICATION_ID = "1548220718729134101"

        const val OP_DISPATCH = 0
        const val OP_HEARTBEAT = 1
        const val OP_IDENTIFY = 2
        const val OP_PRESENCE_UPDATE = 3
        const val OP_RECONNECT = 7
        const val OP_INVALID_SESSION = 9
        const val OP_HELLO = 10

        const val MAX_ARTWORK_CACHE_ENTRIES = 128
    }
}
