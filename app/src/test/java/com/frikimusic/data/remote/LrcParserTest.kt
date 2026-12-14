/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses plain line-synced LRC`() {
        val lrc = """
            [00:12.34]First line
            [00:15.00]Second line
        """.trimIndent()

        val lines = LrcParser.parse(lrc)

        assertEquals(2, lines.size)
        assertEquals(12_340L, lines[0].timeMs)
        assertEquals("First line", lines[0].text)
        assertTrue("Sin timing de palabras, la lista debe quedar vacía", lines[0].words.isEmpty())
        assertEquals(15_000L, lines[1].timeMs)
    }

    @Test
    fun `parses enhanced LRC with per-word timing`() {
        val lrc = "[00:10.00]<00:10.00>Hello <00:10.50>world"

        val lines = LrcParser.parse(lrc)

        assertEquals(1, lines.size)
        val words = lines[0].words
        assertEquals(2, words.size)
        assertEquals("Hello ", words[0].text)
        assertEquals(10_000L, words[0].startMs)
        assertEquals(10_500L, words[0].endMs)
        assertEquals("world", words[1].text)
        assertEquals(10_500L, words[1].startMs)
    }

    @Test
    fun `blank line is treated as instrumental marker`() {
        val lines = LrcParser.parse("[00:05.00]")
        assertEquals(1, lines.size)
        assertTrue(lines[0].isInstrumental)
    }
}
