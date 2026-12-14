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
import retrofit2.converter.scalars.ScalarsConverterFactory
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class PaxsenixProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.PAXSENIX
    override val name = "Paxsenix"

    companion object {
        const val TAG = "Frikimusic"
        const val DURATION_TOLERANCE_MS = 10000L
        const val MIN_TITLE_SIMILARITY = 0.6
    }

    private val api: PaxsenixApi by lazy {
        Retrofit.Builder()
            .baseUrl(PaxsenixApi.BASE_URL)
            .addConverterFactory(ScalarsConverterFactory.create())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PaxsenixApi::class.java)
    }

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?
    ): Result<LyricsResult> {
        return runCatching {
            val query = "$title $artist"
            val durationMs = if (durationSeconds > 0) durationSeconds * 1000L else 0L

            trySpotify(query, title, artist, durationMs)?.let { return@runCatching it }
            tryMusixmatch(query, title, artist, durationSeconds)?.let { return@runCatching it }
            tryYouTube(query, title, artist, durationMs)?.let { return@runCatching it }
            tryNetEase(query, title, artist, durationMs)?.let { return@runCatching it }

            throw IllegalStateException("Paxsenix: no lyrics found")
        }
    }

    private suspend fun trySpotify(
        query: String,
        originalTitle: String,
        originalArtist: String,
        durationMs: Long
    ): LyricsResult? {
        return try {
            val search = api.searchSpotify(query)
            if (!search.isSuccessful) return null
            val items = search.body() ?: return null

            val best = if (durationMs > 0) {
                items.minByOrNull { abs(it.durationMs - durationMs) }
                    ?.takeIf { abs(it.durationMs - durationMs) < DURATION_TOLERANCE_MS }
            } else items.firstOrNull()

            if (best == null) return null

            val trackName = best.name ?: best.title ?: ""
            val titleSim = calculateStringSimilarity(originalTitle, trackName)
            if (titleSim < MIN_TITLE_SIMILARITY) {
                Log.d(TAG, "Paxsenix Spotify: título muy diferente ($trackName, sim=$titleSim)")
                return null
            }

            val resp = api.getSpotifyLyrics(best.realId)
            if (!resp.isSuccessful) return null

            val text = extractLyricsFromString(resp.body()) ?: return null
            val synced = LrcParser.parse(text).takeIf { it.isNotEmpty() }
            LyricsResult(
                plainLyrics = if (synced == null) text else null,
                syncedLyrics = synced,
                instrumental = false,
                source = "$name (Spotify)"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Paxsenix Spotify error", e)
            null
        }
    }

    private suspend fun tryMusixmatch(
        query: String,
        title: String,
        artist: String,
        duration: Int
    ): LyricsResult? {
        return try {
            val wordResp = api.getMusixmatchLyrics(query, title, artist, duration.toString())
            val text = if (wordResp.isSuccessful) extractLyricsFromString(wordResp.body()) else null

            val finalText = text ?: run {
                val defResp = api.getMusixmatchLyricsDefault(query, title, artist, duration.toString())
                if (defResp.isSuccessful) extractLyricsFromString(defResp.body()) else null
            }

            finalText?.let {
                val synced = LrcParser.parse(it).takeIf { l -> l.isNotEmpty() }
                LyricsResult(
                    plainLyrics = if (synced == null) it else null,
                    syncedLyrics = synced,
                    instrumental = false,
                    source = "$name (Musixmatch)"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Paxsenix Musixmatch error", e)
            null
        }
    }

    private suspend fun tryYouTube(
        query: String,
        originalTitle: String,
        originalArtist: String,
        durationMs: Long
    ): LyricsResult? {
        return try {
            val search = api.searchYouTube(query)
            if (!search.isSuccessful) return null
            val items = search.body() ?: return null

            val best = if (durationMs > 0) {
                items.minByOrNull { abs(it.durationMs - durationMs) }
                    ?.takeIf { abs(it.durationMs - durationMs) < DURATION_TOLERANCE_MS }
            } else items.firstOrNull()

            if (best == null) return null

            val trackName = best.name ?: best.title ?: ""
            val titleSim = calculateStringSimilarity(originalTitle, trackName)
            if (titleSim < MIN_TITLE_SIMILARITY) {
                Log.d(TAG, "Paxsenix YouTube: título muy diferente ($trackName, sim=$titleSim)")
                return null
            }

            val resp = api.getYouTubeLyrics(best.realId)
            if (!resp.isSuccessful) return null

            val text = extractLyricsFromString(resp.body()) ?: return null
            val synced = LrcParser.parse(text).takeIf { it.isNotEmpty() }
            LyricsResult(
                plainLyrics = if (synced == null) text else null,
                syncedLyrics = synced,
                instrumental = false,
                source = "$name (YouTube)"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Paxsenix YouTube error", e)
            null
        }
    }

    private suspend fun tryNetEase(
        query: String,
        originalTitle: String,
        originalArtist: String,
        durationMs: Long
    ): LyricsResult? {
        return try {
            val search = api.searchNetease(query)
            if (!search.isSuccessful) return null
            val songs = search.body()?.result?.songs ?: return null

            val best = if (durationMs > 0) {
                songs.minByOrNull { abs(it.duration - durationMs) }
                    ?.takeIf { abs(it.duration - durationMs) < DURATION_TOLERANCE_MS }
            } else songs.firstOrNull()

            if (best == null) return null

            val titleSim = calculateStringSimilarity(originalTitle, best.name)
            if (titleSim < MIN_TITLE_SIMILARITY) {
                Log.d(TAG, "Paxsenix NetEase: título muy diferente (${best.name}, sim=$titleSim)")
                return null
            }

            val lyricsResp = api.getNeteaseLyrics(best.id)
            if (!lyricsResp.isSuccessful) return null

            val body = lyricsResp.body() ?: return null
            val klyric = body.getAsJsonObject("klyric")?.get("lyric")?.asString
            val lrc = body.getAsJsonObject("lrc")?.get("lyric")?.asString
            val text = klyric?.takeIf { it.isNotBlank() } ?: lrc?.takeIf { it.isNotBlank() } ?: return null

            val synced = LrcParser.parse(text).takeIf { it.isNotEmpty() }
            LyricsResult(
                plainLyrics = if (synced == null) text else null,
                syncedLyrics = synced,
                instrumental = false,
                source = "$name (NetEase)"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Paxsenix NetEase error", e)
            null
        }
    }

    private fun extractLyricsFromString(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return try {
                val obj = com.google.gson.JsonParser.parseString(trimmed)
                when {
                    obj.isJsonObject -> {
                        val o = obj.asJsonObject
                        listOf("lyrics", "content", "text", "plainLyrics", "syncedLyrics", "lrc")
                            .firstNotNullOfOrNull { key ->
                                o.get(key)?.takeIf { !it.isJsonNull }?.asString
                            }
                    }
                    obj.isJsonPrimitive -> obj.asString
                    else -> trimmed
                }
            } catch (_: Exception) { trimmed }
        }
        return trimmed
    }

    private fun calculateStringSimilarity(str1: String, str2: String): Double {
        val s1 = str1.trim().lowercase()
        val s2 = str2.trim().lowercase()
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0
        return when {
            s1.contains(s2) || s2.contains(s1) -> 0.8
            else -> {
                val maxLength = maxOf(s1.length, s2.length)
                val distance = levenshteinDistance(s1, s2)
                1.0 - (distance.toDouble() / maxLength)
            }
        }
    }

    private fun levenshteinDistance(str1: String, str2: String): Int {
        val len1 = str1.length
        val len2 = str2.length
        val matrix = Array(len1 + 1) { IntArray(len2 + 1) }
        for (i in 0..len1) matrix[i][0] = i
        for (j in 0..len2) matrix[0][j] = j
        for (i in 1..len1) {
            for (j in 1..len2) {
                val cost = if (str1[i - 1] == str2[j - 1]) 0 else 1
                matrix[i][j] = minOf(
                    matrix[i - 1][j] + 1,
                    matrix[i][j - 1] + 1,
                    matrix[i - 1][j - 1] + cost,
                )
            }
        }
        return matrix[len1][len2]
    }
}
