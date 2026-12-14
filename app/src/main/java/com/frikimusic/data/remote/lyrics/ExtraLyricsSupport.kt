/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.LrcParser
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit

internal data class BiniHit(val isrc: String?, val lyricsUrl: String?)

internal object ExtraLyricsSupport {
    private const val MAX_BODY_BYTES = 3_000_000L
    private const val BROWSER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private const val BINI_URL = "https://lyrics-api.binimum.org/"
    private const val BINI_CACHE_SIZE = 32
    private const val BINI_CACHE_TTL_MS = 5 * 60 * 1000L

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    private val artistSeparator = Regex(
        """\s*(?:,|&|;|/|\s+and\s+|\s+x\s+|\s+with\s+|\s+feat\.?\s+|\s+ft\.?\s+)\s*""",
        RegexOption.IGNORE_CASE,
    )
    private val bracketed = Regex("""[(\[][^)\]]*[)\]]""")
    private val nonAlphanumeric = Regex("""[^\p{L}\p{N}]""")
    private val diacritics = Regex("""\p{Mn}+""")
    private val spaces = Regex("""\s+""")
    private val creditPatterns = listOf(
        Regex("""\s*[(\[]\s*(feat|ft|featuring|with)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\s+(feat|ft|featuring)\.?\s+.*$""", RegexOption.IGNORE_CASE),
        Regex(
            """\s*[(\[]\s*(official\s*)?(music\s*)?(video|audio|visuali[sz]er|lyrics?\s*video|lyrics?|m/?v|hd|hq|4k|full\s*song)\s*[)\]]""",
            RegexOption.IGNORE_CASE,
        ),
        Regex("""\s*[(\[]\s*official\s*[)\]]""", RegexOption.IGNORE_CASE),
    )
    private val versionWords = setOf(
        "live", "remix", "remixed", "mix", "acoustic", "unplugged", "instrumental", "karaoke", "cappella",
        "acapella", "demo", "edit", "version", "cover", "sped", "slowed", "reverb", "nightcore", "lofi",
        "orchestral", "extended",
    )
    private val ttmlRoot = Regex("""<tt(?:\s|>)""", RegexOption.IGNORE_CASE)
    private val plainError = Regex("""\b(?:lyrics? (?:not found|unavailable)|error)\b""", RegexOption.IGNORE_CASE)
    private val metadataTag = Regex("""^\[[A-Za-z]+:.*]$""")
    private val bodyKeys = listOf(
        "ttml", "ttmlContent", "lyrics", "lrc", "content", "text", "plainLyrics", "syncedLyrics",
        "line", "lines", "lyric", "data", "result", "response",
    )

    fun url(base: String, vararg params: Pair<String, Any?>): String {
        val builder = base.toHttpUrl().newBuilder()
        params.forEach { (key, value) ->
            val text = value?.toString()
            if (!text.isNullOrBlank()) builder.addQueryParameter(key, text)
        }
        return builder.build().toString()
    }

