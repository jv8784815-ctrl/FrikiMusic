/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import android.os.SystemClock
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.net.URI
import java.security.MessageDigest
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale

object BetterLyricsCanvas {
    private const val BASE_URL = "https://artwork.boidu.dev/"
    private const val CACHE_TTL_MS = 60_000L
    private const val CACHE_CAPACITY = 128

    private val client by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            install(HttpTimeout) {
                connectTimeoutMillis = 12_000
                requestTimeoutMillis = 18_000
                socketTimeoutMillis = 18_000
            }
            expectSuccess = false
        }
    }

    private enum class QueryType { SONG, ALBUM, URL }

    private data class CatalogQuery(
        val type: QueryType,
        val values: List<String>,
    ) {
        fun parameters(): List<Pair<String, String>> = when (type) {
            QueryType.SONG -> listOf("s" to values[0], "a" to values[1], "storefront" to values[2])
            QueryType.ALBUM -> listOf("id" to values.single())
            QueryType.URL -> listOf("url" to values.single())
        }

        fun cacheKey(): String {
            val canonical = buildString {
                append(type.name)
                values.forEach { value ->
                    val normalized = value.trim().lowercase(Locale.ROOT)
                    append('|').append(normalized.length).append(':').append(normalized)
                }
            }
            val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray())
            return digest.joinToString("") { byte -> "%02x".format(byte) }
        }

        companion object {
            fun song(title: String, artist: String, storefront: String) =
                CatalogQuery(QueryType.SONG, listOf(title, artist, storefront))

            fun album(id: String) = CatalogQuery(QueryType.ALBUM, listOf(id))

            fun url(value: String) = CatalogQuery(QueryType.URL, listOf(value))
        }
    }

    private data class CacheEntry(val artwork: CanvasArtwork, val validUntilMs: Long)

    private val cacheGuard = Any()
    private val cache = Collections.synchronizedMap(
        object : LinkedHashMap<String, CacheEntry>(CACHE_CAPACITY, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean =
                size > CACHE_CAPACITY
        },
    )

    suspend fun getBySongArtist(
        song: String,
        artist: String,
        storefront: String = "us",
        forceRefresh: Boolean = false,
        source: CanvasSource = CanvasSource.ALL,
        requireVertical: Boolean = false,
    ): CanvasArtwork? {
        val matchesRequest: (CanvasArtwork) -> Boolean = { artwork ->
            artwork.matchesSongIdentity(song, artist) &&
                !(if (requireVertical) artwork.preferredVerticalAnimationUrl else artwork.preferredAnimationUrl).isNullOrBlank()
        }
        return resolveBySource(
            source = source,
            betterLyrics = {
                findArtwork(CatalogQuery.song(song, artist, storefront), forceRefresh)
                    ?.takeIf(matchesRequest)
            },
            appleMusic = {
                AppleMusicProvider.getBySongArtist(song, artist, null, storefront, forceRefresh)
                    ?.takeIf(matchesRequest)
                    ?.copy(source = CanvasSource.APPLE_MUSIC)
            },
        )
    }

    suspend fun getByAlbumId(
        albumId: String,
        source: CanvasSource = CanvasSource.ALL,
    ): CanvasArtwork? = resolveBySource(
        source = source,
        betterLyrics = { findArtwork(CatalogQuery.album(albumId)) },
        appleMusic = {
            AppleMusicProvider.getByAlbumId(albumId)?.copy(source = CanvasSource.APPLE_MUSIC)
        },
    )

    suspend fun getByAlbumUrl(
        url: String,
        source: CanvasSource = CanvasSource.ALL,
    ): CanvasArtwork? = resolveBySource(
        source = source,
        betterLyrics = { findArtwork(CatalogQuery.url(url)) },
        appleMusic = {
            parseAppleAlbumUrl(url)?.let { (albumId, storefront) ->
                AppleMusicProvider.getByAlbumId(albumId, storefront)
                    ?.copy(source = CanvasSource.APPLE_MUSIC)
            }
        },
    )

    suspend fun isHealthy(): Boolean {
        CanvasRequestPolicy.check(CanvasSource.BETTER_LYRICS)
        return try {
            val response = client.get("${BASE_URL}health") {
                header(HttpHeaders.CacheControl, "no-cache")
            }
            response.status == HttpStatusCode.OK
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            CanvasLog.w(failure, "BetterLyrics health check failed")
            false
        }
    }

    private suspend fun resolveBySource(
        source: CanvasSource,
        betterLyrics: suspend () -> CanvasArtwork?,
        appleMusic: suspend () -> CanvasArtwork?,
    ): CanvasArtwork? {
        if (source.accepts(CanvasSource.BETTER_LYRICS)) {
            betterLyrics()?.let { return it }
        }
        return if (source.accepts(CanvasSource.APPLE_MUSIC)) appleMusic() else null
    }

    private suspend fun findArtwork(
        query: CatalogQuery,
        forceRefresh: Boolean = false,
    ): CanvasArtwork? {
        CanvasRequestPolicy.check(CanvasSource.BETTER_LYRICS)
        val key = query.cacheKey()
        val now = SystemClock.elapsedRealtime()
        synchronized(cacheGuard) {
            if (forceRefresh) cache.remove(key)
            cache[key]?.let { stored ->
                if (stored.validUntilMs > now) return stored.artwork
                cache.remove(key)
            }
        }

        return try {
            val response = client.get(BASE_URL) {
                query.parameters().forEach { (name, value) -> parameter(name, value) }
                if (forceRefresh) header(HttpHeaders.CacheControl, "no-cache")
            }
            CanvasRequestPolicy.check(CanvasSource.BETTER_LYRICS)
            if (response.status != HttpStatusCode.OK) return null

            val artwork = response.body<CanvasArtwork>().copy(source = CanvasSource.BETTER_LYRICS)
            synchronized(cacheGuard) {
                cache[key] = CacheEntry(artwork, SystemClock.elapsedRealtime() + CACHE_TTL_MS)
            }
            artwork
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            CanvasLog.w(failure, "BetterLyrics artwork lookup failed")
            null
        }
    }

    private fun parseAppleAlbumUrl(value: String): Pair<String, String>? {
        val parsed = runCatching { URI(value) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        if (!parsed.host.equals("music.apple.com", ignoreCase = true)) return null
        val segments = parsed.path.orEmpty().split('/').filter(String::isNotBlank)
        val albumId = segments.lastOrNull()?.takeIf { id -> id.all(Char::isDigit) } ?: return null
        val storefront = segments.firstOrNull()?.takeIf { it.length == 2 } ?: return null
        return albumId to storefront
    }
}
