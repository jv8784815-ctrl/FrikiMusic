/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMatcherTest {

    @Test
    fun `normalize strips feat and parentheses`() {
        val normalized = LyricsMatcher.normalize("Blinding Lights (feat. Rosalía) [Remix]")
        assertEquals("blinding lights", normalized)
    }

    @Test
    fun `normalize strips featuring keyword`() {
        val normalized = LyricsMatcher.normalize("Circles featuring Some Artist")
        assertEquals("circles", normalized)
    }

    @Test
    fun `normalize strips version tags like live acoustic radio edit`() {
        assertEquals("yesterday", LyricsMatcher.normalize("Yesterday (Live)"))
        assertEquals("yesterday", LyricsMatcher.normalize("Yesterday - Acoustic"))
        assertEquals("yesterday", LyricsMatcher.normalize("Yesterday (Radio Edit)"))
    }

    @Test
    fun `identical normalized titles have similarity 1`() {
        assertEquals(1.0, LyricsMatcher.similarity("Hello", "hello"), 0.0001)
    }

    @Test
    fun `unrelated titles have low similarity`() {
        val sim = LyricsMatcher.similarity("Bohemian Rhapsody", "Shape of You")
        assertTrue("Se esperaba baja similitud, fue $sim", sim < 0.4)
    }

    @Test
    fun `confidence rejects a song with matching title but different artist`() {
        val confidence = LyricsMatcher.confidence(
            requestTitle = "Yesterday",
            requestArtist = "The Beatles",
            candidateTitle = "Yesterday",
            candidateArtist = "A Random Cover Band",
        )
        assertFalse(LyricsMatcher.isAcceptable(confidence))
    }

    @Test
    fun `confidence accepts exact match`() {
        val confidence = LyricsMatcher.confidence(
            requestTitle = "Yesterday",
            requestArtist = "The Beatles",
            candidateTitle = "Yesterday (Remastered 2015)",
            candidateArtist = "The Beatles",
            requestDurationSeconds = 125,
            candidateDurationSeconds = 126,
        )
        assertTrue(LyricsMatcher.isAcceptable(confidence))
    }

    @Test
    fun `confidence penalizes very different duration`() {
        val closeDuration = LyricsMatcher.confidence(
            requestTitle = "Song", requestArtist = "Artist",
            candidateTitle = "Song", candidateArtist = "Artist",
            requestDurationSeconds = 200, candidateDurationSeconds = 201,
        )
        val farDuration = LyricsMatcher.confidence(
            requestTitle = "Song", requestArtist = "Artist",
            candidateTitle = "Song", candidateArtist = "Artist",
            requestDurationSeconds = 200, candidateDurationSeconds = 60,
        )
        assertTrue(closeDuration > farDuration)
    }
}