    suspend fun get(url: String, browser: Boolean = false): String? = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = url.toHttpUrlOrNull()
            if (parsed == null || !parsed.isHttps) return@runCatching null
            val request = Request.Builder()
                .url(parsed)
                .header("Accept", "application/json, text/plain, */*")
                .header("User-Agent", if (browser) BROWSER_AGENT else "FrikiMusic/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) readBounded(response) else null
            }
        }.getOrNull()
    }

    private fun readBounded(response: Response): String? {
        val body = response.body ?: return null
        if (body.contentLength() > MAX_BODY_BYTES) return null
        val source = body.source()
        source.request(MAX_BODY_BYTES + 1)
        if (source.buffer.size > MAX_BODY_BYTES) return null
        return source.buffer.readUtf8()
    }

    fun norm(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(diacritics, "")
        .lowercase(Locale.ROOT)
        .replace(nonAlphanumeric, " ")
        .replace(spaces, " ")
        .trim()

    fun coreOf(title: String): String =
        norm(title.replace(bracketed, " ").substringBefore(" - ")).ifEmpty { norm(title) }

    fun versionOf(title: String): Set<String> {
        val inBrackets = bracketed.findAll(title).joinToString(" ") { it.value }
        val suffix = if (title.contains(" - ")) title.substringAfter(" - ") else ""
        return norm("$inBrackets $suffix").split(' ').filter { it in versionWords }.toSet()
    }

    fun artistsOf(artist: String): Set<String> =
        artist.split(artistSeparator).map(::norm).filter(String::isNotEmpty).toSet()

    fun firstArtist(artist: String): String =
        artist.split(artistSeparator).firstOrNull()?.trim()?.takeIf(String::isNotEmpty) ?: artist

    fun searchTitle(title: String): String {
        var cleaned = title
        creditPatterns.forEach { cleaned = it.replace(cleaned, " ") }
        return cleaned.replace(spaces, " ").trim().trimEnd(',', '-', '–', '—').trim().ifEmpty { title.trim() }
    }

    fun searchArtist(artist: String): String = artist.removeSuffix(" - Topic").trim().ifEmpty { artist.trim() }

    private fun nameVariants(rawTitle: String, rawArtist: String): List<Pair<String, String>> {
        val title = searchTitle(rawTitle)
        val artist = searchArtist(rawArtist)
        return buildList {
            add(title to artist)
            if (rawTitle.trim() != title) add(rawTitle.trim() to artist)
            val first = firstArtist(artist)
            if (first != artist) add(title to first)
        }.distinct()
    }

    private data class BiniCacheEntry(val hit: BiniHit?, val at: Long)

    private val biniCache = object : LinkedHashMap<String, BiniCacheEntry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BiniCacheEntry>?): Boolean =
            size > BINI_CACHE_SIZE
    }

    suspend fun identifyBini(title: String, artist: String, album: String?, durationSeconds: Int): BiniHit? {
        val key = "$title|$artist|${album.orEmpty()}|$durationSeconds"
        val now = System.currentTimeMillis()
        synchronized(biniCache) {
            val cached = biniCache[key]
            if (cached != null && now - cached.at < BINI_CACHE_TTL_MS) return cached.hit
        }
        val hit = coroutineScope {
            nameVariants(title, artist).map { (variantTitle, variantArtist) ->
                async {
                    val url = url(
                        BINI_URL,
                        "track" to variantTitle,
                        "artist" to variantArtist,
                        "album" to album,
                        "duration" to durationSeconds.takeIf { it > 0 },
                    )
                    parseBini(get(url))
                }
            }.awaitAll().firstOrNull { it != null }
        }
        synchronized(biniCache) { biniCache[key] = BiniCacheEntry(hit, System.currentTimeMillis()) }
        return hit
    }

    private fun parseBini(body: String?): BiniHit? {
        if (body.isNullOrBlank()) return null
        return runCatching {
            val first = JsonParser.parseString(body).asJsonObject
                .getAsJsonArray("results")?.firstOrNull()?.asJsonObject
            first?.let { BiniHit(isrc = it.string("isrc"), lyricsUrl = it.string("lyricsUrl")) }
        }.getOrNull()
    }

    suspend fun ttmlResult(url: String, source: String): LyricsResult? {
        val body = get(url) ?: return null
        val lines = TtmlLyricsParser.parse(body)
        if (lines.none { it.text.isNotBlank() }) return null
        return LyricsResult(plainLyrics = null, syncedLyrics = lines, instrumental = false, source = source)
    }

    fun resultFromBody(raw: String, source: String): LyricsResult? {
        val content = unwrap(raw) ?: return null
        val decoded = if (content.contains("&lt;tt", ignoreCase = true)) unescapeXml(content) else content
        val isTtml = ttmlRoot.containsMatchIn(decoded) || decoded.contains("http://www.w3.org/ns/ttml", ignoreCase = true)
        val lines: List<LyricsLine> = when {
            isTtml -> TtmlLyricsParser.parse(decoded)
            decoded.trimStart().startsWith("<") -> return null
            else -> LrcParser.parse(decoded)
        }
        if (lines.any { it.text.isNotBlank() }) {
            return LyricsResult(plainLyrics = null, syncedLyrics = lines, instrumental = false, source = source)
        }
        if (isTtml || plainError.containsMatchIn(decoded)) return null
        val plain = decoded.lines().map { it.trim() }
            .filter { it.isNotEmpty() && !metadataTag.matches(it) }
            .joinToString("\n")
        if (plain.isBlank()) return null
        return LyricsResult(plainLyrics = plain, syncedLyrics = null, instrumental = false, source = source)
    }

    private fun unwrap(raw: String): String? {
        val value = raw.replace("\uFEFF", "").trim()
        if (value.isEmpty()) return null
        val parsed = if (value.startsWith("{") || value.startsWith("[")) {
            runCatching { JsonParser.parseString(value) }.getOrNull()
        } else {
            null
        }
        return if (parsed != null) extract(parsed, 0)?.trim()?.takeIf(String::isNotEmpty) else value
    }

    private fun extract(element: JsonElement?, depth: Int): String? {
        if (element == null || element.isJsonNull || depth > 6) return null
        if (element.isJsonPrimitive) return element.asString.trim().takeIf(String::isNotEmpty)
        if (element.isJsonArray) {
            return element.asJsonArray.mapNotNull { extract(it, depth + 1) }.joinToString("\n").ifBlank { null }
        }
        val obj = element.asJsonObject
        if (obj.flag("isError") == true || obj.flag("ok") == false || obj.hasError()) return null
        return bodyKeys.firstNotNullOfOrNull { key -> if (obj.has(key)) extract(obj.get(key), depth + 1) else null }
            ?: extract(obj.get("metadata"), depth + 1)
            ?: extract(obj.get("words"), depth + 1)
    }

    private fun JsonObject.flag(key: String): Boolean? {
        val value = get(key) ?: return null
        return if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) value.asBoolean else null
    }

    private fun JsonObject.hasError(): Boolean {
        val value = get("error") ?: return false
        if (value.isJsonNull) return false
        if (value.isJsonPrimitive) {
            val text = value.asString
            return text.isNotBlank() && !text.equals("false", ignoreCase = true)
        }
        return true
    }

    private fun unescapeXml(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    fun JsonObject.string(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
}
