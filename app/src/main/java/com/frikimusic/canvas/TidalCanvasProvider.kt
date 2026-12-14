/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

object TidalCanvasProvider {
    private const val CATALOG_SEARCH = "https://api.tidal.com/v1/search"
    private const val EMBEDDED_CATALOG_KEY = "vNVdglQOjFJJGG2U"
    private const val REQUEST_TIMEOUT_MS = 18_000L
    private val validArtworkId = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

    private val http by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    addInterceptor { chain -> CanvasRequestPolicy.intercept(chain, CanvasSource.TIDAL) }
                }
            }
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            install(HttpTimeout) {
                connectTimeoutMillis = 12_000
                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                socketTimeoutMillis = REQUEST_TIMEOUT_MS
            }
            expectSuccess = true
        }
    }

    suspend fun getBySongArtist(song: String, artist: String, storefront: String): CanvasArtwork? {
        val matches = lookupTracks("$artist $song", storefront, MAX_SEARCH_RESULTS)
        for (track in matches) {
            val release = track.album ?: continue
            val animation = makeResourceUrl(release.videoCover, "videos", "1280x1280.mp4") ?: continue
            val artwork = CanvasArtwork(
                source = CanvasSource.TIDAL,
                name = track.title,
                artist = track.artists.joinToString(", ") { it.name },
                albumName = release.title,
                static = makeResourceUrl(release.cover, "images", "640x640.jpg"),
                videoUrl = animation,
            )
            if (artwork.matchesSongIdentity(song, artist)) return artwork
        }
        return null
    }

    suspend fun isHealthy(): Boolean = lookupTracks(HEALTH_QUERY, DEFAULT_STOREFRONT, HEALTH_RESULT_LIMIT).isNotEmpty()

    private suspend fun lookupTracks(query: String, storefront: String, limit: Int): List<CatalogTrack> {
        CanvasRequestPolicy.check(CanvasSource.TIDAL)
        val result = http.get(CATALOG_SEARCH) {
            header("X-Tidal-Token", EMBEDDED_CATALOG_KEY)
            parameter("query", query)
            parameter("types", TRACK_ENTITY)
            parameter("countryCode", storefront.uppercase(Locale.ROOT))
            parameter("limit", limit)
        }.body<CatalogSearchReply>()
        CanvasRequestPolicy.check(CanvasSource.TIDAL)
        return result.tracks?.items.orEmpty()
    }

    private fun makeResourceUrl(id: String?, collection: String, filename: String): String? {
        if (id == null || !validArtworkId.matches(id)) return null
        val objectPath = id.replace('-', '/')
        return "https://resources.tidal.com/$collection/$objectPath/$filename"
    }

    @Serializable
    private data class CatalogSearchReply(val tracks: TrackCollection? = null)

    @Serializable
    private data class TrackCollection(val items: List<CatalogTrack> = emptyList())

    @Serializable
    private data class CatalogTrack(
        val title: String,
        val artists: List<CatalogArtist> = emptyList(),
        val album: CatalogRelease? = null,
    )

    @Serializable
    private data class CatalogArtist(val name: String)

    @Serializable
    private data class CatalogRelease(
        val title: String? = null,
        val cover: String? = null,
        val videoCover: String? = null,
    )

    private const val TRACK_ENTITY = "TRACKS"
    private const val MAX_SEARCH_RESULTS = 10
    private const val HEALTH_QUERY = "music"
    private const val HEALTH_RESULT_LIMIT = 1
    private const val DEFAULT_STOREFRONT = "US"
}
