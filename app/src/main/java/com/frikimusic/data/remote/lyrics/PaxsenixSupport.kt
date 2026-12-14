/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.converter.scalars.ScalarsConverterFactory

 





internal object PaxsenixSupport {
    const val TAG = "Frikimusic"
    const val DURATION_TOLERANCE_MS = 10_000L
    const val MIN_TITLE_SIMILARITY = 0.6

    val api: PaxsenixApi by lazy {
        Retrofit.Builder()
            .baseUrl(PaxsenixApi.BASE_URL)
            .addConverterFactory(ScalarsConverterFactory.create())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PaxsenixApi::class.java)
    }

    fun extractLyricsFromString(raw: String?): String? {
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

    fun calculateStringSimilarity(str1: String, str2: String): Double {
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
