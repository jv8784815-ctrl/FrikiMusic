/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URI
import java.util.Base64

internal class AppleMusicWebToken(private val client: HttpClient) {
    private data class WebToken(val raw: String, val expiresAtSeconds: Long)

    private val refreshLock = Mutex()
    private var current: WebToken? = null

    suspend fun get(rejectedToken: String? = null): String = refreshLock.withLock {
        val now = System.currentTimeMillis() / 1_000
        val usable = current?.takeIf { token ->
            token.raw != rejectedToken && token.expiresAtSeconds > now + TOKEN_SAFETY_WINDOW_SECONDS
        }
        if (usable != null) return@withLock usable.raw
        if (current?.raw == rejectedToken) current = null

        val pageUri = URI(CATALOG_PAGE)
        val html = fetch(CATALOG_PAGE)
        findUsableToken(html, now)?.let { candidate ->
            current = candidate
            return@withLock candidate.raw
        }

        val scriptSources = Jsoup.parse(html, CATALOG_PAGE)
            .select("script[src]")
            .mapNotNull { element -> element.absUrl("src").takeIf(String::isNotBlank) }
            .mapNotNull { address -> runCatching { pageUri.resolve(address) }.getOrNull() }
            .filter(::isCatalogBundle)
            .distinctBy(URI::toASCIIString)
            .take(MAX_SCRIPT_SCANS)

        for (source in scriptSources) {
            val result = findUsableToken(fetch(source.toASCIIString()), now) ?: continue
            current = result
            return@withLock result.raw
        }
        throw IOException("Apple Music web catalog token is unavailable")
    }

    private suspend fun fetch(address: String): String {
        CanvasRequestPolicy.check(CanvasSource.APPLE_MUSIC)
        val response = client.get(address) {
            header("User-Agent", USER_AGENT)
            header("Cache-Control", "no-cache")
        }
        if (response.status != HttpStatusCode.OK) {
            throw IOException("Apple Music token request failed: ${response.status.value}")
        }
        return response.bodyAsText()
    }

    private fun findUsableToken(content: String, nowSeconds: Long): WebToken? =
        TOKEN_SHAPE.findAll(content)
            .mapNotNull { match -> inspectToken(match.value) }
            .firstOrNull { token -> token.expiresAtSeconds > nowSeconds + TOKEN_SAFETY_WINDOW_SECONDS }

    private fun inspectToken(value: String): WebToken? = runCatching {
        val payloadPart = value.split('.', limit = 3).getOrNull(1) ?: return null
        val payloadBytes = Base64.getUrlDecoder().decode(payloadPart)
        val claims = Json.parseToJsonElement(payloadBytes.toString(Charsets.UTF_8)).jsonObject
        val issuer = claims["iss"]?.jsonPrimitive?.contentOrNull
        val expiration = claims["exp"]?.jsonPrimitive?.longOrNull
        if (issuer != APPLE_WEB_ISSUER || expiration == null) return null
        WebToken(raw = value, expiresAtSeconds = expiration)
    }.getOrNull()

    private fun isCatalogBundle(uri: URI): Boolean =
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(CATALOG_HOST, ignoreCase = true) &&
            uri.path.orEmpty().startsWith(CATALOG_ASSET_PREFIX)

    private companion object {
        const val CATALOG_PAGE = "https://music.apple.com/us/new"
        const val CATALOG_HOST = "music.apple.com"
        const val CATALOG_ASSET_PREFIX = "/assets/index"
        const val APPLE_WEB_ISSUER = "AMPWebPlay"
        const val TOKEN_SAFETY_WINDOW_SECONDS = 300L
        const val MAX_SCRIPT_SCANS = 3
        const val USER_AGENT = "Mozilla/5.0"
        val TOKEN_SHAPE = Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
    }
}
