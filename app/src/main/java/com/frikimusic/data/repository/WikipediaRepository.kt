/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import com.frikimusic.data.model.ArtistBiography
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val WikiDiacriticsRegex = Regex("\\p{M}+")
private val WikiNonAlnumRegex = Regex("[^a-z0-9 ]")
private val WikiWhitespaceRegex = Regex("\\s+")

@Singleton
class WikipediaRepository @Inject constructor() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private data class ResolvedPage(val extract: String, val imageUrl: String?, val sourceUrl: String?)

     
     
    private val cache = object : LinkedHashMap<String, ResolvedPage?>(PROFILE_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, ResolvedPage?>): Boolean =
            size > PROFILE_CACHE_ENTRIES
    }
    private val cacheMutex = Mutex()

    private val musicKeywords = listOf(
        "cantante", "música", "músico", "musical", "banda musical", "grupo musical",
        "rapero", "rap ", "hip hop", "hip-hop", "cantautor", "cantautora",
        "dj ", "productor musical", "productora musical", "artista musical",
        "álbum", "sencillo musical", "trapero", "reguetonero", "compositor", "compositora",
        "singer", "musician", "rapper", "songwriter", "record producer", "music group",
        "hip hop artist", "hip-hop artist", "band ", "recording artist",
    )

    private fun isAboutMusician(extract: String): Boolean {
        val normalized = extract.lowercase()
        return musicKeywords.any { normalized.contains(it) }
    }

    private val nonPersonKeywords = listOf(
        "canción", "canción de", "sencillo", "sencillo de", "álbum de", "ep de",
        "mixtape", "extended play", "colaboración musical", "sesión musical",
        "videoclip", "video musical", "session by", "song by", "single by",
        "album by", "ep by", "music video", "music session",
    )

    private fun isAboutMusicianPerson(page: JsonObject, extract: String): Boolean {
        val description = page.get("description")?.asString?.lowercase().orEmpty()
        if (nonPersonKeywords.any { description.contains(it) }) return false
        if (description.isNotBlank()) {
            return musicKeywords.any { description.contains(it) }
        }
        val leadingPhrase = extract.lowercase().substringBefore('.').take(160)
        if (nonPersonKeywords.any { leadingPhrase.contains(it) }) return false
        return isAboutMusician(extract)
    }

    private fun String.normalizeName(): String =
        java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
            .replace(WikiDiacriticsRegex, "")
            .lowercase()
            .replace(WikiNonAlnumRegex, "")
            .replace(WikiWhitespaceRegex, " ")
            .trim()

    private fun candidateTitleMatches(candidateTitle: String, queriedName: String): Boolean {
        val candidate = candidateTitle.normalizeName()
        val query = queriedName.normalizeName()
        if (candidate.isBlank() || query.isBlank()) return false
        return candidate == query || candidate.contains(query) || query.contains(candidate)
    }

    private suspend fun fetchSummary(language: String, title: String): JsonObject? = runCatching {
        val encoded = URLEncoder.encode(title.replace(' ', '_'), Charsets.UTF_8.name())
        val url = "https://$language.wikipedia.org/api/rest_v1/page/summary/$encoded"
        client.newCall(
            Request.Builder().url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "FrikiMusic/1.0 (artist profile)")
                .build(),
        ).execute().use { response ->
            if (!response.isSuccessful) return@use null
            JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
        }
    }.getOrNull()

    private suspend fun searchCandidates(language: String, name: String): List<String> = runCatching {
        val query = URLEncoder.encode("intitle:\"$name\"", Charsets.UTF_8.name())
        val url = "https://$language.wikipedia.org/w/api.php?action=query&list=search&srlimit=4&format=json&srsearch=$query"
        client.newCall(
            Request.Builder().url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "FrikiMusic/1.0 (artist search)")
                .build(),
        ).execute().use { response ->
            if (!response.isSuccessful) return@use emptyList()
            val json = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            json.getAsJsonObject("query")?.getAsJsonArray("search")
                ?.mapNotNull { it.asJsonObject.get("title")?.asString }
                .orEmpty()
        }
    }.getOrNull().orEmpty()

    private fun JsonObject.toResolvedPage(): ResolvedPage? {
        if (get("type")?.asString == "disambiguation") return null
        val extract = get("extract")?.asString?.trim().orEmpty()
        if (extract.length < 48 || !isAboutMusicianPerson(this, extract)) return null
        val source = getAsJsonObject("content_urls")?.getAsJsonObject("desktop")?.get("page")?.asString
        val image = getAsJsonObject("originalimage")?.get("source")?.asString
            ?: getAsJsonObject("thumbnail")?.get("source")?.asString
        return ResolvedPage(extract, image, source)
    }

    private suspend fun resolve(name: String): ResolvedPage? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        cacheMutex.withLock { if (cache.containsKey(trimmed)) return cache[trimmed] }

        val resolved = withContext(Dispatchers.IO) {
            for (language in listOf("es", "en")) {

                fetchSummary(language, trimmed)?.let { summary ->
                    val resolvedTitle = summary.get("title")?.asString ?: trimmed
                    if (candidateTitleMatches(resolvedTitle, trimmed)) {
                        summary.toResolvedPage()?.let { return@withContext it }
                    }
                }

                for (candidate in searchCandidates(language, trimmed)) {
                    val summary = fetchSummary(language, candidate) ?: continue
                    val resolvedTitle = summary.get("title")?.asString ?: candidate
                    if (!candidateTitleMatches(resolvedTitle, trimmed)) continue
                    summary.toResolvedPage()?.let { return@withContext it }
                }
            }
            null
        }

        cacheMutex.withLock { cache[trimmed] = resolved }
        return resolved
    }

    suspend fun artistBiography(name: String): ArtistBiography? {
        val page = resolve(name) ?: return null
        val source = page.sourceUrl ?: return null
        return ArtistBiography(page.extract, page.imageUrl, source)
    }

    suspend fun artistImage(name: String): String? = resolve(name)?.imageUrl

    private companion object {
        const val PROFILE_CACHE_ENTRIES = 128
    }
}
