/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.LrcParser
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MegalobizProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.MEGALOBIZ

    private data class Hit(val href: String, val title: String)

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = runCatching {
        require(title.isNotBlank() && artist.isNotBlank()) { "Faltan título o artista" }
        val searchTitle = ExtraLyricsSupport.searchTitle(title)
        val searchArtist = ExtraLyricsSupport.searchArtist(artist)
        val searchUrl = ExtraLyricsSupport.url(
            SEARCH_URL,
            "qry" to "$searchArtist $searchTitle",
            "searchButton.x" to 0,
            "searchButton.y" to 0,
        )
        val html = ExtraLyricsSupport.get(searchUrl, browser = true) ?: error("Megalobiz no respondió")
        val wanted = ExtraLyricsSupport.coreOf(searchTitle)
        val candidates = hitPattern.findAll(html)
            .map { Hit(it.groupValues[1], decodeHtml(it.groupValues[2]).trim()) }
            .filter { wanted.isNotEmpty() && ExtraLyricsSupport.norm(it.title).contains(wanted) }
            .distinctBy { it.href }
            .take(MAX_PAGES)
            .toList()
        for (hit in candidates) {
            val page = ExtraLyricsSupport.get("https://www.megalobiz.com${hit.href}", browser = true) ?: continue
            val raw = lyricsPattern.find(page)?.groupValues?.get(1) ?: continue
            val lines = LrcParser.parse(decodeHtml(raw))
            if (lines.none { it.text.isNotBlank() }) continue
            val lastSeconds = lines.last().timeMs / 1000
            if (durationSeconds > 0 && lastSeconds > durationSeconds + MAX_OVERRUN_SECONDS) continue
            return@runCatching LyricsResult(plainLyrics = null, syncedLyrics = lines, instrumental = false, source = name)
        }
        error("Megalobiz no tiene esta canción")
    }

    private fun decodeHtml(value: String): String = value
        .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace(Regex("&#0?39;|&apos;"), "'")
        .replace("&nbsp;", " ")

    private companion object {
        const val SEARCH_URL = "https://www.megalobiz.com/search/all"
        const val MAX_PAGES = 3
        const val MAX_OVERRUN_SECONDS = 15
        val hitPattern = Regex("""<a[^>]+href="(/lrc/maker/[^"]+)"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val lyricsPattern = Regex("""<span[^>]+id="lrc_\d+_lyrics"[^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
    }
}
