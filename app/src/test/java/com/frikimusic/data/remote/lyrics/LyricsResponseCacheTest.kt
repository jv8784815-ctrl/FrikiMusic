/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsResponseCacheTest {

    private fun result(source: String) = LyricsResult(
        plainLyrics = "letra",
        syncedLyrics = null,
        instrumental = false,
        source = source,
    )

    @Test
    fun `stores and retrieves a value by the same key`() {
        val cache = LyricsResponseCache()
        val key = cache.key("Song", "Artist", videoId = "abc123", album = null)

        cache.put(key, result("KuGou"))

        assertEquals("KuGou", cache.get(key)?.source)
    }

    @Test
    fun `videoId identifies the same song even if title casing differs`() {
        val cache = LyricsResponseCache()
        val keyA = cache.key("Song Title", "Artist", videoId = "same-id", album = null)
        val keyB = cache.key("SONG TITLE", "artist", videoId = "same-id", album = null)

        assertEquals(keyA, keyB)
    }

    @Test
    fun `different songs without videoId use different cache keys`() {
        val cache = LyricsResponseCache()
        val keyA = cache.key("Song A", "Artist", videoId = null, album = null)
        val keyB = cache.key("Song B", "Artist", videoId = null, album = null)

        assertEquals(null, cache.get(keyA))
        assertNull(cache.get(keyB))
        assertTrue(keyA != keyB)
    }

    @Test
    fun `missing key returns null instead of throwing`() {
        val cache = LyricsResponseCache()
        assertNull(cache.get("nunca-guardada"))
    }

    @Test
    fun `invalidate removes a stored entry`() {
        val cache = LyricsResponseCache()
        val key = cache.key("Song", "Artist", videoId = "id", album = null)
        cache.put(key, result("KuGou"))

        cache.invalidate(key)

        assertNull(cache.get(key))
    }
}
