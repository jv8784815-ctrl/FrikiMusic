/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.sync.withLock
import java.io.IOException

object SpotifyCanvasProvider {
    private const val CANVAS_ENDPOINT = "https://spclient.wg.spotify.com/canvaz-cache/v0/canvases"
    private const val WEB_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val APP_AGENT = "Spotify/9.0.34.593 iOS/18.4 (iPhone15,3)"
    private const val MAX_BATCH_SIZE = 10
    private const val MAX_RESPONSE_BYTES = 1_048_576
    private val trackPattern = Regex("spotify:track:[A-Za-z0-9]{22}")

    private val transport by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    addInterceptor { CanvasRequestPolicy.intercept(it, CanvasSource.SPOTIFY) }
                }
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 12_000
                requestTimeoutMillis = 18_000
                socketTimeoutMillis = 18_000
            }
            expectSuccess = false
        }
    }
    private val clientTokens by lazy { SpotifyClientTokenProvider(transport, WEB_AGENT) }
    private val trackSearch by lazy { SpotifyCatalogSearch(transport, WEB_AGENT) }

    suspend fun getBySongArtist(
        song: String,
        artist: String,
        accessToken: String,
        clientId: String,
    ): CanvasArtwork? {
        CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
        val clientToken = clientTokens.get(clientId)
        val candidates = trackSearch.find(song, artist, accessToken, clientToken)
        for (group in candidates.chunked(MAX_BATCH_SIZE)) {
            val videoByTrack = getCanvases(group.map(SpotifyTrackCandidate::uri), accessToken, clientId)
            group.firstOrNull { it.uri in videoByTrack }?.let { match ->
                return match.artwork.copy(videoUrl = videoByTrack.getValue(match.uri), videoUrlVertical = videoByTrack.getValue(match.uri))
            }
        }
        return null
    }

    suspend fun getCanvases(
        trackUris: List<String>,
        accessToken: String,
        clientId: String,
    ): Map<String, String> {
        require(trackUris.size <= MAX_BATCH_SIZE)
        require(trackUris.all(trackPattern::matches))
        if (trackUris.isEmpty()) return emptyMap()

        CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
        val appToken = clientTokens.get(clientId)
        val response = transport.post(CANVAS_ENDPOINT) {
            header("Authorization", "Bearer $accessToken")
            header("Client-Token", appToken)
            header("User-Agent", APP_AGENT)
            header("Accept", "application/protobuf")
            header("Content-Type", "application/protobuf")
            header("Accept-Language", "en")
            setBody(SpotifyCanvasWire.request(trackUris))
        }
        CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
        if (response.status != HttpStatusCode.OK) throw RequestException(response.status.value)

        val payload = response.bodyAsBytes()
        if (payload.size > MAX_RESPONSE_BYTES) throw IOException("Spotify Canvas response is too large")
        return SpotifyCanvasWire.response(payload).filterKeys(trackUris.toHashSet()::contains)
    }

    suspend fun isHealthy(accessToken: String, clientId: String): Boolean {
        getCanvases(listOf("spotify:track:0VjIjW4GlUZAMYd2vXMi3b"), accessToken, clientId)
        return true
    }

    class RequestException(val statusCode: Int) : IOException("Spotify Canvas request failed: HTTP $statusCode")

    private class SpotifyClientTokenProvider(
        private val http: HttpClient,
        private val userAgent: String,
    ) {
        private val lock = kotlinx.coroutines.sync.Mutex()
        private var cached: Grant? = null

        suspend fun get(clientId: String): String = lock.withLock {
            require(clientId.isNotBlank())
            CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
            val now = System.nanoTime()
            cached?.takeIf { it.clientId == clientId && now < it.validUntilNanos }?.let { return@withLock it.value }

            val landing = http.get("https://open.spotify.com/") { header("User-Agent", userAgent) }
            if (landing.status != HttpStatusCode.OK) throw RequestException(landing.status.value)
            val envelope = SpotifyTokenPage.decode(landing.bodyAsText())
            val deviceId = landing.headers.getAll("Set-Cookie").orEmpty()
                .firstNotNullOfOrNull { header ->
                    header.substringBefore(';').takeIf { it.startsWith("sp_t=") }?.substringAfter('=')
                } ?: java.util.UUID.randomUUID().toString()

            val request = SpotifyTokenPage.request(clientId, envelope.clientVersion, deviceId)
            CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
            val result = http.post("https://clienttoken.spotify.com/v1/clienttoken") {
                header("User-Agent", userAgent)
                header("Accept", "application/json")
                header("Content-Type", "application/json")
                setBody(request)
            }
            if (result.status != HttpStatusCode.OK) throw RequestException(result.status.value)
            val reply = SpotifyTokenPage.grant(result.bodyAsText())
            val cachedGrant = Grant(
                clientId = clientId,
                value = reply.token,
                validUntilNanos = now + (reply.lifetimeSeconds - 30).coerceAtLeast(0) * 1_000_000_000,
            )
            cached = cachedGrant
            cachedGrant.value
        }
    }

    private data class Grant(
        val clientId: String,
        val value: String,
        val validUntilNanos: Long,
    )
}
