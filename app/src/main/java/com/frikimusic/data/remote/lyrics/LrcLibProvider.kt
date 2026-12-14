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
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class LrcLibProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.LRCLIB

    companion object {
        const val TAG = "Frikimusic"
        private const val API_BASE = "https://lrclib.net/api"
        private const val STRICT_TOLERANCE_S = 3.0
        private const val LOOSE_TOLERANCE_S = 10.0
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "FrikiMusic/1.0")
                .build()
            chain.proceed(request)
        }
        .build()

    private val gson = Gson()

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?
    ): Result<LyricsResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(title.isNotBlank() && artist.isNotBlank()) { "LRCLIB: faltan título o artista" }

            val cleanTitle = sanitizeTitle(title).ifBlank { title.trim() }
            val cleanArtist = sanitizeArtist(artist).ifBlank { artist.trim() }

            val match = fetchExact(cleanTitle, cleanArtist, null, durationSeconds)
                ?: fetchExact(title.trim(), artist.trim(), album, durationSeconds)
                ?: searchByQuery(cleanTitle, cleanArtist, durationSeconds)
                ?: searchByFields(cleanTitle, cleanArtist, durationSeconds)
                ?: throw IllegalStateException("LRCLIB: no lyrics found")

            val synced = match.syncedLyrics
                ?.takeIf { it.isNotBlank() }
                ?.let { LrcParser.parse(it) }
                ?.takeIf { it.isNotEmpty() }
            val plain = match.plainLyrics?.takeIf { it.isNotBlank() }

            if (synced == null && plain == null) {
                throw IllegalStateException("LRCLIB: empty lyrics")
            }

            LyricsResult(
                plainLyrics = if (synced == null) plain else null,
                syncedLyrics = synced,
                instrumental = false,
                source = name
            )
        }
    }

    private fun fetchExact(
        title: String,
        artist: String,
        album: String?,
        durationSeconds: Int,
    ): LrcLibResult? {
        val url = "$API_BASE/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .apply {
                album?.takeIf { it.isNotBlank() }?.let { addQueryParameter("album_name", it) }
                durationSeconds.takeIf { it > 0 }?.let { addQueryParameter("duration", it.toString()) }
            }
            .build()
            .toString()

        Log.d(TAG, "LRCLIB get: $url")

        val body = requestBody(url) ?: return null
        val result = runCatching { gson.fromJson(body, LrcLibResult::class.java) }.getOrNull() ?: return null
        return result.takeIf { it.isUsable() && fitsDuration(it, durationSeconds) }
    }

    private fun searchByQuery(title: String, artist: String, durationSeconds: Int): LrcLibResult? {
        val url = "$API_BASE/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "$artist $title".trim())
            .build()
            .toString()
        Log.d(TAG, "LRCLIB search q: $url")
        return pickBest(parseList(requestBody(url)), durationSeconds)
    }

    private fun searchByFields(title: String, artist: String, durationSeconds: Int): LrcLibResult? {
        val url = "$API_BASE/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .build()
            .toString()
        Log.d(TAG, "LRCLIB search fields: $url")
        return pickBest(parseList(requestBody(url)), durationSeconds)
    }

    private fun requestBody(url: String): String? = runCatching {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun parseList(body: String?): List<LrcLibResult> {
        if (body.isNullOrBlank()) return emptyList()
        return runCatching { gson.fromJson(body, Array<LrcLibResult>::class.java)?.toList() }
            .getOrNull()
            .orEmpty()
            .filterNotNull()
    }

    private fun pickBest(results: List<LrcLibResult>, durationSeconds: Int): LrcLibResult? {
        val usable = results.filter { it.isUsable() }
        if (usable.isEmpty()) return null

        if (durationSeconds <= 0) {
            return usable.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: usable.first()
        }

        fun diff(result: LrcLibResult) = abs((result.duration ?: Double.MAX_VALUE) - durationSeconds)
        for (tolerance in listOf(STRICT_TOLERANCE_S, LOOSE_TOLERANCE_S)) {
            val close = usable.filter { diff(it) <= tolerance }
            if (close.isNotEmpty()) {
                return close.sortedWith(
                    compareByDescending<LrcLibResult> { !it.syncedLyrics.isNullOrBlank() }.thenBy { diff(it) },
                ).first()
            }
        }
        return null
    }

    private fun fitsDuration(result: LrcLibResult, durationSeconds: Int): Boolean {
        val duration = result.duration ?: return true
        return durationSeconds <= 0 || abs(duration - durationSeconds) <= LOOSE_TOLERANCE_S
    }

    private fun sanitizeTitle(value: String): String = value
        .replace(Regex("\\[[^]]*]|\\([^)]*\\)"), " ")
        .replace(Regex("official\\s*(music)?\\s*video|official\\s*audio|lyrics|hd|4k|remastered|visualizer|video\\s*clip", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\b(feat?\\.?|ft\\.?)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun sanitizeArtist(value: String): String = value
        .replace(Regex("\\[[^]]*]|\\([^)]*\\)"), " ")
        .replace(Regex("-\\s*topic|vevo|records|official", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private data class LrcLibResult(
        @SerializedName("syncedLyrics") val syncedLyrics: String? = null,
        @SerializedName("plainLyrics") val plainLyrics: String? = null,
        @SerializedName("instrumental") val instrumental: Boolean = false,
        @SerializedName("duration") val duration: Double? = null
    ) {
        fun isUsable(): Boolean =
            !instrumental && (!syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank())
    }
}
