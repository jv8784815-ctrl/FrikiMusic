/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import android.util.Log
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsTranslationProvider @Inject constructor() {

    companion object {
        private const val TAG = "Frikimusic"
        private const val ENDPOINT = "https://translate.googleapis.com/translate_a/single"
        private const val MAX_CONCURRENT_REQUESTS = 6
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Mozilla/5.0 (Android) FrikiMusic")
                .build()
            chain.proceed(request)
        }
        .build()

    suspend fun translateLines(lines: List<String>, targetLanguage: String): List<String?> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
        lines.map { text ->
            async {
                if (text.isBlank()) {
                    null
                } else {
                    semaphore.withPermit { translateSingle(text, targetLanguage) }
                }
            }
        }.awaitAll()
    }

    private fun translateSingle(text: String, targetLanguage: String): String? = runCatching {
        val url = "$ENDPOINT?client=gtx&sl=auto&tl=$targetLanguage&dt=t&q=${URLEncoder.encode(text, "UTF-8")}"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string()
            if (!response.isSuccessful || body.isNullOrBlank()) return@runCatching null

            val segments = JsonParser.parseString(body).asJsonArray[0].asJsonArray
            val builder = StringBuilder()
            segments.forEach { segment ->
                val piece = segment.asJsonArray
                if (piece.size() > 0 && !piece[0].isJsonNull) {
                    builder.append(piece[0].asString)
                }
            }
            val translated = builder.toString().trim()
            translated.takeIf { it.isNotBlank() && !it.equals(text.trim(), ignoreCase = true) }
        }
    }.onFailure {
        Log.d(TAG, "No se pudo traducir la línea: ${it.message}")
    }.getOrNull()
}
