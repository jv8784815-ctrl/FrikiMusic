/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.Tally
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.Normalizer
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SongYearRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("song_years", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun yearsFor(songs: List<Tally>): Map<String, Int> = withContext(Dispatchers.IO) {
        coroutineScope {
            songs.filterNot { it.id.startsWith("demo_") }.map { s ->
                async<Pair<String, Int>?> {
                    val cached = prefs.getInt(s.id, 0)
                    if (cached > 0) return@async s.id to cached
                    val year = runCatching { lookup(s.title, s.artist) }.getOrNull()
                    if (year != null) prefs.edit().putInt(s.id, year).apply()
                    year?.let { s.id to it }
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    private fun lookup(title: String, artist: String): Int? {
        val cleanTitle = title
            .replace(Regex("[\\(\\[].*?[\\)\\]]"), " ")
            .replace(Regex("\\s+-\\s+.*$"), "")
            .trim()
        val mainArtist = artist.split(",", "&", " feat", " ft.", ";").first().trim()
        if (cleanTitle.isBlank()) return null
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", "$mainArtist $cleanTitle")
            .addQueryParameter("media", "music")
            .addQueryParameter("entity", "song")
            .addQueryParameter("limit", "10")
            .build()
        val request = Request.Builder().url(url).header("User-Agent", "FrikiMusic/1.0 (https://frikimusic.org)").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("itunes ${response.code}")
            val results = JsonParser.parseString(response.body?.string().orEmpty())
                .asJsonObject.getAsJsonArray("results") ?: return null
            val wantedTitle = cleanTitle.plain()
            val wantedArtist = mainArtist.plain()
            val thisYear = LocalDate.now().year
            return results.map { it.asJsonObject }
                .filter { r ->
                    val t = r.get("trackName")?.asString.orEmpty().plain()
                    val a = r.get("artistName")?.asString.orEmpty().plain()
                    t.isNotEmpty() && (t == wantedTitle || t.startsWith(wantedTitle)) &&
                        a.isNotEmpty() && (a.contains(wantedArtist) || wantedArtist.contains(a))
                }
                .mapNotNull { r -> r.get("releaseDate")?.asString?.take(4)?.toIntOrNull() }
                .filter { it in 1950..thisYear }
                .minOrNull()
        }
    }

    private fun String.plain(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]"), "")
}
