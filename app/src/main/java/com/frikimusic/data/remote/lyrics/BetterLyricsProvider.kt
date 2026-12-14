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
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BetterLyricsProvider @Inject constructor() : LyricsProvider {
    override val id = LyricsProviderId.BETTER_LYRICS

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val endpoints: List<(String, String, Int) -> String> = listOf(
        { titleParam, artistParam, durationSeconds ->
            val d = if (durationSeconds > 0) "&d=$durationSeconds" else ""
            "https://lyrics-api.boidu.dev/getLyrics?s=$titleParam&a=$artistParam$d"
        },
        { titleParam, artistParam, durationSeconds ->
            val d = if (durationSeconds > 0) "&d=$durationSeconds" else ""
            "https://lyrics-api.boidu.dev/kugou/getLyrics?s=$titleParam&a=$artistParam$d"
        },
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

            val titleParam = URLEncoder.encode(title, "UTF-8")
            val artistParam = URLEncoder.encode(artist, "UTF-8")

            var lastError: String? = null

            for (buildUrl in endpoints) {
                val url = buildUrl(titleParam, artistParam, durationSeconds)
                try {
                    client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                        if (!response.isSuccessful) {
                            lastError = "HTTP ${response.code} en ${url.host()}"
                            return@use
                        }
                        val body = response.body?.string().orEmpty()
                        val lines = decodeTtml(body)?.let(TtmlLyricsParser::parse).orEmpty()
                        val wordCount = lines.sumOf { it.words.size }
                        if (wordCount > 0) {
                            Log.d(TAG, "BetterLyrics TTML: ${lines.size} líneas, $wordCount palabras (${url.host()})")
                            return@runCatching LyricsResult(
                                plainLyrics = null,
                                syncedLyrics = lines,
                                instrumental = false,
                                source = name,
                            )
                        }
                        lastError = "TTML sin palabras en ${url.host()}"
                    }
                } catch (error: Exception) {
                    lastError = "${url.host()}: ${error.javaClass.simpleName} ${error.message.orEmpty()}"
                }
            }

            throw IllegalStateException(lastError ?: "No se obtuvo TTML con timing por palabra")
        }
    }

    private fun decodeTtml(body: String): String? {
        val trimmed = body.trim()
        if (trimmed.startsWith("<")) return trimmed
        return runCatching {
            val root = JsonParser.parseString(trimmed).asJsonObject
            sequenceOf("ttml", "lyrics").mapNotNull { key ->
                root.get(key)?.takeIf { it.isJsonPrimitive }?.asString
            }.firstOrNull()?.takeIf { it.trimStart().startsWith("<") }
        }.getOrNull()
    }

    private fun String.host(): String = removePrefix("https://").removePrefix("http://").substringBefore('/')

    private companion object {
        const val TAG = "Frikimusic"
    }
}
