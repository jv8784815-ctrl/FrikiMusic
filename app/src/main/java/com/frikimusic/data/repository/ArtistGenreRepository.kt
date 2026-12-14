/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtistGenreRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun genresFor(names: List<String>): Map<String, String?> = coroutineScope {
        names.distinct()
            .map { name -> async(Dispatchers.IO) { name to genreFor(name) } }
            .awaitAll()
            .toMap()
    }

    private suspend fun genreFor(name: String): String? = withContext(Dispatchers.IO) {
        val key = name.trim().lowercase()
        if (key.isBlank()) return@withContext null
        if (preferences.contains(key)) {
            return@withContext preferences.getString(key, null)?.takeIf { it.isNotEmpty() }
        }
        val resolved = runCatching { resolveOnline(name) }
        if (resolved.isSuccess) {
            preferences.edit().putString(key, resolved.getOrNull().orEmpty()).apply()
        }
        resolved.getOrNull()
    }

    private fun resolveOnline(name: String): String? {
        for (language in LANGUAGES) {
            val titles = searchTitles(language, name)
                .filter { titleMatches(it, name) }
                .take(2)
            for (title in titles) {
                val text = fetchText(language, title) ?: continue
                classify(text)?.let { return it }
            }
        }
        return null
    }

    private fun searchTitles(language: String, name: String): List<String> {
        val query = URLEncoder.encode("$name musician", Charsets.UTF_8.name())
        val url = "https://$language.wikipedia.org/w/api.php?action=query&list=search&srlimit=4&format=json&srsearch=$query"
        client.newCall(request(url)).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("search ${response.code}")
            val json = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            return json.getAsJsonObject("query")?.getAsJsonArray("search")
                ?.mapNotNull { it.asJsonObject.get("title")?.asString }
                .orEmpty()
        }
    }

    private fun fetchText(language: String, title: String): String? {
        val encoded = URLEncoder.encode(title.replace(' ', '_'), Charsets.UTF_8.name())
        val url = "https://$language.wikipedia.org/api/rest_v1/page/summary/$encoded"
        client.newCall(request(url)).execute().use { response ->
            if (!response.isSuccessful) return null
            val json = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            if (json.get("type")?.asString == "disambiguation") return null
            val description = json.get("description")?.asString.orEmpty()
            val extract = json.get("extract")?.asString.orEmpty().take(260)
            return "$description. $extract"
        }
    }

    private fun request(url: String): Request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("User-Agent", "FrikiMusic/1.0 (artist genre)")
        .build()

    private fun String.plain(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9 ]"), "")
            .trim()

    private fun titleMatches(title: String, name: String): Boolean {
        val candidate = title.plain().substringBefore(" (").trim()
        val query = name.plain()
        if (candidate.isBlank() || query.isBlank()) return false
        return candidate == query || candidate.contains(query) || query.contains(candidate)
    }

    private fun classify(text: String): String? {
        val lower = text.lowercase()
        return RULES.firstOrNull { rule -> rule.patterns.any { it.containsMatchIn(lower) } }?.genre
    }

    private class Rule(val genre: String, words: List<String>) {
        val patterns: List<Regex> = words.map {
            Regex("(?<![a-zñáéíóúü])" + Regex.escape(it) + "(?![a-zñáéíóúü])")
        }
    }

    private companion object {
        const val PREFS_NAME = "artist_genres"
        val LANGUAGES = listOf("en", "es")

        val RULES = listOf(
            Rule("Reggaetón", listOf("reggaeton", "reguetón", "reggaetón", "reguetonero", "reggaeton singer")),
            Rule("Trap", listOf("trap", "trapero", "trapera", "trap latino")),
            Rule("Rap", listOf("rapper", "rappers", "rapero", "rapera", "rap", "hip hop", "hip-hop", "mc")),
            Rule("R&B", listOf("r&b", "rhythm and blues", "contemporary r&b", "neo soul")),
            Rule("Metal", listOf("heavy metal", "metal", "metalcore", "death metal", "nu metal")),
            Rule("Rock", listOf("rock", "punk", "grunge", "hardcore", "post-punk", "rock and roll")),
            Rule("K-pop", listOf("k-pop", "kpop")),
            Rule("Electrónica", listOf("electronic", "electrónica", "electrónico", "edm", "house", "techno", "dj", "disc jockey", "dubstep", "trance")),
            Rule("Regional mexicano", listOf("regional mexican", "regional mexicano", "música regional mexicana", "corrido", "corridos", "norteño", "mariachi", "banda sinaloense")),
            Rule("Salsa y tropical", listOf("salsa", "cumbia", "bachata", "merengue", "vallenato", "tropical")),
            Rule("Reggae", listOf("reggae", "dancehall", "ska")),
            Rule("Indie", listOf("indie", "alternative", "alternativo", "alternativa")),
            Rule("Folk y country", listOf("country", "folk", "folclore", "folklórico", "bluegrass")),
            Rule("Jazz y blues", listOf("jazz", "blues", "swing")),
            Rule("Clásica", listOf("classical", "clásica", "clásico", "opera", "ópera", "orquesta sinfónica")),
            Rule("Pop", listOf("pop", "teen pop", "synth-pop", "synthpop", "latin pop", "pop latino", "baladista", "balada")),
        )
    }
}
