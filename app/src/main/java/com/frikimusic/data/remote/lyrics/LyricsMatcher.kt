/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import kotlin.math.abs
import kotlin.math.max

 






object LyricsMatcher {

     
    const val MIN_CONFIDENCE = 0.55
    const val DURATION_TOLERANCE_SECONDS = 12

     






    private const val MIN_ARTIST_SIMILARITY = 0.45

    private val parenthesesRegex = Regex("""\([^)]*\)""")
    private val bracketsRegex = Regex("""\[[^]]*]""")
     
     
    private val featRegex = Regex("""\bfeat\.?\b.*${'$'}""", RegexOption.IGNORE_CASE)
    private val featuringRegex = Regex("""\bfeaturing\b.*${'$'}""", RegexOption.IGNORE_CASE)
    private val versionTagsRegex = Regex(
        """\b(remix|remastered?|remaster|live|acoustic|radio edit|extended|deluxe|mono|stereo|single version|album version|bonus track|explicit|clean)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val punctuationRegex = Regex("""[^\p{L}\p{N}\s]""")
    private val whitespaceRegex = Regex("""\s+""")

     




    fun normalize(value: String): String {
        var result = value.lowercase()
        result = parenthesesRegex.replace(result, " ")
        result = bracketsRegex.replace(result, " ")
        result = featRegex.replace(result, " ")
        result = featuringRegex.replace(result, " ")
        result = versionTagsRegex.replace(result, " ")
        result = punctuationRegex.replace(result, " ")
        result = whitespaceRegex.replace(result, " ")
        return result.trim()
    }

     
    fun similarity(a: String, b: String): Double {
        val s1 = normalize(a)
        val s2 = normalize(b)
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0
        if (s1.contains(s2) || s2.contains(s1)) return 0.85
        val maxLength = max(s1.length, s2.length)
        val distance = levenshtein(s1, s2)
        return 1.0 - (distance.toDouble() / maxLength)
    }

     



    fun confidence(
        requestTitle: String,
        requestArtist: String,
        candidateTitle: String,
        candidateArtist: String,
        requestAlbum: String? = null,
        candidateAlbum: String? = null,
        requestDurationSeconds: Int? = null,
        candidateDurationSeconds: Int? = null,
    ): Double {
        val artistSim = similarity(requestArtist, candidateArtist)
        if (artistSim < MIN_ARTIST_SIMILARITY) {
             
            return artistSim * 0.5
        }

        var score = 0.0
        var weight = 0.0

        score += similarity(requestTitle, candidateTitle) * 0.5
        weight += 0.5

        score += artistSim * 0.3
        weight += 0.3

        if (!requestAlbum.isNullOrBlank() && !candidateAlbum.isNullOrBlank()) {
            score += similarity(requestAlbum, candidateAlbum) * 0.1
            weight += 0.1
        }

        if (requestDurationSeconds != null && requestDurationSeconds > 0 &&
            candidateDurationSeconds != null && candidateDurationSeconds > 0
        ) {
            val diff = abs(requestDurationSeconds - candidateDurationSeconds)
            val durationScore = (1.0 - (diff.toDouble() / DURATION_TOLERANCE_SECONDS)).coerceIn(0.0, 1.0)
            score += durationScore * 0.1
            weight += 0.1
        }

        return if (weight == 0.0) 0.0 else score / weight
    }

    fun isAcceptable(confidenceScore: Double): Boolean = confidenceScore >= MIN_CONFIDENCE

    private fun levenshtein(a: String, b: String): Int {
        val len1 = a.length
        val len2 = b.length
        val matrix = Array(len1 + 1) { IntArray(len2 + 1) }
        for (i in 0..len1) matrix[i][0] = i
        for (j in 0..len2) matrix[0][j] = j
        for (i in 1..len1) {
            for (j in 1..len2) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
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
