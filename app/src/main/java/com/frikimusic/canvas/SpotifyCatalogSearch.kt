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
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import kotlin.math.abs

internal class SpotifyCatalogSearch(
    private val client: HttpClient,
    private val userAgent: String,
) {
    private val parser = Json { ignoreUnknownKeys = true }

    suspend fun find(
        song: String,
        artist: String,
        accessToken: String,
        clientToken: String,
    ): List<SpotifyTrackCandidate> {
        val phrase = "$song $artist"
        val graphResult = graphSearch(phrase, accessToken, clientToken)
            .filter { it.artwork.matchesSongIdentity(song, artist) }
        if (graphResult.isNotEmpty()) return graphResult

        CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
        val response = client.get("https://api.spotify.com/v1/search") {
            header("Authorization", "Bearer $accessToken")
            header("Client-Token", clientToken)
            header("User-Agent", userAgent)
            parameter("q", phrase)
            parameter("type", "track")
            parameter("limit", "10")
        }
        if (response.status != HttpStatusCode.OK) throw SpotifyCanvasProvider.RequestException(response.status.value)
        val document = parser.parseToJsonElement(response.bodyAsText()) as? JsonObject ?: return emptyList()
        return document.objectAt("tracks")
            .arrayAt("items")
            .mapNotNull { (it as? JsonObject)?.let(::readRestTrack) }
            .filter { it.artwork.matchesSongIdentity(song, artist) }
    }

    private suspend fun graphSearch(
        phrase: String,
        accessToken: String,
        clientToken: String,
    ): List<SpotifyTrackCandidate> {
        val variables = kotlinx.serialization.json.buildJsonObject {
            put("searchTerm", phrase)
            put("offset", 0)
            put("limit", 10)
            put("numberOfTopResults", 5)
            put("includeAudiobooks", false)
            put("includePreReleases", false)
        }
        val query = kotlinx.serialization.json.buildJsonObject {
            putJsonObject("persistedQuery") {
                put("version", 1)
                put("sha256Hash", PERSISTED_TRACK_SEARCH)
            }
        }
        CanvasRequestPolicy.check(CanvasSource.SPOTIFY)
        val response = client.get("https://api-partner.spotify.com/pathfinder/v1/query") {
            header("Authorization", "Bearer $accessToken")
            header("Client-Token", clientToken)
            header("App-Platform", "WebPlayer")
            header("User-Agent", userAgent)
            parameter("operationName", "searchTracks")
            parameter("variables", variables.toString())
            parameter("extensions", query.toString())
        }
        if (response.status.value == 401 || response.status.value == 429) {
            throw SpotifyCanvasProvider.RequestException(response.status.value)
        }
        if (response.status != HttpStatusCode.OK) return emptyList()
        val document = parser.parseToJsonElement(response.bodyAsText()) as? JsonObject ?: return emptyList()
        return document.objectAt("data")
            .objectAt("searchV2")
            .objectAt("tracksV2")
            .arrayAt("items")
            .mapNotNull { row ->
                (row as? JsonObject)
                    ?.objectAt("item")
                    ?.objectAt("data")
                    ?.let(::readGraphTrack)
            }
    }

    private fun readGraphTrack(track: JsonObject): SpotifyTrackCandidate? {
        val artists = track.objectAt("artists")
            .arrayAt("items")
            .mapNotNull { (it as? JsonObject)?.objectAt("profile")?.string("name") }
        val album = track.objectAt("albumOfTrack")
        return buildCandidate(
            uri = track.string("uri") ?: track.string("id")?.let { "spotify:track:$it" },
            title = track.string("name"),
            artists = artists,
            album = album.string("name"),
            images = album.objectAt("coverArt").arrayAt("sources"),
        )
    }

    private fun readRestTrack(track: JsonObject): SpotifyTrackCandidate? {
        val artists = track.arrayAt("artists")
            .mapNotNull { (it as? JsonObject)?.string("name") }
        val album = track.objectAt("album")
        return buildCandidate(
            uri = track.string("uri") ?: track.string("id")?.let { "spotify:track:$it" },
            title = track.string("name"),
            artists = artists,
            album = album.string("name"),
            images = album.arrayAt("images"),
        )
    }

    private fun buildCandidate(
        uri: String?,
        title: String?,
        artists: List<String>,
        album: String?,
        images: JsonArray,
    ): SpotifyTrackCandidate? {
        val validUri = uri?.takeIf(TRACK_URI::matches) ?: return null
        val name = title?.takeIf(String::isNotBlank) ?: return null
        val cover = images.mapNotNull { it as? JsonObject }
            .minByOrNull { image -> abs((image.long("width") ?: 640L) - TARGET_COVER_WIDTH) }
            ?.string("url")
        return SpotifyTrackCandidate(
            uri = validUri,
            artwork = CanvasArtwork(
                source = CanvasSource.SPOTIFY,
                name = name,
                artist = artists.joinToString(", "),
                albumName = album,
                static = cover,
            ),
        )
    }

    private fun JsonObject.objectAt(key: String): JsonObject = this[key] as? JsonObject ?: EMPTY_OBJECT
    private fun JsonObject.arrayAt(key: String): JsonArray = this[key] as? JsonArray ?: EMPTY_ARRAY
    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    private companion object {
        const val PERSISTED_TRACK_SEARCH = "bc1ca2fcd0ba1013a0fc88e6cc4f190af501851e3dafd3e1ef85840297694428"
        const val TARGET_COVER_WIDTH = 640L
        val TRACK_URI = Regex("spotify:track:[A-Za-z0-9]{22}")
        val EMPTY_OBJECT = JsonObject(emptyMap())
        val EMPTY_ARRAY = JsonArray(emptyList())
    }
}

internal data class SpotifyTrackCandidate(
    val uri: String,
    val artwork: CanvasArtwork,
)
