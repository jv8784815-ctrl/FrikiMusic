/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import javax.inject.Inject
import javax.inject.Singleton

 







@Singleton
class LyricsResponseCache @Inject constructor() {

    private data class Entry(val result: LyricsResult?, val storedAtMs: Long)

    private val entries = LinkedHashMap<String, Entry>(MAX_ENTRIES, 0.75f, true)
    private val lock = Any()

    fun key(title: String, artist: String, videoId: String?, album: String?): String {
        val songId = videoId?.takeIf { it.isNotBlank() }
            ?: "${LyricsMatcher.normalize(title)}::${LyricsMatcher.normalize(artist)}"
        val albumPart = album?.takeIf { it.isNotBlank() }?.let { "::${LyricsMatcher.normalize(it)}" } ?: ""
        return "$songId$albumPart"
    }

    fun get(key: String): LyricsResult? {
        synchronized(lock) {
            val entry = entries[key] ?: return null
            if (System.currentTimeMillis() - entry.storedAtMs > TTL_MS) {
                entries.remove(key)
                return null
            }
            return entry.result
        }
    }

    fun put(key: String, result: LyricsResult?) {
        synchronized(lock) {
            entries[key] = Entry(result, System.currentTimeMillis())
            while (entries.size > MAX_ENTRIES) {
                val oldestKey = entries.keys.firstOrNull() ?: break
                entries.remove(oldestKey)
            }
        }
    }

     
    fun invalidate(key: String) {
        synchronized(lock) { entries.remove(key) }
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }

    companion object {
        private const val MAX_ENTRIES = 200
        private const val TTL_MS = 24 * 60 * 60 * 1000L  
    }
}
