/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.lyrics.ExtraLyricsSupport.string
import com.google.gson.JsonParser
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class LrcRedProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.LRC_RED

    private data class RedHit(val title: String, val artist: String?, val isrc: String?, val durationSeconds: Double?)

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        require(title.isNotBlank() && artist.isNotBlank()) { "Faltan título o artista" }
        val isrc = withTimeoutOrNull(IDENTIFY_TIMEOUT_MS) {
            ExtraLyricsSupport.identifyBini(title, artist, album, durationSeconds)?.isrc
        }
        val known = documentUrl(isrc)
        if (known != null) {
            ExtraLyricsSupport.ttmlResult(known, name)?.let { return@runCatching it }
        }
        val searchTitle = ExtraLyricsSupport.searchTitle(title)
        val searchArtist = ExtraLyricsSupport.searchArtist(artist)
        val searchUrl = ExtraLyricsSupport.url(SEARCH_URL, "q" to "$searchTitle $searchArtist".trim())
        val hits = parseHits(ExtraLyricsSupport.get(searchUrl))
        val best = pickBest(hits, searchTitle, searchArtist, durationSeconds * 1000L)
        val url = documentUrl(best?.isrc)
        if (url != null && url != known) {
            ExtraLyricsSupport.ttmlResult(url, name)?.let { return@runCatching it }
        }
        error("lrc.red no tiene esta canción")
    }

    private fun documentUrl(isrc: String?): String? {
        val code = isrc?.trim()?.uppercase()
        return if (code != null && ISRC.matches(code)) "${BASE_URL}s/$code.ttml" else null
    }

    private fun parseHits(body: String?): List<RedHit> {
        if (body.isNullOrBlank()) return emptyList()
        return runCatching {
            JsonParser.parseString(body).asJsonObject.getAsJsonArray("hits").mapNotNull { element ->
                val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                RedHit(
                    title = item.string("title") ?: return@mapNotNull null,
                    artist = item.string("artist"),
                    isrc = item.string("isrc"),
                    durationSeconds = item.get("duration")?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asDouble }.getOrNull() },
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun pickBest(hits: List<RedHit>, title: String, artist: String, durationMs: Long): RedHit? {
        val wantedCore = ExtraLyricsSupport.coreOf(title)
        val wantedVersion = ExtraLyricsSupport.versionOf(title)
        val wantedArtists = ExtraLyricsSupport.artistsOf(artist)
        val seconds = durationMs / 1000.0
        fun distance(hit: RedHit): Double =
            if (durationMs > 0 && hit.durationSeconds != null) abs(hit.durationSeconds - seconds) else 0.0
        return hits.filter { hit ->
            documentUrl(hit.isrc) != null &&
                ExtraLyricsSupport.coreOf(hit.title) == wantedCore &&
                ExtraLyricsSupport.versionOf(hit.title) == wantedVersion &&
                (wantedArtists.isEmpty() || ExtraLyricsSupport.artistsOf(hit.artist.orEmpty()).any { it in wantedArtists }) &&
                distance(hit) <= MAX_DURATION_DIFF_SECONDS
        }.minByOrNull { distance(it) }
    }

    private companion object {
        const val BASE_URL = "https://lrc.red/"
        const val SEARCH_URL = "https://lrc.red/search.json"
        const val IDENTIFY_TIMEOUT_MS = 2_500L
        const val MAX_DURATION_DIFF_SECONDS = 3.0
        val ISRC = Regex("""^[A-Z]{2}[A-Z0-9]{3}\d{7}$""")
    }
}
