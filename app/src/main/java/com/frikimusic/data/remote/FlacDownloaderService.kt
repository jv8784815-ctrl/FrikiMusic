package com.frikimusic.data.remote

import com.frikimusic.data.model.Song
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class LosslessDownloadSource(
    val url: String,
    val sampleRate: Int,
    val bitDepth: Int,
)

/**
 * Resolves a matching lossless FLAC through superflac.com's public web flow.
 * The site exposes no supported public API (it is a Laravel + HTMX server-rendered
 * app), so this integration follows its current internal endpoints and may need
 * adjustment if they change.
 *
 * Protocol:
 *  1. GET  /                      → session cookies + CSRF token (_token).
 *  2. GET  /search?query=..&source=all&type=track (HX-Request header) → HTML results,
 *     each one a <form class="result-item"> with music_url, provider badge and quality options.
 *  3. POST /downloads?inline=1    → creates a job; the response HTML references /downloads/{jobId}.
 *  4. GET  /downloads/{jobId}?inline=1 (polled every ~2.5 s) → once ready it contains a signed
 *     href="/downloads/{jobId}/file?expires=..&token=..&signature=.." pointing to the audio.
 */
@Singleton
class FlacDownloaderService @Inject constructor() {
    private val siteCookieJar = FlacSiteCookieJar()
    private val client = OkHttpClient.Builder()
        .cookieJar(siteCookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(3, TimeUnit.MINUTES)
        .build()

    private var csrfToken: String? = null
    private var sessionAtMillis: Long = 0L

    suspend fun resolve(song: Song): LosslessDownloadSource = withContext(Dispatchers.IO) {
        establishWebsiteSession()
        val match = findSuperflacMatch(song)
        val qualities = buildList {
            if (match.qualities.any { it.equals(QUALITY_HIRES, ignoreCase = true) }) add(QUALITY_HIRES)
            if (match.qualities.any { it.equals(QUALITY_FLAC, ignoreCase = true) }) add(QUALITY_FLAC)
        }.ifEmpty { listOf(QUALITY_FLAC) }

        var lastFailure: Exception? = null
        for (quality in qualities) {
            try {
                return@withContext queueAndWait(match.musicUrl, quality)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: LosslessSourceHttpException) {
                if (error.statusCode == 403) throw error
                lastFailure = error
            } catch (error: Exception) {
                lastFailure = error
            }
        }
        throw lastFailure ?: IllegalStateException("No se pudo obtener una versión FLAC")
    }

    /** Loads the site first (and keeps its cookies) so the CSRF token can be read. */
    private fun establishWebsiteSession() {
        if (csrfToken != null && System.currentTimeMillis() - sessionAtMillis < SESSION_TTL_MS) return

        val homeHtml = getHtml("$SITE_BASE/", null)
        val token = CSRF_TOKEN_REGEX.find(homeHtml)?.groupValues?.get(1)
        if (token != null) {
            csrfToken = token
            sessionAtMillis = System.currentTimeMillis()
            return
        }

        // The token sometimes only shows up inside the search result forms.
        val warmupHtml = getHtml(
            "$SITE_BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("query", "a")
                .addQueryParameter("source", "all")
                .addQueryParameter("type", "track")
                .build()
                .toString(),
            "$SITE_BASE/",
        )
        val warmupToken = CSRF_TOKEN_REGEX.find(warmupHtml)?.groupValues?.get(1)
            ?: error("superflac.com no entregó el token de sesión")
        csrfToken = warmupToken
        sessionAtMillis = System.currentTimeMillis()
    }

    private fun findSuperflacMatch(song: Song): SuperflacResult {
        val query = listOf(song.artist, song.title).filter(String::isNotBlank).joinToString(" ")
        if (query.isBlank()) error("No hay datos suficientes para buscar la versión lossless")

        val url = "$SITE_BASE/search".toHttpUrl().newBuilder()
            .addQueryParameter("query", query)
            .addQueryParameter("source", "all")
            .addQueryParameter("type", "track")
            .build()
        val html = getHtml(url.toString(), "$SITE_BASE/")

        val candidates = RESULT_FORM_REGEX.findAll(html).mapNotNull { formMatch ->
            parseResultForm(formMatch.value)
        }.filter { it.hasFlac }

        val expectedTitle = normalize(song.title)
        val expectedArtist = normalize(song.artist.split(ARTIST_SEPARATOR).firstOrNull().orEmpty())

        var best: SuperflacResult? = null
        var bestScore = 0
        for (candidate in candidates) {
            var score = when (candidate.provider) {
                "QOBUZ" -> 30
                "DEEZER" -> 24
                "APPLE_MUSIC" -> 22
                "TIDAL" -> 18
                "AMAZON" -> 12
                else -> 0
            }
            if (candidate.qualities.any { it.contains("HIRES", ignoreCase = true) }) score += 6

            val actualTitle = normalize(candidate.title)
            score += when {
                expectedTitle.isBlank() || actualTitle.isBlank() -> 0
                expectedTitle == actualTitle -> 45
                expectedTitle in actualTitle || actualTitle in expectedTitle -> 45
                actualTitle.isNotBlank() && expectedTitle.startsWith(actualTitle) -> 20
                else -> 0
            }

            val haystackArtist = normalize(candidate.subLine)
            if (expectedArtist.isNotBlank() && expectedArtist in haystackArtist) score += 20

            if (song.durationSeconds > 0 && candidate.durationSeconds != null) {
                val difference = kotlin.math.abs(candidate.durationSeconds - song.durationSeconds)
                score += when {
                    difference <= 2 -> 35
                    difference <= 5 -> 20
                    difference <= 10 -> 8
                    else -> -15
                }
            }

            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }

        return best?.takeIf { bestScore >= MIN_MATCH_SCORE }
            ?: error("No se encontró una coincidencia lossless segura para ${song.title}")
    }

    private fun parseResultForm(formHtml: String): SuperflacResult? {
        val musicUrl = hiddenInput(formHtml, "music_url") ?: return null
        val kind = hiddenInput(formHtml, "resource_kind").orEmpty().ifBlank { "track" }
        if (!kind.equals("track", ignoreCase = true)) return null // albums/playlists are paused on the site

        val qualities = QUALITY_OPTION_REGEX.findAll(formHtml)
            .map { it.groupValues[1] }
            .filter { it.isNotBlank() }
            .toList()
        val provider = PROVIDER_BADGE_REGEX.find(formHtml)?.groupValues?.get(1).orEmpty()
        val title = NAME_SPAN_REGEX.find(formHtml)?.groupValues?.get(1)
            ?.let(::decodeHtmlEntities)?.trim().orEmpty()
        val subLine = SUB_SPAN_REGEX.find(formHtml)?.groupValues?.get(1)
            ?.let(::decodeHtmlEntities)?.trim().orEmpty()
        val durationSeconds = SUB_DURATION_REGEX.find(subLine)?.let { match ->
            val minutes = match.groupValues[1].toIntOrNull() ?: return@let null
            val seconds = match.groupValues[2].toIntOrNull() ?: return@let null
            minutes * 60 + seconds
        }

        return SuperflacResult(
            title = title,
            subLine = subLine,
            provider = provider,
            musicUrl = decodeHtmlEntities(musicUrl),
            qualities = qualities,
            durationSeconds = durationSeconds,
        )
    }

    private suspend fun queueAndWait(musicUrl: String, quality: String): LosslessDownloadSource {
        val token = csrfToken ?: error("superflac.com no entregó el token de sesión")
        val jobHtml = postForm(
            "$SITE_BASE/downloads?inline=1",
            mapOf(
                "_token" to token,
                "music_url" to musicUrl,
                "resource_kind" to "track",
                "quality" to quality,
            ),
            "$SITE_BASE/",
        )
        val jobId = JOB_ID_REGEX.find(jobHtml)?.groupValues?.get(1)
            ?: error("superflac.com rechazó la solicitud de descarga")

        repeat(JOB_POLL_LIMIT) { attempt ->
            if (attempt > 0) delay(JOB_POLL_DELAY_MS)
            val pollHtml = getHtml("$SITE_BASE/downloads/$jobId?inline=1", "$SITE_BASE/")
            val link = FILE_LINK_REGEX.find(pollHtml)?.groupValues?.get(1)
            if (link != null) {
                val href = decodeHtmlEntities(link)
                val fileUrl = if (href.startsWith("http", ignoreCase = true)) href else "$SITE_BASE$href"
                val sampleRate = if (quality.equals(QUALITY_HIRES, ignoreCase = true)) 96_000 else 44_100
                val bitDepth = if (quality.equals(QUALITY_HIRES, ignoreCase = true)) 24 else 16
                return LosslessDownloadSource(fileUrl, sampleRate, bitDepth)
            }
            if (ERROR_STATE_REGEX.containsMatchIn(pollHtml)) {
                error("La generación FLAC falló en superflac.com")
            }
        }
        error("La generación FLAC tardó demasiado")
    }

    private fun getHtml(url: String, referer: String?): String {
        val builder = requestBuilder(url, referer)
            .header("HX-Request", "true")
            .get()
        return executeForText(builder.build())
    }

    private fun postForm(url: String, fields: Map<String, String>, referer: String): String {
        val form = FormBody.Builder().apply {
            fields.forEach { (name, value) -> add(name, value) }
        }.build()
        val builder = requestBuilder(url, referer)
            .header("HX-Request", "true")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
        return executeForText(builder.build())
    }

    private fun requestBuilder(url: String, referer: String?) = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .apply { referer?.let { header("Referer", it) } }

    private fun executeForText(request: Request): String {
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw LosslessSourceHttpException(response.code, response.request.url.encodedPath)
            }
            return text
        }
    }

    private fun hiddenInput(formHtml: String, name: String): String? =
        Regex("name=\"${Regex.escape(name)}\"\\s+value=\"([^\"]*)\"").find(formHtml)?.groupValues?.get(1)

    private fun decodeHtmlEntities(value: String): String = value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

    private data class SuperflacResult(
        val title: String,
        val subLine: String,
        val provider: String,
        val musicUrl: String,
        val qualities: List<String>,
        val durationSeconds: Int?,
    ) {
        val hasFlac: Boolean
            get() = qualities.any { it.startsWith("FLAC", ignoreCase = true) }
    }

    private companion object {
        const val SITE_BASE = "https://superflac.com"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val MIN_MATCH_SCORE = 40
        const val QUALITY_HIRES = "FLAC_HIRES"
        const val QUALITY_FLAC = "FLAC"
        const val JOB_POLL_LIMIT = 60
        const val JOB_POLL_DELAY_MS = 2_500L
        const val SESSION_TTL_MS = 20 * 60_000L
        val CSRF_TOKEN_REGEX = Regex("name=\"_token\"\\s+value=\"([^\"]+)\"")
        val RESULT_FORM_REGEX = Regex("<form class=\"result-item[^>]*>.*?</form>", RegexOption.DOT_MATCHES_ALL)
        val QUALITY_OPTION_REGEX = Regex("<option value=\"([^\"]+)\"")
        val PROVIDER_BADGE_REGEX = Regex("result-badge--source\">\\[([A-Z_]+)\\]")
        val NAME_SPAN_REGEX = Regex("class=\"result-item__name\">([^<]*)</span>")
        val SUB_SPAN_REGEX = Regex("class=\"result-item__sub\">([^<]*)</div>")
        val SUB_DURATION_REGEX = Regex("(\\d+):(\\d{2})\\s*$")
        val JOB_ID_REGEX = Regex("/downloads/([a-f0-9-]{36})")
        val FILE_LINK_REGEX = Regex("href=\"([^\"]*/downloads/[a-f0-9-]{36}/file[^\"]*)\"")
        val ERROR_STATE_REGEX = Regex("(fallid|no disponible|error al)", RegexOption.IGNORE_CASE)
        val ARTIST_SEPARATOR = Regex("\\s*(?:,|&|/| feat\\.?| ft\\.?| x )\\s*", RegexOption.IGNORE_CASE)
    }
}

private class LosslessSourceHttpException(
    val statusCode: Int,
    endpoint: String,
) : IllegalStateException("La fuente lossless respondió $statusCode en $endpoint")

/** Keeps cookies set by the website while the session, search, and polling calls run. */
private class FlacSiteCookieJar : CookieJar {
    private val lock = Any()
    private val cookies = mutableListOf<Cookie>()

    override fun saveFromResponse(url: HttpUrl, responseCookies: List<Cookie>) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            cookies.removeAll { existing ->
                existing.expiresAt <= now || responseCookies.any { incoming ->
                    existing.name == incoming.name &&
                        existing.domain == incoming.domain &&
                        existing.path == incoming.path
                }
            }
            cookies.addAll(responseCookies.filter { it.expiresAt > now })
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        val now = System.currentTimeMillis()
        cookies.removeAll { it.expiresAt <= now }
        cookies.filter { it.matches(url) }
    }
}
