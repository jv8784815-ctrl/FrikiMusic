/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.model.LyricsWord
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

 
private class FakeLyricsProvider(
    override val id: LyricsProviderId,
    private val delayMs: Long = 0,
    private val behavior: () -> Result<LyricsResult>,
) : LyricsProvider {
    var callCount = 0
        private set

    override suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
        videoId: String?,
        album: String?,
    ): Result<LyricsResult> {
        callCount++
        if (delayMs > 0) delay(delayMs)
        return behavior()
    }
}

private fun plainResult(source: String) = LyricsResult(
    plainLyrics = "letra sin sincronizar",
    syncedLyrics = null,
    instrumental = false,
    source = source,
)

private fun lineSyncedResult(source: String) = LyricsResult(
    plainLyrics = null,
    syncedLyrics = listOf(LyricsLine(timeMs = 0, text = "línea sincronizada", words = emptyList())),
    instrumental = false,
    source = source,
)

private fun wordSyncedResult(source: String) = LyricsResult(
    plainLyrics = null,
    syncedLyrics = listOf(
        LyricsLine(
            timeMs = 0,
            text = "hello world",
            words = listOf(
                LyricsWord("hello ", 0, 500),
                LyricsWord("world", 500, 1000),
            ),
        )
    ),
    instrumental = false,
    source = source,
)

class LyricsProviderCoordinatorTest {

    @Test
    fun `no enabled providers returns null`() = runTest {
        val result = LyricsProviderCoordinator.resolve(emptyList(), "Song", "Artist", 0, null, null)
        assertNull(result)
    }

    @Test
    fun `plain unsynced lyrics are returned when nothing better is available`() = runTest {
        val provider = FakeLyricsProvider(LyricsProviderId.LRCLIB) { Result.success(plainResult("LRCLIB")) }
        val result = LyricsProviderCoordinator.resolve(listOf(provider), "Song", "Artist", 0, null, null)
        assertEquals("LRCLIB", result?.source)
    }

    @Test
    fun `a failing provider is skipped and the next one in priority is used (fallback)`() = runTest {
        val failing = FakeLyricsProvider(LyricsProviderId.KUGOU) { Result.failure(RuntimeException("timeout")) }
        val working = FakeLyricsProvider(LyricsProviderId.LRCLIB) { Result.success(plainResult("LRCLIB")) }

        val result = LyricsProviderCoordinator.resolve(listOf(failing, working), "Song", "Artist", 0, null, null)

        assertEquals("LRCLIB", result?.source)
        assertEquals(1, failing.callCount)
        assertEquals(1, working.callCount)
    }

    @Test
    fun `a provider that throws instead of returning Result failure is also treated as a failure`() = runTest {
        val throwing = FakeLyricsProvider(LyricsProviderId.KUGOU) { throw IllegalStateException("boom") }
        val working = FakeLyricsProvider(LyricsProviderId.LRCLIB) { Result.success(plainResult("LRCLIB")) }

        val result = LyricsProviderCoordinator.resolve(listOf(throwing, working), "Song", "Artist", 0, null, null)

        assertEquals("LRCLIB", result?.source)
    }

    @Test
    fun `all providers failing returns null instead of throwing`() = runTest {
        val a = FakeLyricsProvider(LyricsProviderId.KUGOU) { Result.failure(RuntimeException()) }
        val b = FakeLyricsProvider(LyricsProviderId.LRCLIB) { Result.failure(RuntimeException()) }

        val result = LyricsProviderCoordinator.resolve(listOf(a, b), "Song", "Artist", 0, null, null)

        assertNull(result)
    }

    @Test
    fun `higher priority result wins among equally-synced results (line vs line)`() = runTest {
        val high = FakeLyricsProvider(LyricsProviderId.BETTER_LYRICS) { Result.success(lineSyncedResult("high")) }
        val low = FakeLyricsProvider(LyricsProviderId.KUGOU) { Result.success(lineSyncedResult("low")) }

        val result = LyricsProviderCoordinator.resolve(listOf(high, low), "Song", "Artist", 0, null, null)

        assertEquals("high", result?.source)
    }

    @Test
    fun `word-by-word result wins over line-synced even from a lower priority provider`() = runTest {
         
        val highPriorityLineOnly = FakeLyricsProvider(LyricsProviderId.LRCLIB) {
            Result.success(lineSyncedResult("line-only"))
        }
        val lowerPriorityWordByWord = FakeLyricsProvider(LyricsProviderId.PAXSENIX_MUSIXMATCH) {
            Result.success(wordSyncedResult("word-by-word"))
        }

        val result = LyricsProviderCoordinator.resolve(
            listOf(highPriorityLineOnly, lowerPriorityWordByWord), "Song", "Artist", 0, null, null,
        )

        assertEquals("word-by-word", result?.source)
        assertTrue(result?.syncedLyrics?.any { it.words.isNotEmpty() } == true)
    }

    @Test
    fun `providers without word timing are skipped once a result is already available`() = runTest {
        val first = FakeLyricsProvider(LyricsProviderId.LRCLIB) { Result.success(lineSyncedResult("line-only")) }
        val skipped = FakeLyricsProvider(LyricsProviderId.KUGOU) { Result.success(lineSyncedResult("kugou")) }

        val result = LyricsProviderCoordinator.resolve(listOf(first, skipped), "Song", "Artist", 0, null, null)

        assertEquals("line-only", result?.source)
        assertEquals(0, skipped.callCount)
    }

    @Test
    fun `when two providers offer word-by-word, priority order decides the winner`() = runTest {
        val high = FakeLyricsProvider(LyricsProviderId.BETTER_LYRICS, delayMs = 20) {
            Result.success(wordSyncedResult("high-word"))
        }
        val low = FakeLyricsProvider(LyricsProviderId.PAXSENIX_MUSIXMATCH, delayMs = 1) {
            Result.success(wordSyncedResult("low-word"))
        }

         
        val result = LyricsProviderCoordinator.resolve(listOf(high, low), "Song", "Artist", 0, null, null)

        assertEquals("high-word", result?.source)
    }

    @Test
    fun `instrumental results are not usable and fall through to the next provider`() = runTest {
        val instrumental = FakeLyricsProvider(LyricsProviderId.LRCLIB) {
            Result.success(LyricsResult(plainLyrics = null, syncedLyrics = null, instrumental = true, source = "instrumental"))
        }
        val working = FakeLyricsProvider(LyricsProviderId.KUGOU) { Result.success(plainResult("KuGou")) }

        val result = LyricsProviderCoordinator.resolve(listOf(instrumental, working), "Song", "Artist", 0, null, null)

        assertEquals("KuGou", result?.source)
    }

    @Test
    fun `empty synced lyrics list is not usable`() = runTest {
        val emptyLines = FakeLyricsProvider(LyricsProviderId.LRCLIB) {
            Result.success(LyricsResult(plainLyrics = null, syncedLyrics = emptyList(), instrumental = false, source = "empty"))
        }
        val working = FakeLyricsProvider(LyricsProviderId.KUGOU) { Result.success(plainResult("KuGou")) }

        val result = LyricsProviderCoordinator.resolve(listOf(emptyLines, working), "Song", "Artist", 0, null, null)

        assertEquals("KuGou", result?.source)
    }
}
