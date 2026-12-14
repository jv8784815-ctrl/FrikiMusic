/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import com.frikimusic.data.model.Song
import com.frikimusic.data.model.primaryArtistName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private data class QuickPickSeed(val song: Song, val artistKey: String)

private class QuickPickCandidate(val song: Song, val firstSeenIndex: Int) {
    var sourceCount: Int = 0
    var score: Int = 0
}

@Singleton
class QuickPicksRepository @Inject constructor(
    private val youtubeSync: YouTubeSyncRepository,
    private val playHistory: PlayHistoryRepository,
    private val listeningHistory: ListeningHistoryRepository,
) {
    private data class CachedPicks(val songs: List<Song>, val savedAtMillis: Long)

    private val cacheMutex = Mutex()
    private var cache: CachedPicks? = null
     
     
     
    private val relatedQueueDispatcher = Dispatchers.IO.limitedParallelism(2)

    suspend fun loadQuickPicks(
        limit: Int = QUICK_PICKS_LIMIT,
        forceRefresh: Boolean = false,
    ): List<Song> = cacheMutex.withLock {
        cache?.takeIf {
            !forceRefresh &&
                System.currentTimeMillis() - it.savedAtMillis < CACHE_TTL_MS &&
                it.songs.size >= limit
        }?.let { return it.songs.take(limit) }

        loadFreshQuickPicks(limit).also { songs ->
            if (songs.isNotEmpty()) cache = CachedPicks(songs, System.currentTimeMillis())
        }
    }

    private suspend fun loadFreshQuickPicks(limit: Int): List<Song> = coroutineScope {
        val seeds = loadSeeds(SEED_LIMIT)
        if (seeds.isEmpty()) return@coroutineScope emptyList()

        val seedIds = seeds.mapTo(mutableSetOf()) { it.song.id }
        val seedArtistKeys = seeds.mapTo(mutableSetOf()) { it.artistKey }

        val relatedPerSeed = seeds.map { seed ->
            async(relatedQueueDispatcher) {
                try {
                    youtubeSync.getRelatedQueue(seed.song.videoId)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }.map { it.await() }

        val candidates = LinkedHashMap<String, QuickPickCandidate>()
        relatedPerSeed.forEachIndexed { seedIndex, songs ->
            songs.distinctBy { it.id }.take(RELATED_LIMIT).forEachIndexed { songIndex, song ->
                if (song.id !in seedIds) {
                    val artistKey = song.artist.trim().primaryArtistName().lowercase()
                    val artistAffinity = if (artistKey.isNotBlank() && artistKey in seedArtistKeys) ARTIST_AFFINITY_SCORE else 0
                    val seedWeight = (seeds.size - seedIndex) * SEED_WEIGHT
                    val positionWeight = RELATED_LIMIT - songIndex
                    val candidate = candidates.getOrPut(song.id) {
                        QuickPickCandidate(song = song, firstSeenIndex = candidates.size)
                    }
                    candidate.sourceCount += 1
                    candidate.score += seedWeight + positionWeight + artistAffinity
                }
            }
        }

        val ranked = candidates.values
            .sortedWith(
                compareByDescending<QuickPickCandidate> { it.sourceCount }
                    .thenByDescending { it.score }
                    .thenBy { it.firstSeenIndex }
            )
            .map { it.song }

        val diversified = mutableListOf<Song>()
        val artistCounts = mutableMapOf<String, Int>()
        for (song in ranked) {
            val key = song.artist.trim().primaryArtistName().lowercase().ifBlank { song.id }
            val count = artistCounts.getOrDefault(key, 0)
            if (count < MAX_PER_ARTIST) {
                diversified += song
                artistCounts[key] = count + 1
            }
            if (diversified.size >= limit * ROTATION_POOL_MULTIPLIER) break
        }

        val result = diversified.shuffled().take(limit)
        if (result.isNotEmpty()) return@coroutineScope result

        youtubeSync.getGuestHomeSections()
            .flatMap { it.songs }
            .distinctBy { it.id }
            .shuffled()
            .take(limit)
    }

    private suspend fun loadSeeds(limit: Int): List<QuickPickSeed> = withContext(Dispatchers.Default) {
        val events = playHistory.events.value
        val playCounts = events.groupingBy { it.songId }.eachCount()
        val mostPlayed = events
            .distinctBy { it.songId }
            .sortedByDescending { playCounts[it.songId] ?: 0 }
            .map { it.toSong() }

        var candidates = mostPlayed.ifEmpty { listeningHistory.recent.value }

        if (candidates.isEmpty()) {
            candidates = youtubeSync.getGuestHomeSections()
                .flatMap { it.songs }
                .shuffled()
        }

        return@withContext candidates
            .filter { it.videoId.isNotBlank() }
            .distinctBy { it.id }
            .map { QuickPickSeed(it, it.artist.trim().primaryArtistName().lowercase().ifBlank { it.id }) }
            .distinctBy { it.artistKey }
            .take(limit)
    }

    private fun com.frikimusic.data.model.PlayEvent.toSong(): Song = Song(
        id = songId,
        title = title,
        artist = artist,
        durationSeconds = durationSeconds,
        thumbnailUrl = thumbnailUrl,
        videoId = songId,
        album = album,
    )

    private companion object {
         
         
         
        const val SEED_LIMIT = 3
        const val RELATED_LIMIT = 25
        const val QUICK_PICKS_LIMIT = 20
        const val ROTATION_POOL_MULTIPLIER = 2
        const val MAX_PER_ARTIST = 3
        const val SEED_WEIGHT = 100
        const val ARTIST_AFFINITY_SCORE = 80
        val CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(10)
    }
}
