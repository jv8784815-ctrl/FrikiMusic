/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.LyricsWord

object LrcParser {
    private val linePattern = Regex("\\[(\\d{1,3}):(\\d{2})(?:\\.(\\d{1,3}))?\\]")
    private val wordPattern = Regex("<(\\d{1,3}):(\\d{2})(?:\\.(\\d{1,3}))?>")

    fun parse(lrcContent: String): List<LyricsLine> {
        val rawLines = lrcContent.lines().flatMap { source ->
            val line = source.trim()
            val matches = linePattern.findAll(line).toList()
            if (matches.isEmpty()) return@flatMap emptyList()
            var contentStart = 0
            val timestamps = matches.takeWhile { match ->
                val beginsAtCurrentPosition = match.range.first == contentStart
                if (beginsAtCurrentPosition) contentStart = match.range.last + 1
                beginsAtCurrentPosition
            }
            if (timestamps.isEmpty()) return@flatMap emptyList()
            val content = line.substring(contentStart)
            val timedWords = parseWords(content)
            val text = if (timedWords.isEmpty()) content.trim() else timedWords.joinToString("") { it.second }.trim()
            timestamps.map { match ->
                RawLine(
                    timestamp(match.groupValues[1], match.groupValues[2], match.groupValues[3]),
                    text,
                    timedWords,
                )
            }
        }.sortedBy { it.timeMs }

        return rawLines.mapIndexed { index, raw ->
            val lineEnd = rawLines.getOrNull(index + 1)?.timeMs ?: raw.timeMs + DEFAULT_LINE_DURATION_MS
            val words = raw.words.mapIndexed { wordIndex, (startMs, text) ->
                LyricsWord(text, startMs, raw.words.getOrNull(wordIndex + 1)?.first ?: lineEnd)
            }
            LyricsLine(
                timeMs = raw.timeMs,
                text = raw.text,
                words = words,

                isInstrumental = raw.text.isBlank() || raw.text == "..." || raw.text.equals("[instrumental]", true),
                isSynced = true,
            )
        }
    }

    private fun parseWords(content: String): List<Pair<Long, String>> {
        val markers = wordPattern.findAll(content).toList()
        if (markers.isEmpty()) return emptyList()
        return markers.mapIndexedNotNull { index, marker ->
            val start = timestamp(marker.groupValues[1], marker.groupValues[2], marker.groupValues[3])
            val from = marker.range.last + 1
            val until = markers.getOrNull(index + 1)?.range?.first ?: content.length
            content.substring(from, until).takeIf { it.isNotEmpty() }?.let { start to it }
        }
    }

    private fun timestamp(minutes: String, seconds: String, fraction: String?): Long {
        val millis = fraction.orEmpty().padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return ((minutes.toLongOrNull() ?: 0L) * 60 + (seconds.toLongOrNull() ?: 0L)) * 1_000 + millis
    }

    private data class RawLine(val timeMs: Long, val text: String, val words: List<Pair<Long, String>>)
    private const val DEFAULT_LINE_DURATION_MS = 4_000L
}
