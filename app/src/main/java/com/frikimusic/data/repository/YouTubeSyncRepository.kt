/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.Song
import com.frikimusic.data.remote.AuthenticatedInnerTubeClient
import com.frikimusic.data.remote.HomeSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeSyncRepository @Inject constructor(private val innerTube: AuthenticatedInnerTubeClient) {
    private data class CachedValue<T>(val value: T, val savedAtMillis: Long)

     





    private val guestHomeMutex = Mutex()
    private val signedInHomeMutex = Mutex()
    private val relatedMutexes = ConcurrentHashMap<String, Mutex>()
    private val relatedCacheLock = Any()

    private var guestHomeCache: CachedValue<List<HomeSection>>? = null
    private var signedInHomeCache: CachedValue<List<HomeSection>>? = null
    private val relatedCache = object : LinkedHashMap<String, CachedValue<List<Song>>>(RELATED_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, CachedValue<List<Song>>>): Boolean =
            size > RELATED_CACHE_ENTRIES
    }

    fun isSignedIn() = innerTube.isSignedIn()
    suspend fun signOut() = innerTube.signOut()
    suspend fun getLikedSongs(): List<Song> = requestOrNull { innerTube.likedSongs() }.orEmpty()
    suspend fun getHistorySongs(): List<Song> = requestOrNull { innerTube.historySongs() }.orEmpty()
    suspend fun getMyPlaylists(): List<Playlist> = requestOrNull { innerTube.playlists() }.orEmpty()
    suspend fun getPlaylistSongs(id: String): List<Song> = requestOrNull { innerTube.playlistSongs(id) }.orEmpty()

    suspend fun getGuestHomeSections(forceRefresh: Boolean = false): List<HomeSection> =
        guestHomeMutex.withLock {
            guestHomeCache?.takeIf { !forceRefresh && it.isFresh(HOME_CACHE_TTL_MS) }?.value
                ?: requestOrNull { innerTube.guestHomeSections() }.orEmpty().also { sections ->
                    if (sections.isNotEmpty()) guestHomeCache = CachedValue(sections, System.currentTimeMillis())
                }
        }

    suspend fun getHomeSections(forceRefresh: Boolean = false): List<HomeSection> =
        signedInHomeMutex.withLock {
            signedInHomeCache?.takeIf { !forceRefresh && it.isFresh(HOME_CACHE_TTL_MS) }?.value
                ?: requestOrNull { innerTube.homeSections() }.orEmpty().also { sections ->
                    if (sections.isNotEmpty()) signedInHomeCache = CachedValue(sections, System.currentTimeMillis())
                }
        }

    suspend fun getRelatedQueue(videoId: String, forceRefresh: Boolean = false): List<Song> {
        if (videoId.isBlank()) return emptyList()
        val mutex = relatedMutexes.getOrPut(videoId) { Mutex() }
        var canReleaseMutex = false
        return try {
            mutex.withLock {
                val cached = synchronized(relatedCacheLock) { relatedCache[videoId] }
                if (!forceRefresh && cached?.isFresh(RELATED_CACHE_TTL_MS) == true) {
                    canReleaseMutex = true
                    return@withLock cached.value
                }

                requestOrNull { innerTube.relatedQueue(videoId) }.orEmpty().also { songs ->
                    if (songs.isNotEmpty()) {
                        synchronized(relatedCacheLock) {
                            relatedCache[videoId] = CachedValue(songs, System.currentTimeMillis())
                        }
                        canReleaseMutex = true
                    }
                }
            }
        } finally {
             
             
             
            if (canReleaseMutex) {
                relatedMutexes.remove(videoId, mutex)
            } else {
                trimRelatedMutexes()
            }
        }
    }

    private fun trimRelatedMutexes() {
        val excess = relatedMutexes.size - RELATED_MUTEX_ENTRIES
        if (excess <= 0) return
        relatedMutexes.entries.asSequence()
            .filter { entry -> synchronized(relatedCacheLock) { !relatedCache.containsKey(entry.key) } }
            .take(excess)
            .forEach { entry -> relatedMutexes.remove(entry.key, entry.value) }
    }

    private suspend fun <T> requestOrNull(block: suspend () -> T): T? =
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }

    private fun CachedValue<*>.isFresh(ttlMillis: Long): Boolean =
        System.currentTimeMillis() - savedAtMillis < ttlMillis

    private companion object {
        val HOME_CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(5)
        val RELATED_CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(10)
        const val RELATED_CACHE_ENTRIES = 128
        const val RELATED_MUTEX_ENTRIES = 128
    }
}
