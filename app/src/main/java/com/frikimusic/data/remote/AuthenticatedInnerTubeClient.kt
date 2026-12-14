/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import android.util.Log
import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.Song
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

 
 
 

@Singleton
class AuthenticatedInnerTubeClient @Inject constructor(
    private val sessionStore: YouTubeSessionStore
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun isSignedIn(): Boolean = sessionStore.load()?.isAuthenticated == true

    fun signOut() {
        sessionStore.clear()
        android.webkit.CookieManager.getInstance().removeAllCookies(null)
        android.webkit.CookieManager.getInstance().flush()
    }

    suspend fun likedSongs(): List<Song> = browseItems(BROWSE_ID_LIKED_VIDEOS).mapNotNull(::parseSong).distinctBy { it.id }

    suspend fun historySongs(): List<Song> = browseItems(BROWSE_ID_HISTORY)
        .mapNotNull(::parseSong)
        .distinctBy { it.id }

    suspend fun playlists(): List<Playlist> = browseItems(BROWSE_ID_LIKED_PLAYLISTS)
        .mapNotNull(::parsePlaylist)
        .distinctBy { it.id }

    suspend fun playlistSongs(playlistId: String): List<Song> {
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        return browseItems(browseId).mapNotNull(::parseSong).distinctBy { it.id }
    }

    suspend fun guestHomeSections(maxSections: Int = 6, maxItemsPerSection: Int = 12): List<HomeSection> = withContext(Dispatchers.IO) {
        parseHomeSections(browseGuest(BROWSE_ID_HOME), maxSections, maxItemsPerSection)
    }

     
    suspend fun homeSections(maxSections: Int = 8, maxItemsPerSection: Int = 12): List<HomeSection> = withContext(Dispatchers.IO) {
        val session = sessionStore.load() ?: return@withContext emptyList()
        parseHomeSections(browse(session, browseId = BROWSE_ID_HOME), maxSections, maxItemsPerSection)
    }

     
    suspend fun relatedQueue(videoId: String, maxItems: Int = 25): List<Song> = withContext(Dispatchers.IO) {
        val session = sessionStore.load()
        val response = next(session, videoId)
        response.namedObjects("playlistPanelVideoRenderer")
            .mapNotNull(::parseQueueSong)
            .filterNot { it.videoId == videoId }
            .distinctBy { it.id }
            .take(maxItems)
    }

    private fun parseHomeSections(response: JsonObject, maxSections: Int, maxItemsPerSection: Int): List<HomeSection> {
        val shelves = SHELF_RENDERER_NAMES.flatMap { name -> response.namedObjects(name).map { name to it } }
        Log.d(TAG_HOME, "shelves encontrados por tipo: ${shelves.groupingBy { it.first }.eachCount()}")
        val sections = shelves.mapNotNull { (rendererName, shelf) ->
            val title = shelfTitle(shelf)
            if (title.isBlank()) {
                Log.d(TAG_HOME, "shelf $rendererName descartado: sin título")
                return@mapNotNull null
            }
            val rawItems = shelf.namedObjects("musicResponsiveListItemRenderer") + shelf.namedObjects("musicTwoRowItemRenderer")
            val songs = rawItems.mapNotNull { renderer -> parseSong(renderer) ?: parseTwoRowSong(renderer) }
                .distinctBy { it.id }
                .take(maxItemsPerSection)
            Log.d(TAG_HOME, "shelf '$title' ($rendererName): ${rawItems.size} items crudos -> ${songs.size} canciones")
            if (songs.isEmpty()) null else HomeSection(title, songs.map { HomeSectionItem.SongEntry(it) })
        }.distinctBy { it.title }.take(maxSections)
        Log.d(TAG_HOME, "secciones finales de Home: ${sections.map { it.title }}")
        return sections
    }

    private fun shelfTitle(shelf: JsonObject): String {
        val fromRuns = (
            shelf.at("header", "musicCarouselShelfBasicHeaderRenderer", "title", "runs")
                ?: shelf.at("header", "musicCardShelfHeaderBasicRenderer", "title", "runs")
                ?: shelf.at("title", "runs")
            )?.asJsonArray?.joinTexts()?.trim()
        if (!fromRuns.isNullOrBlank()) return fromRuns
        val simple = shelf.at("header", "musicCarouselShelfBasicHeaderRenderer", "title", "simpleText")?.asString
            ?: shelf.at("header", "musicCardShelfHeaderBasicRenderer", "title", "simpleText")?.asString
            ?: shelf.at("title", "simpleText")?.asString
        return simple?.trim().orEmpty()
    }

    private fun browseGuest(browseId: String): JsonObject {
        val locale = Locale.getDefault()
        val payload = JsonObject().apply {
            add("context", JsonObject().apply {
                add("client", JsonObject().apply {
                    addProperty("clientName", "WEB_REMIX")
                    addProperty("clientVersion", CLIENT_VERSION)
                    addProperty("hl", locale.language.ifBlank { "es" })
                    addProperty("gl", locale.country.ifBlank { "EC" })
                })
            })
            addProperty("browseId", browseId)
        }
        val request = Request.Builder()
            .url("$API_URL/browse?prettyPrint=false&key=$GUEST_API_KEY")
            .post(payload.toString().toRequestBody(JSON))
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("X-Goog-Api-Format-Version", "1")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .header("X-Origin", ORIGIN)
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("YouTube Music respondió ${response.code}")
            JsonParser.parseString(requireNotNull(response.body).string()).asJsonObject
        }
    }

    private suspend fun browseItems(browseId: String): List<JsonObject> = withContext(Dispatchers.IO) {
        val session = sessionStore.load() ?: return@withContext emptyList()
        val response = browse(session, browseId = browseId)
        val output = response.namedObjects("musicResponsiveListItemRenderer").toMutableList()
        output += response.namedObjects("musicTwoRowItemRenderer")

        var next = response.firstContinuation()
        repeat(MAX_CONTINUATION_PAGES) {
            val token = next ?: return@repeat
            val page = browse(session, continuation = token)
            output += page.namedObjects("musicResponsiveListItemRenderer")
            output += page.namedObjects("musicTwoRowItemRenderer")
            next = page.firstContinuation()
        }
        output
    }

    private fun browse(session: YouTubeSession, browseId: String? = null, continuation: String? = null): JsonObject {
        val locale = Locale.getDefault()
        val payload = JsonObject().apply {
            add("context", JsonObject().apply {
                add("client", JsonObject().apply {
                    addProperty("clientName", "WEB_REMIX")
                    addProperty("clientVersion", CLIENT_VERSION)
                    addProperty("hl", locale.language.ifBlank { "es" })
                    addProperty("gl", locale.country.ifBlank { "EC" })
                    session.visitorData?.let { addProperty("visitorData", it) }
                })
                add("user", JsonObject().apply { session.dataSyncId?.let { addProperty("onBehalfOfUser", it) } })
                add("request", JsonObject().apply { addProperty("useSsl", true) })
            })
            browseId?.let { addProperty("browseId", it) }
            continuation?.let { addProperty("continuation", it) }
        }
        val request = Request.Builder()
            .url("$API_URL/browse?prettyPrint=false")
            .post(payload.toString().toRequestBody(JSON))
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("X-Goog-Api-Format-Version", "1")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .header("X-Origin", ORIGIN)
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("Cookie", session.cookie)
            .apply {
                session.visitorData?.let { header("X-Goog-Visitor-Id", it) }
                sapisid(session.cookie)?.let { value ->
                    val timestamp = System.currentTimeMillis() / 1_000
                    header("Authorization", "SAPISIDHASH ${timestamp}_${sha1("$timestamp $value $ORIGIN")}")
                }
            }
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("YouTube Music respondió ${response.code}")
            JsonParser.parseString(requireNotNull(response.body).string()).asJsonObject
        }
    }

     
    private fun next(session: YouTubeSession?, videoId: String): JsonObject {
        val locale = Locale.getDefault()
        val payload = JsonObject().apply {
            add("context", JsonObject().apply {
                add("client", JsonObject().apply {
                    addProperty("clientName", "WEB_REMIX")
                    addProperty("clientVersion", CLIENT_VERSION)
                    addProperty("hl", locale.language.ifBlank { "es" })
                    addProperty("gl", locale.country.ifBlank { "EC" })
                    session?.visitorData?.let { addProperty("visitorData", it) }
                })
                session?.let { s -> add("user", JsonObject().apply { s.dataSyncId?.let { addProperty("onBehalfOfUser", it) } }) }
                add("request", JsonObject().apply { addProperty("useSsl", true) })
            })
            addProperty("videoId", videoId)
            addProperty("playlistId", "RDAMVM$videoId")
            addProperty("isAudioOnly", true)
        }
        val builder = Request.Builder()
            .url("$API_URL/next?prettyPrint=false" + if (session == null) "&key=$GUEST_API_KEY" else "")
            .post(payload.toString().toRequestBody(JSON))
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("X-Goog-Api-Format-Version", "1")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .header("X-Origin", ORIGIN)
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
        if (session != null) {
            builder.header("Cookie", session.cookie)
            session.visitorData?.let { builder.header("X-Goog-Visitor-Id", it) }
            sapisid(session.cookie)?.let { value ->
                val timestamp = System.currentTimeMillis() / 1_000
                builder.header("Authorization", "SAPISIDHASH ${timestamp}_${sha1("$timestamp $value $ORIGIN")}")
            }
        }
        return http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("YouTube Music respondió ${response.code}")
            JsonParser.parseString(requireNotNull(response.body).string()).asJsonObject
        }
    }

    private fun parseQueueSong(renderer: JsonObject): Song? {
        val videoId = renderer.get("videoId")?.asString ?: return null
        val title = renderer.at("title", "runs")?.asJsonArray?.joinTexts()?.trim().orEmpty()
        if (title.isBlank()) return null
        val artist = (renderer.at("longBylineText", "runs") ?: renderer.at("shortBylineText", "runs"))
            ?.asJsonArray?.firstOrNull()?.asJsonObjectOrNull()?.get("text")?.asString?.trim()
            ?.takeIf { it.isNotBlank() } ?: "YouTube Music"
        val duration = renderer.at("lengthText", "runs")?.asJsonArray?.joinTexts()?.let(::durationSeconds) ?: 0
        val thumbnail = renderer.at("thumbnail", "thumbnails")?.asJsonArray?.lastUrl().orEmpty()
        return Song(videoId, title, artist, duration, thumbnail, videoId)
    }

    private fun parseTwoRowSong(renderer: JsonObject): Song? {
        val videoId = renderer.at("navigationEndpoint", "watchEndpoint", "videoId")?.asString
            ?: renderer.at("overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint", "watchEndpoint", "videoId")?.asString
            ?: return null
        val title = renderer.at("title", "runs")?.asJsonArray?.joinTexts()?.trim().orEmpty()
        if (title.isBlank()) return null
        val artist = renderer.at("subtitle", "runs")?.asJsonArray
            ?.mapNotNull { it.asJsonObjectOrNull()?.get("text")?.asString }
            ?.takeWhile { it.trim() != "•" }
            ?.joinToString("")?.trim()?.ifBlank { null } ?: "YouTube Music"
        val thumbnail = renderer.at("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail", "thumbnails")?.asJsonArray?.lastUrl()
            ?: renderer.thumbnailUrl()
        return Song(videoId, title, artist, 0, thumbnail, videoId)
    }

    private fun parseSong(renderer: JsonObject): Song? {
        val videoId = renderer.at("playlistItemData", "videoId")?.asString
            ?: renderer.at("overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint", "watchEndpoint", "videoId")?.asString
            ?: renderer.flexRun(0)?.at("navigationEndpoint", "watchEndpoint", "videoId")?.asString
            ?: return null
        val title = renderer.flexRun(0)?.get("text")?.asString?.trim().orEmpty()
        if (title.isBlank()) return null
        val artist = renderer.flexRuns(1).mapNotNull { it.get("text")?.asString }
            .takeWhile { it.trim() != "•" }
            .filterNot { TIME.matches(it.trim()) }
            .joinToString("").trim().ifBlank { "YouTube Music" }
        val duration = renderer.fixedRun()?.get("text")?.asString?.let(::durationSeconds)
            ?: renderer.flexRuns(1).mapNotNull { it.get("text")?.asString }.firstOrNull { TIME.matches(it.trim()) }?.let(::durationSeconds)
            ?: 0
        return Song(videoId, title, artist, duration, renderer.thumbnailUrl(), videoId)
    }

    private fun parsePlaylist(renderer: JsonObject): Playlist? {
        val rawId = renderer.at("navigationEndpoint", "browseEndpoint", "browseId")?.asString ?: return null
        val id = rawId.removePrefix("VL")
        if (id.isBlank()) return null
        val title = renderer.at("title", "runs")?.asJsonArray?.joinTexts().orEmpty()
        if (title.isBlank()) return null
        val countText = renderer.at("subtitle", "runs")?.asJsonArray?.joinTexts().orEmpty()
        val count = Regex("\\d+[,.]?\\d*").find(countText)?.value?.replace(",", "")?.toIntOrNull() ?: 0
        return Playlist(id, title, renderer.thumbnailUrl(), count)
    }

    private fun JsonObject.thumbnailUrl(): String = at("thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails")
        ?.asJsonArray?.lastUrl()
        ?: at("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail", "thumbnails")?.asJsonArray?.lastUrl().orEmpty()

    private fun JsonObject.flexRuns(index: Int): List<JsonObject> {
        val columns = at("flexColumns")?.asJsonArray ?: return emptyList()
        val column = if (index in 0 until columns.size()) columns[index].asJsonObjectOrNull() else null
        return column?.at("musicResponsiveListItemFlexColumnRenderer", "text", "runs")?.asJsonArray
            ?.mapNotNull { it.asJsonObjectOrNull() }.orEmpty()
    }

    private fun JsonObject.flexRun(index: Int): JsonObject? = flexRuns(index).firstOrNull()

    private fun JsonObject.fixedRun(): JsonObject? = at("fixedColumns")?.asJsonArray?.firstOrNull()?.asJsonObjectOrNull()
        ?.at("musicResponsiveListItemFixedColumnRenderer", "text", "runs")?.asJsonArray?.firstOrNull()?.asJsonObjectOrNull()

    private fun JsonObject.namedObjects(name: String): List<JsonObject> = buildList { visit(name, this) }

    private fun JsonElement.visit(name: String, output: MutableList<JsonObject>) {
        when {
            isJsonObject -> asJsonObject.entrySet().forEach { (key, value) ->
                if (key == name && value.isJsonObject) output += value.asJsonObject
                value.visit(name, output)
            }
            isJsonArray -> asJsonArray.forEach { it.visit(name, output) }
        }
    }

    private fun JsonObject.firstContinuation(): String? = namedObjects("continuationCommand")
        .firstNotNullOfOrNull { it.get("token")?.asString }

    private fun JsonObject.at(vararg keys: String): JsonElement? = keys.fold(this as JsonElement?) { node, key ->
        node?.takeIf { it.isJsonObject }?.asJsonObject?.get(key)
    }

    private fun JsonElement?.asJsonObjectOrNull(): JsonObject? = takeIf { it?.isJsonObject == true }?.asJsonObject

    private fun JsonArray.lastUrl(): String? = lastOrNull()?.asJsonObjectOrNull()?.get("url")?.asString

    private fun JsonArray.joinTexts(): String = joinToString("") { it.asJsonObjectOrNull()?.get("text")?.asString.orEmpty() }

    private fun durationSeconds(value: String): Int {
        val parts = value.trim().split(':').mapNotNull { it.toIntOrNull() }
        return when (parts.size) { 2 -> parts[0] * 60 + parts[1]; 3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]; else -> 0 }
    }

    private fun sapisid(cookie: String): String? = cookie.split(';').firstNotNullOfOrNull { part ->
        part.trim().takeIf { it.startsWith("SAPISID=") }?.substringAfter('=')
    }

    private fun sha1(value: String): String = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

    private companion object {
        const val ORIGIN = "https://music.youtube.com"
        const val API_URL = "$ORIGIN/youtubei/v1"
        const val CLIENT_VERSION = "1.20260818.08.00"
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
        const val MAX_CONTINUATION_PAGES = 20
        val JSON = "application/json; charset=utf-8".toMediaType()
        val TIME = Regex("^\\d{1,3}(:\\d{2}){1,2}$")
        const val BROWSE_ID_LIKED_VIDEOS = "FEmusic_liked_videos"
        const val BROWSE_ID_LIKED_PLAYLISTS = "FEmusic_liked_playlists"
        const val BROWSE_ID_HISTORY = "FEmusic_history"
        const val BROWSE_ID_HOME = "FEmusic_home"
        const val GUEST_API_KEY = "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30"
        const val TAG_HOME = "FrikiHomeParser"
        val SHELF_RENDERER_NAMES = listOf(
            "musicCarouselShelfRenderer",
            "musicImmersiveCarouselShelfRenderer",
            "musicCardShelfRenderer",
        )
    }
}
