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

class LyricsProviderActivationTest {

    @Test
    fun `can disable a provider when others remain active`() {
        val enabled = LyricsProviderId.entries.associateWith { true }
        assertTrue(LyricsProviderActivation.canDisable(enabled, LyricsProviderId.KUGOU))
    }

    @Test
    fun `cannot disable the last active provider`() {
        val enabled = LyricsProviderId.entries.associateWith { it == LyricsProviderId.LRCLIB }
        assertFalse(LyricsProviderActivation.canDisable(enabled, LyricsProviderId.LRCLIB))
    }

    @Test
    fun `disabling an already-disabled provider is always allowed`() {
        val enabled = LyricsProviderId.entries.associateWith { it == LyricsProviderId.LRCLIB }
        assertTrue(LyricsProviderActivation.canDisable(enabled, LyricsProviderId.KUGOU))
    }
}

class LyricsProviderOrderingTest {

    @Test
    fun `complete adds missing providers at the end`() {
        val partial = listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU)
        val completed = LyricsProviderOrdering.complete(partial)
        assertEquals(LyricsProviderId.entries.size, completed.size)
        assertEquals(LyricsProviderId.LRCLIB, completed[0])
        assertEquals(LyricsProviderId.KUGOU, completed[1])
        assertTrue(completed.toSet().containsAll(LyricsProviderId.entries))
    }

    @Test
    fun `moveUp swaps with previous element`() {
        val order = listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU, LyricsProviderId.UNISON)
        val moved = LyricsProviderOrdering.moveUp(order, LyricsProviderId.KUGOU)
        assertEquals(listOf(LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB, LyricsProviderId.UNISON), moved)
    }

    @Test
    fun `moveUp on first element is a no-op`() {
        val order = listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU)
        val moved = LyricsProviderOrdering.moveUp(order, LyricsProviderId.LRCLIB)
        assertEquals(order, moved)
    }

    @Test
    fun `moveDown swaps with next element`() {
        val order = listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU, LyricsProviderId.UNISON)
        val moved = LyricsProviderOrdering.moveDown(order, LyricsProviderId.LRCLIB)
        assertEquals(listOf(LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB, LyricsProviderId.UNISON), moved)
    }

    @Test
    fun `moveDown on last element is a no-op`() {
        val order = listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU)
        val moved = LyricsProviderOrdering.moveDown(order, LyricsProviderId.KUGOU)
        assertEquals(order, moved)
    }
}

class LyricsProviderRemovalTest {

    @Test
    fun `can deactivate when other providers remain active`() {
        val enabled = LyricsProviderId.entries.associateWith { true }
        assertTrue(LyricsProviderActivation.canDeactivate(enabled, emptySet(), LyricsProviderId.KUGOU))
    }

    @Test
    fun `removed providers do not count as active`() {
        val enabled = LyricsProviderId.entries.associateWith { true }
        val removed = LyricsProviderId.entries.filterNot { it == LyricsProviderId.LRCLIB }.toSet()
        assertFalse(LyricsProviderActivation.canDeactivate(enabled, removed, LyricsProviderId.LRCLIB))
    }

    @Test
    fun `removing an inactive provider is always allowed`() {
        val enabled = LyricsProviderId.entries.associateWith { it == LyricsProviderId.LRCLIB }
        assertTrue(LyricsProviderActivation.canDeactivate(enabled, emptySet(), LyricsProviderId.KUGOU))
    }
}
