/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.room

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit

 




internal class RoomRelayClient(
    private val url: String = RoomRelayConfig.WS_URL,
) {
    companion object {
        private const val TAG = "RoomRelayClient"
        private const val PING_INTERVAL_MS = 25_000L
    }

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var webSocket: WebSocket? = null
    private var scope: CoroutineScope? = null

    private val _events = MutableSharedFlow<RoomEnvelope>(extraBufferCapacity = 64)
    val events: SharedFlow<RoomEnvelope> = _events

    private val _connectionOpen = MutableSharedFlow<Boolean>(extraBufferCapacity = 8)
    val connectionOpen: SharedFlow<Boolean> = _connectionOpen

    fun connect() {
        disconnect()
        val activeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = activeScope

        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                    Log.d(TAG, "Conectado al relay de sala")
                    activeScope.launch { _connectionOpen.emit(true) }
                    activeScope.launch {
                        while (isActive) {
                            delay(PING_INTERVAL_MS)
                            sendRaw("ping", buildJsonObject { })
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching { json.decodeFromString(RoomEnvelope.serializer(), text) }
                        .onSuccess { envelope -> activeScope.launch { _events.emit(envelope) } }
                        .onFailure { Log.w(TAG, "Mensaje ilegible del relay: $text", it) }
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                     
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    Log.d(TAG, "Conexion cerrada: $code $reason")
                    activeScope.launch { _connectionOpen.emit(false) }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
                    Log.w(TAG, "Fallo de conexion con el relay", t)
                    activeScope.launch { _connectionOpen.emit(false) }
                }
            },
        )
    }

    fun send(type: String, payload: JsonObject) {
        sendRaw(type, payload)
    }

    fun send(type: String, builder: JsonObjectBuilder.() -> Unit = {}) {
        sendRaw(type, buildJsonObject(builder))
    }

    private fun sendRaw(type: String, payload: JsonObject) {
        val ws = webSocket ?: return
        val envelope = RoomEnvelope(type = type, payload = payload)
        val text = json.encodeToString(RoomEnvelope.serializer(), envelope)
        ws.send(text)
    }

     
    fun <T> decode(envelope: RoomEnvelope, deserializer: kotlinx.serialization.DeserializationStrategy<T>): T? {
        val payload = envelope.payload ?: JsonObject(emptyMap())
        return runCatching { json.decodeFromJsonElement(deserializer, payload) }
            .onFailure { Log.w(TAG, "No se pudo decodificar payload de '${envelope.type}'", it) }
            .getOrNull()
    }

    fun disconnect() {
        webSocket?.close(1000, "bye")
        webSocket = null
        scope?.cancel()
        scope = null
    }
}
