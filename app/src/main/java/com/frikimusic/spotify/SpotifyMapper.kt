/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.spotify

import com.frikimusic.spotify.models.SpotifyPlaylist
import com.frikimusic.spotify.models.SpotifyTrack
import java.util.Locale

object SpotifyMapper {
    private const val CACHE_LIMIT = 256
    private const val MATCH_CUTOFF = 0.95
    private val titleNoise = listOf(
        Regex("\\(feat\\..*?\\)"),
        Regex("\\(ft\\..*?\\)"),
        Regex("\\[.*?]"),
        Regex("\\(.*?remaster.*?\\)", RegexOption.IGNORE_CASE),
        Regex("\\(.*?remix.*?\\)", RegexOption.IGNORE_CASE),
    )
    private val nonSearchCharacters = Regex("[^a-z0-9\\s]")
    private val repeatedWhitespace = Regex("\\s+")
    private val normalizedTitles = SmallLru<String, String>(CACHE_LIMIT)
    private val titlePairs = SmallLru<String, Set<String>>(CACHE_LIMIT)

    data class PrecomputedTrack(
        val normalizedTitle: String,
        val titleBigrams: Set<String>,
        val normalizedArtist: String,
        val artistBigrams: Set<String>,
        val durationMs: Int,
    )

    fun buildSearchQuery(track: SpotifyTrack): String {
        val artist = track.artists.firstOrNull()?.name.orEmpty()
        return listOf(artist, track.name).filter(String::isNotBlank).joinToString(" ")
    }

    fun getPlaylistThumbnail(playlist: SpotifyPlaylist): String? = chooseImage(playlist.images)

    fun getTrackThumbnail(track: SpotifyTrack): String? = track.album?.images?.let(::chooseImage)

    fun precompute(title: String, artist: String, durationMs: Int): PrecomputedTrack {
        val cleanTitle = normalized(title)
        val cleanArtist = normalized(artist)
        return PrecomputedTrack(
            normalizedTitle = cleanTitle,
            titleBigrams = pairs(cleanTitle),
            normalizedArtist = cleanArtist,
            artistBigrams = pairs(cleanArtist),
            durationMs = durationMs,
        )
    }

    fun matchScore(
        spotifyTitle: String,
        spotifyArtist: String,
        spotifyDurationMs: Int,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSec: Int?,
    ): Double {
        val sourceTitle = normalized(spotifyTitle)
        val resultTitle = normalized(candidateTitle)
        val sourceArtist = normalized(spotifyArtist)
        val resultArtist = normalized(candidateArtist)
        return combine(
            titleSimilarity(sourceTitle, pairs(sourceTitle), resultTitle, pairs(resultTitle)),
            titleSimilarity(sourceArtist, pairs(sourceArtist), resultArtist, pairs(resultArtist)),
            durationSimilarity(spotifyDurationMs, candidateDurationSec),
        )
    }

    fun matchScorePrecomputed(
        precomputed: PrecomputedTrack,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSec: Int?,
    ): Double {
        val cleanTitle = normalized(candidateTitle)
        val cleanArtist = normalized(candidateArtist)
        return combine(
            titleSimilarity(precomputed.normalizedTitle, precomputed.titleBigrams, cleanTitle, pairs(cleanTitle)),
            titleSimilarity(precomputed.normalizedArtist, precomputed.artistBigrams, cleanArtist, pairs(cleanArtist)),
            durationSimilarity(precomputed.durationMs, candidateDurationSec),
        )
    }

    fun earlyExitThreshold(): Double = MATCH_CUTOFF

    private fun chooseImage(images: List<com.frikimusic.spotify.models.SpotifyImage>): String? =
        images.firstOrNull { image -> image.width in 200..400 }?.url ?: images.firstOrNull()?.url

    private fun combine(title: Double, artist: Double, duration: Double): Double =
        title * 0.45 + artist * 0.35 + duration * 0.20

    private fun durationSimilarity(expectedMs: Int, actualSeconds: Int?): Double {
        if (actualSeconds == null || expectedMs <= 0) return 0.5
        val difference = kotlin.math.abs(expectedMs / 1000 - actualSeconds)
        return when {
            difference <= 2 -> 1.0
            difference <= 5 -> 0.8
            difference <= 10 -> 0.5
            difference <= 30 -> 0.2
            else -> 0.0
        }
    }

    private fun normalized(input: String): String = normalizedTitles.getOrPut(input) {
        var value = input.lowercase(Locale.ROOT)
        titleNoise.forEach { pattern -> value = pattern.replace(value, "") }
        nonSearchCharacters.replace(value, "")
            .let { repeatedWhitespace.replace(it, " ") }
            .trim()
    }

    private fun pairs(value: String): Set<String> = titlePairs.getOrPut(value) {
        if (value.length < 2) emptySet() else value.windowed(2).toHashSet()
    }

    private fun titleSimilarity(
        firstText: String,
        firstPairs: Set<String>,
        secondText: String,
        secondPairs: Set<String>,
    ): Double {
        if (firstText == secondText) return 1.0
        if (firstPairs.isEmpty() || secondPairs.isEmpty()) return 0.0
        val common = firstPairs.count(secondPairs::contains)
        return 2.0 * common / (firstPairs.size + secondPairs.size)
    }

    private class SmallLru<K, V>(private val capacity: Int) {
        private val entries = LinkedHashMap<K, V>(capacity, 0.75f, true)

        @Synchronized
        fun getOrPut(key: K, create: () -> V): V {
            entries[key]?.let { return it }
            val value = create()
            entries[key] = value
            if (entries.size > capacity) {
                val oldest = entries.entries.iterator()
                if (oldest.hasNext()) {
                    oldest.next()
                    oldest.remove()
                }
            }
            return value
        }
    }
}
