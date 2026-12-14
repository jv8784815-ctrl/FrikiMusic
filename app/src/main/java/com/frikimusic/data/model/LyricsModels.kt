/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.model

data class LyricsLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricsWord> = emptyList(),
    val isInstrumental: Boolean = false,
    val translatedText: String? = null,
    val isSynced: Boolean = false,
)

data class LyricsWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val isBackground: Boolean = false,
)

data class LyricsResult(
    val plainLyrics: String?,
    val syncedLyrics: List<LyricsLine>?,
    val instrumental: Boolean,
    val source: String
)
