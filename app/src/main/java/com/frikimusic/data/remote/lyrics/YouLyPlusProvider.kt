/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.frikimusic.data.model.LyricsResult
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouLyPlusProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.YOULY_PLUS
    override val name = "Karaoke por palabra"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val mirrors = listOf(
        "https://lyricsplus.prjktla.my.id/",
        "https://lyricsplus.binimum.org/",
        "https://lyricsplus.prjktla.workers.dev/",
        "https://lyricsplus.atomix.one/",
        "https://lyricsplus-seven.vercel.app/",
    )

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> = withContext(Dispatchers.IO) {
        runCatching {
        require(title.isNotBlank() && artist.isNotBlank()) { "Faltan título o artista" }

        val query = buildList {
            add("title=${title.encodeQuery()}")
            add("artist=${artist.encodeQuery()}")
            album?.takeIf(String::isNotBlank)?.let { add("album=${it.encodeQuery()}") }
            durationSeconds.takeIf { it > 0 }?.let { add("duration=$it") }
        }.joinToString("&")

        var lastError: String? = null
        for (baseUrl in mirrors) {
            val request = Request.Builder()
                .url("${baseUrl}v1/ttml/get?$query")
                .header("Accept", "application/json")
                .header("User-Agent", "FrikiMusic/1.0")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val host = baseUrl.removePrefix("https://").substringBefore('/')
                        lastError = "${response.code} en $host"
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    val ttml = extractTtml(body)
                    val lines = ttml?.let(TtmlLyricsParser::parse).orEmpty()
                    val wordCount = lines.sumOf { it.words.size }
                    if (wordCount > 0) {
                        Log.d(TAG, "TTML real: ${lines.size} líneas, $wordCount palabras")
                        return@runCatching LyricsResult(
                            plainLyrics = null,
                            syncedLyrics = lines,
                            instrumental = false,
                            source = name,
                        )
                    }
                    lastError = "TTML sin palabras (${body.length} caracteres, ${lines.size} líneas)"
                }
            } catch (error: Exception) {
                val host = baseUrl.removePrefix("https://").substringBefore('/')
                Log.d(TAG, "Fallo en $host: ${error.javaClass.simpleName}: ${error.message}")
                lastError = error.message ?: error.javaClass.simpleName
            }
        }
        throw IllegalStateException(lastError ?: "No se obtuvo TTML")
        }
    }

    private fun extractTtml(body: String): String? {
        val trimmed = body.trim()
        if (trimmed.startsWith("<")) return trimmed
        val json = JsonParser.parseString(trimmed).asJsonObject
        return sequenceOf("ttml", "lyrics").mapNotNull { key ->
            json.get(key)?.takeIf { it.isJsonPrimitive }?.asString
        }.firstOrNull()?.takeIf { it.trimStart().startsWith("<") }
    }

    private fun String.encodeQuery(): String = URLEncoder.encode(this, Charsets.UTF_8.name())

    private companion object {
        const val TAG = "Frikimusic"
    }
}
