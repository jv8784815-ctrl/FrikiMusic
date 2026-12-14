/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.LyricsResult
import com.frikimusic.data.remote.LrcParser

private val ScriptsWithoutInterWordSpaces = setOf(
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HANGUL,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.THAI,
    Character.UnicodeScript.LAO,
    Character.UnicodeScript.MYANMAR,
    Character.UnicodeScript.KHMER,
)

internal fun LyricsResult.toDisplayLines(durationSeconds: Int): List<LyricsLine> {
    val timedLines = syncedLyrics.orEmpty()
        .filter { it.text.isNotBlank() || it.words.isNotEmpty() }
        .map(LyricsLine::withWordSpacing)
    if (timedLines.isNotEmpty()) return timedLines

    return plainTextToDisplayLines(plainLyrics.orEmpty(), durationSeconds)
}

internal fun LyricsLine.withWordSpacing(): LyricsLine {
    if (words.size < 2) return this
    val normalized = words.mapIndexed { index, word ->
        val previous = words.getOrNull(index - 1)?.text?.lastOrNull() ?: return@mapIndexed word
        val next = word.text.firstOrNull() ?: return@mapIndexed word
        val needsSpace = previous.isLetterOrDigit() && next.isLetterOrDigit() &&
            Character.UnicodeScript.of(previous.code) !in ScriptsWithoutInterWordSpaces &&
            Character.UnicodeScript.of(next.code) !in ScriptsWithoutInterWordSpaces
        if (needsSpace) word.copy(text = " ${word.text}") else word
    }
    return copy(words = normalized)
}

internal fun plainTextToDisplayLines(lyrics: String, durationSeconds: Int): List<LyricsLine> {
    val plainText = lyrics.trim().takeIf(String::isNotEmpty) ?: return emptyList()
    val parsedLrc = LrcParser.parse(plainText)
        .filter { it.text.isNotBlank() || it.words.isNotEmpty() }
        .map(LyricsLine::withWordSpacing)
    if (parsedLrc.isNotEmpty()) return parsedLrc

    val textLines = plainText.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .filterNot { it.matches(Regex("\\[[a-zA-Z]+:.*]")) }
        .toList()
    if (textLines.isEmpty()) return emptyList()

    val intervalMs = if (durationSeconds > 0) {
        (durationSeconds * 1_000L / textLines.size).coerceAtLeast(1_500L)
    } else {
        3_500L
    }
    return textLines.mapIndexed { index, text -> LyricsLine(timeMs = index * intervalMs, text = text) }
}
