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
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.LinkedHashMap
import java.util.Locale

object AppleMusicProvider {
    private const val CATALOG = "https://amp-api.music.apple.com/v1/catalog"
    private const val STORE_FRONT_DEFAULT = "us"
    private const val CACHE_LIFETIME_MS = 86_400_000L
    private const val SEARCH_RESULT_LIMIT = "10"

    private val payloadReader = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }
    private val resultsCache = ArtworkLookupCache()
    private val catalogClient by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 25_000
                socketTimeoutMillis = 25_000
            }
            install(ContentEncoding) {
                gzip()
                deflate()
            }
            install(HttpCache)
            expectSuccess = false
        }
    }
    private val tokenSource by lazy { AppleMusicWebToken(catalogClient) }

    suspend fun isHealthy(): Boolean {
        val response = catalogGet("$CATALOG/$STORE_FRONT_DEFAULT/charts", mapOf("types" to "albums", "limit" to "1"))
        return response?.containsKey("results") == true
    }

    suspend fun getByAlbumArtist(
        album: String,
        artist: String,
        storefront: String = STORE_FRONT_DEFAULT,
    ): CanvasArtwork? {
        val key = lookupKey("album", album, artist, storefront)
        resultsCache.get(key)?.let { return it.artwork }
        return searchForMotion(album, artist, album, storefront, "albums")
            ?.also { resultsCache.put(key, it) }
    }

    suspend fun getBySongArtist(
        song: String,
        artist: String,
        album: String? = null,
        storefront: String = STORE_FRONT_DEFAULT,
        forceRefresh: Boolean = false,
    ): CanvasArtwork? {
        val key = lookupKey("track", song, artist, album.orEmpty(), storefront)
        if (forceRefresh) {
            resultsCache.remove(key)
        } else {
            resultsCache.get(key)?.let { return it.artwork }
        }
        return searchForMotion(song, artist, album, storefront, "songs", forceRefresh)
            ?.also { resultsCache.put(key, it) }
    }

    suspend fun getByAlbumId(
        albumId: String,
        storefront: String = STORE_FRONT_DEFAULT,
    ): CanvasArtwork? {
        val key = lookupKey("id", albumId, storefront)
        resultsCache.get(key)?.let { return it.artwork }
        val resolved = loadAlbumMotion(albumId, storefront, null)
        resultsCache.put(key, resolved)
        return resolved
    }

    private suspend fun searchForMotion(
        term: String,
        artist: String,
        album: String?,
        storefront: String,
        kind: String,
        forceRefresh: Boolean = false,
    ): CanvasArtwork? {
        CanvasRequestPolicy.check(CanvasSource.APPLE_MUSIC)
        var searchTerm = term
        if (!searchTerm.contains(artist, ignoreCase = true)) searchTerm = "$artist $searchTerm"
        if (!album.isNullOrBlank() && !searchTerm.contains(album, ignoreCase = true)) searchTerm = "$searchTerm $album"
        val url = "$CATALOG/$storefront/search"
        return try {
            val document = catalogGet(
                url,
                buildMap {
                    put("term", searchTerm)
                    put("types", kind)
                    put("limit", SEARCH_RESULT_LIMIT)
                    put("extend", "editorialVideo")
                    put("include", "albums")
                },
                forceRefresh,
            ) ?: return null

            val records = document.objectAt("results")
                ?.objectAt(kind)
                ?.arrayAt("data")
                .orEmpty()
                .mapNotNull { it as? JsonObject }
                .mapNotNull { item -> CatalogCandidate.read(item, term, artist, album) }
                .sortedByDescending(CatalogCandidate::rank)

            for (candidate in records) {
                if (candidate.rank < 12) continue
                val albumId = candidate.albumId ?: continue
                if (albumId.startsWith("pl.")) continue

                val fromSearch = candidate.motionArtwork()
                if (fromSearch != null) return fromSearch

                val fromAlbum = loadAlbumMotion(
                    albumId = albumId,
                    storefront = storefront,
                    fallbackArtist = candidate.artist,
                    titleOverride = candidate.trackTitle,
                    artistOverride = candidate.trackArtist,
                    forceRefresh = forceRefresh,
                )
                if (fromAlbum != null) return fromAlbum
            }
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            CanvasLog.e(failure, "Apple Music catalog search failed for %s", term)
            null
        }
    }

    private suspend fun loadAlbumMotion(
        albumId: String,
        storefront: String,
        fallbackArtist: String?,
        titleOverride: String? = null,
        artistOverride: String? = null,
        forceRefresh: Boolean = false,
    ): CanvasArtwork? {
        if (albumId.startsWith("pl.")) return null
        CanvasRequestPolicy.check(CanvasSource.APPLE_MUSIC)
        return try {
            val document = catalogGet(
                "$CATALOG/$storefront/albums/$albumId",
                mapOf("extend" to "editorialVideo", "include" to "tracks"),
                forceRefresh,
            ) ?: return null
            val album = document.arrayAt("data")?.firstOrNull() as? JsonObject ?: return null
            val fields = album.objectAt("attributes") ?: return null
            val albumName = fields.text("name").orEmpty()
            if (isEditorialCollection(albumName)) return null

            val motion = fields.objectAt("editorialVideo")?.let { EditorialMotion.read(it) } ?: return null
            if (motion.isEmpty) return null
            CanvasArtwork(
                source = CanvasSource.APPLE_MUSIC,
                name = titleOverride ?: albumName,
                artist = artistOverride ?: fields.text("artistName") ?: fallbackArtist,
                albumId = albumId,
                albumName = albumName,
                animated = motion.horizontal,
                animatedVertical = motion.vertical,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            CanvasLog.e(failure, "Apple Music album lookup failed for %s", albumId)
            null
        }
    }

    private suspend fun catalogGet(
        url: String,
        parameters: Map<String, String>,
        refresh: Boolean = false,
    ): JsonObject? {
        suspend fun send(token: String): HttpResponse {
            CanvasRequestPolicy.check(CanvasSource.APPLE_MUSIC)
            return catalogClient.get(url) {
                header("Authorization", "Bearer $token")
                header("Origin", "https://music.apple.com")
                header("Referer", "https://music.apple.com/")
                header("User-Agent", "Mozilla/5.0")
                if (refresh) header("Cache-Control", "no-cache")
                parameters.forEach { (name, value) -> parameter(name, value) }
            }
        }

        val firstToken = tokenSource.get()
        val firstResponse = send(firstToken)
        val finalResponse = if (firstResponse.status == HttpStatusCode.Unauthorized || firstResponse.status == HttpStatusCode.Forbidden) {
            send(tokenSource.get(rejectedToken = firstToken))
        } else {
            firstResponse
        }
        if (finalResponse.status != HttpStatusCode.OK) {
            CanvasLog.w("Apple Music catalog returned HTTP %s", finalResponse.status.value)
            return null
        }
        return payloadReader.parseToJsonElement(finalResponse.bodyAsText()) as? JsonObject
    }

    private fun lookupKey(category: String, vararg values: String): String =
        (listOf(category) + values).joinToString("|") { it.trim().lowercase(Locale.ROOT) }

    private fun isEditorialCollection(title: String): Boolean {
        val normalized = title.lowercase(Locale.ROOT)
        return EDITORIAL_EXCLUSIONS.any(normalized::contains)
    }

    private data class EditorialMotion(
        val horizontal: String?,
        val vertical: String?,
    ) {
        val isEmpty: Boolean
            get() = horizontal.isNullOrBlank() && vertical.isNullOrBlank()

        companion object {
            fun read(json: JsonObject): EditorialMotion {
                val raw = json.objectAt("motionDetailRaw")?.videoLink()
                val square = json.objectAt("motionDetailSquare")?.videoLink()
                val tall = json.objectAt("motionDetailTall")?.videoLink()
                val still = json.objectAt("motionDetailStatic")?.videoLink()
                return EditorialMotion(horizontal = raw ?: square ?: still ?: tall, vertical = tall)
            }

            private fun JsonObject.videoLink(): String? =
                listOf("video", "videoUrl", "hlsUrl", "url").firstNotNullOfOrNull { key -> text(key) }
        }
    }

    private data class CatalogCandidate(
        val json: JsonObject,
        val rank: Int,
        val albumId: String?,
        val trackTitle: String?,
        val trackArtist: String?,
        val artist: String?,
        private val isTrack: Boolean,
    ) {
        fun motionArtwork(): CanvasArtwork? {
            val fields = json.objectAt("attributes") ?: return null
            val motion = fields.objectAt("editorialVideo")?.let { EditorialMotion.read(it) } ?: return null
            if (motion.isEmpty) return null
            val name = fields.text("name")
            return CanvasArtwork(
                source = CanvasSource.APPLE_MUSIC,
                name = name,
                artist = artist,
                albumId = albumId,
                albumName = if (isTrack) fields.text("collectionName") else name,
                animated = motion.horizontal,
                animatedVertical = motion.vertical,
            )
        }

        companion object {
            fun read(item: JsonObject, song: String, artist: String, album: String?): CatalogCandidate? {
                val fields = item.objectAt("attributes") ?: return null
                val resultArtist = fields.text("artistName").orEmpty()
                val title = fields.text("name").orEmpty()
                val collection = fields.text("collectionName").orEmpty()
                if (listOf(title, collection).any(::isExcludedSearchTitle)) return null
                val artistOverlap = tokenOverlap(resultArtist, artist)
                if (!resultArtist.equals(artist, ignoreCase = true) && artistOverlap == 0.0) return null

                val rank = score(title, resultArtist, collection, song, artist, album)
                val type = item.text("type")
                val track = type == "songs"
                val id = when (type) {
                    "albums" -> item.text("id")
                    "songs" -> item.objectAt("relationships")
                        ?.objectAt("albums")
                        ?.arrayAt("data")
                        ?.firstOrNull()
                        ?.let { (it as? JsonObject)?.text("id") }
                        ?: fields.text("collectionId")
                        ?: fields.text("url")?.substringAfter("/album/", "")
                            ?.substringBefore('?')
                            ?.substringAfterLast('/')
                            ?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
                    else -> null
                }
                return CatalogCandidate(
                    json = item,
                    rank = rank,
                    albumId = id,
                    trackTitle = title.takeIf { track },
                    trackArtist = resultArtist.takeIf { track },
                    artist = resultArtist,
                    isTrack = track,
                )
            }

            private fun score(
                resultTitle: String,
                resultArtist: String,
                resultAlbum: String,
                requestedTitle: String,
                requestedArtist: String,
                requestedAlbum: String?,
            ): Int {
                var points = if (resultArtist.equals(requestedArtist, true)) 10 else 5
                points += when {
                    resultTitle.equals(requestedTitle, true) -> 15
                    containsEither(resultTitle, requestedTitle) -> 7
                    else -> -10
                }
                for (edition in EDITION_MARKERS) {
                    val asked = requestedTitle.contains(edition, true)
                    val returned = resultTitle.contains(edition, true)
                    if (asked && returned) points += 5 else if (!asked && returned) points -= 3
                }
                if (!requestedAlbum.isNullOrBlank() && resultAlbum.isNotBlank()) {
                    points += when {
                        resultAlbum.equals(requestedAlbum, true) -> 20
                        containsEither(resultAlbum, requestedAlbum) -> 10
                        else -> 0
                    }
                }
                return points
            }

            private fun isExcludedSearchTitle(value: String): Boolean =
                EXCLUDED_SEARCH_MARKERS.any(value.lowercase(Locale.ROOT)::contains)

            private fun containsEither(left: String, right: String): Boolean =
                left.contains(right, true) || right.contains(left, true)

            private fun tokenOverlap(left: String, right: String): Double {
                val a = left.normalizedTokens()
                val b = right.normalizedTokens()
                if (a.isEmpty() || b.isEmpty()) return 0.0
                return a.intersect(b).size.toDouble() / a.union(b).size
            }

            private fun String.normalizedTokens(): Set<String> =
                lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+"))
                    .filter(String::isNotBlank)
                    .toSet()
        }
    }

    private class ArtworkLookupCache {
        private data class Entry(val artwork: CanvasArtwork?, val savedAt: Long)
        data class Value(val artwork: CanvasArtwork?)
        private val entries = LinkedHashMap<String, Entry>(CACHE_ENTRY_LIMIT, 0.75f, true)

        @Synchronized
        fun get(key: String): Value? {
            val entry = entries[key] ?: return null
            if (System.currentTimeMillis() - entry.savedAt >= CACHE_LIFETIME_MS) {
                entries.remove(key)
                return null
            }
            return Value(entry.artwork)
        }

        @Synchronized
        fun put(key: String, value: CanvasArtwork?) {
            entries[key] = Entry(value, System.currentTimeMillis())
            while (entries.size > CACHE_ENTRY_LIMIT) {
                entries.entries.iterator().run {
                    if (hasNext()) {
                        next()
                        remove()
                    }
                }
            }
        }

        @Synchronized
        fun remove(key: String) {
            entries.remove(key)
        }
    }

    private fun JsonObject.objectAt(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arrayAt(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.text(key: String): String? = (this[key] as? JsonElement)?.jsonPrimitive?.contentOrNull

    private fun JsonElement?.objectAt(key: String): JsonObject? = (this as? JsonObject)?.objectAt(key)
    private fun JsonElement?.arrayAt(key: String): JsonArray? = (this as? JsonObject)?.arrayAt(key)

    private val EDITORIAL_EXCLUSIONS = listOf(
        "playlist", "set list", "essentials", "dj mix", "mixed", "apple music", "today's hits", "session",
    )
    private val EXCLUDED_SEARCH_MARKERS = listOf(
        "playlist", "set list", "essentials", "dj mix", "mixed", "apple music", "today's hits", "session",
    )
    private val EDITION_MARKERS = listOf("deluxe", "expanded", "remastered", "remix", "version", "edit", "mix", "bonus")
    private const val CACHE_ENTRY_LIMIT = 128
}
