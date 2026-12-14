/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import android.util.Log
import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.LrcParser
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.abs
import kotlin.math.min

private val KuGouParenRegex = "\\(.*\\)".toRegex()
private val KuGouFullParenRegex = "（.*）".toRegex()
private val KuGouCornerRegex = "「.*」".toRegex()
private val KuGouWhiteCornerRegex = "『.*』".toRegex()
private val KuGouAngleRegex = "<.*>".toRegex()
private val KuGouDoubleAngleRegex = "《.*》".toRegex()
private val KuGouSingleAngleRegex = "〈.*〉".toRegex()
private val KuGouFullAngleRegex = "＜.*＞".toRegex()

@Singleton
class KuGouProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.KUGOU

    companion object {
        const val TAG = "Frikimusic"
        const val DURATION_TOLERANCE = 8
        const val HEAD_CUT_LIMIT = 30
    }

    private val api: KuGouApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://lyrics.kugou.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(KuGouApi::class.java)
    }

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?
    ): Result<LyricsResult> = runCatching {
        val keyword = generateKeyword(title, artist)
        val query = "${keyword.title} - ${keyword.artist}"

        val searchResp = api.searchSongs(keyword = query)
        if (!searchResp.isSuccessful) throw IllegalStateException("KuGou search failed")

        val songs = searchResp.body()?.data?.info ?: emptyList()

        for (song in songs) {
            if (durationSeconds > 0 && abs(song.duration - durationSeconds) > DURATION_TOLERANCE) continue

            val hashResp = api.searchLyricsByHash(hash = song.hash)
            if (hashResp.isSuccessful) {
                val candidate = hashResp.body()?.candidates?.firstOrNull()
                if (candidate != null) {
                    val result = downloadAndParse(candidate.id, candidate.accessKey)
                    if (isValidForTitle(title, result)) return@runCatching result
                }
            }
        }

        val durMs = if (durationSeconds > 0) durationSeconds * 1000L else null
        val lyricResp = api.searchLyricsByKeyword(keyword = query, duration = durMs)
        if (lyricResp.isSuccessful) {
            val candidate = lyricResp.body()?.candidates?.firstOrNull()
            if (candidate != null) {
                val result = downloadAndParse(candidate.id, candidate.accessKey)
                if (isValidForTitle(title, result)) return@runCatching result
            }
        }

        throw IllegalStateException("KuGou: no valid lyrics found")
    }

    @OptIn(ExperimentalEncodingApi::class)
    private suspend fun downloadAndParse(id: Long, accessKey: String): LyricsResult {
        val download = api.downloadLyrics(id = id, accessKey = accessKey)
        if (!download.isSuccessful) throw IllegalStateException("KuGou download failed")

        val base64 = download.body()?.content ?: throw IllegalStateException("Empty content")
        val bytes = Base64.Default.decode(base64)
        val lrcText = bytes.decodeToString().normalize()

        val synced = LrcParser.parse(lrcText).takeIf { it.isNotEmpty() }
        return LyricsResult(
            plainLyrics = if (synced == null) lrcText else null,
            syncedLyrics = synced,
            instrumental = false,
            source = name
        )
    }

    private fun isValidForTitle(originalTitle: String, result: LyricsResult): Boolean {

        val hasCjkTitle = originalTitle.any { it.code in 0x4E00..0x9FFF || it.code in 0xAC00..0xD7AF }
        if (hasCjkTitle) return true

        val text = result.plainLyrics ?: result.syncedLyrics?.joinToString("\n") { it.text } ?: return false
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false

        val cjkCount = letters.count { it.code in 0x4E00..0x9FFF || it.code in 0xAC00..0xD7AF }
        val cjkRatio = cjkCount.toFloat() / letters.length.toFloat()

        return cjkRatio < 0.50f
    }

    private fun generateKeyword(title: String, artist: String): Keyword {
        return Keyword(normalizeTitle(title), normalizeArtist(artist))
    }

    private fun normalizeTitle(title: String) =
        title
            .replace(KuGouParenRegex, "")
            .replace(KuGouFullParenRegex, "")
            .replace(KuGouCornerRegex, "")
            .replace(KuGouWhiteCornerRegex, "")
            .replace(KuGouAngleRegex, "")
            .replace(KuGouDoubleAngleRegex, "")
            .replace(KuGouSingleAngleRegex, "")
            .replace(KuGouFullAngleRegex, "")
            .trim()

    private fun normalizeArtist(artist: String) =
        artist
            .replace(", ", "、")
            .replace(" & ", "、")
            .replace(".", "")
            .replace("和", "、")
            .replace(KuGouParenRegex, "")
            .replace(KuGouFullParenRegex, "")
            .trim()

    @Suppress("RegExpRedundantEscape")
    private fun String.normalize(): String =
        replace("&apos;", "'")
            .lines()
            .filter { line -> line.matches(ACCEPTED_REGEX) }
            .let { lines ->
                var headCutLine = 0
                for (i in min(HEAD_CUT_LIMIT, lines.lastIndex) downTo 0) {
                    if (lines[i].matches(BANNED_REGEX)) {
                        headCutLine = i + 1
                        break
                    }
                }
                val filteredLines = lines.drop(headCutLine)

                var tailCutLine = 0
                for (i in min(lines.size - HEAD_CUT_LIMIT, lines.lastIndex) downTo 0) {
                    if (lines[lines.lastIndex - i].matches(BANNED_REGEX)) {
                        tailCutLine = i + 1
                        break
                    }
                }
                filteredLines.dropLast(tailCutLine).joinToString("\n")
            }

    private val ACCEPTED_REGEX = "\\[(\\d\\d):(\\d\\d)\\.(\\d{2,3})\\].*".toRegex()
    private val BANNED_REGEX = ".+].+[:：].+".toRegex()

    data class Keyword(val title: String, val artist: String)
}
